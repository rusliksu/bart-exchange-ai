package com.example.bartexchangeai.service.impl;

import com.example.bartexchangeai.dto.RecommendationDto;
import com.example.bartexchangeai.dto.auth.AuthResponse;
import com.example.bartexchangeai.dto.auth.RegisterRequest;
import com.example.bartexchangeai.model.offer.Category;
import com.example.bartexchangeai.model.offer.Offer;
import com.example.bartexchangeai.model.offer.OfferStatus;
import com.example.bartexchangeai.model.user.Role;
import com.example.bartexchangeai.model.user.User;
import com.example.bartexchangeai.repository.CategoryRepository;
import com.example.bartexchangeai.repository.OfferRepository;
import com.example.bartexchangeai.repository.UserRepository;
import com.example.bartexchangeai.service.cache.RecommendationCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * US3: оценки не инвалидируют кэш рекомендаций и не меняют выдачу (FR-005, FR-006, SC-003).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"test", "ai-cache"})
class RecommendationFeedbackCacheIsolationTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private OfferRepository offerRepository;

    @Autowired
    private RecommendationCache recommendationCache;

    @MockitoBean
    private ChatClient chatClient;

    private ChatClient.ChatClientRequestSpec requestSpec;
    private ChatClient.CallResponseSpec callResponseSpec;

    @BeforeEach
    void setUp() {
        recommendationCache.invalidateAll();
        requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        callResponseSpec = mock(ChatClient.CallResponseSpec.class);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
    }

    @Test
    void votesDoNotInvalidateRecommendationCache() {
        String suffix = String.valueOf(System.nanoTime() % 1_000_000_000L);
        String username = "vote" + suffix;
        String token = register(username);
        User bob = createUser("bobvote" + suffix, "bobvote" + suffix + "@test.com");
        Category category = createCategory("VoteCategory" + suffix);
        Offer offer = createOffer("Vote Laptop", category, bob);
        when(callResponseSpec.entity(any(ParameterizedTypeReference.class)))
                .thenReturn(List.of(new RecommendationDto(offer.getId(), "Vote Laptop", "VoteCategory", 0.9, "match")));

        ResponseEntity<String> first = getRecommendations(token, username);
        ResponseEntity<String> second = getRecommendations(token, username);
        assertEquals(200, first.getStatusCode().value());
        assertEquals(200, second.getStatusCode().value());
        verify(chatClient, times(1)).prompt();

        for (int i = 0; i < 10; i++) {
            ResponseEntity<String> vote = vote(token, offer.getId(), i % 2 == 0);
            assertEquals(i == 0 ? 201 : 200, vote.getStatusCode().value());
        }

        ResponseEntity<String> third = getRecommendations(token, username);
        assertEquals(200, third.getStatusCode().value());
        verify(chatClient, times(1)).prompt();
        assertTrue(recommendationCache.stats().hitCount() >= 2);
    }

    private String register(String username) {
        RegisterRequest request = new RegisterRequest();
        request.setUsername(username);
        request.setEmail(username + "@test.com");
        request.setPassword("password123");
        ResponseEntity<AuthResponse> response = rest.postForEntity("/api/auth/register", request, AuthResponse.class);
        assertEquals(201, response.getStatusCode().value());
        return response.getBody().getToken();
    }

    private ResponseEntity<String> getRecommendations(String token, String username) {
        User user = userRepository.findByUsername(username).orElseThrow();
        return rest.exchange("/api/recommendations/user/" + user.getId(), HttpMethod.GET,
                new HttpEntity<>(bearer(token)), String.class);
    }

    private ResponseEntity<String> vote(String token, Long offerId, boolean useful) {
        HttpHeaders headers = bearer(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.exchange("/api/recommendations/" + offerId + "/feedback", HttpMethod.POST,
                new HttpEntity<>(Map.of("useful", useful), headers), String.class);
    }

    private HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        return headers;
    }

    private User createUser(String username, String email) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword("password");
        user.setRole(Role.USER);
        user.setRating(0.0f);
        return userRepository.save(user);
    }

    private Category createCategory(String name) {
        Category category = new Category();
        category.setName(name);
        return categoryRepository.save(category);
    }

    private Offer createOffer(String title, Category category, User user) {
        Offer offer = new Offer();
        offer.setTitle(title);
        offer.setDescription("Description for " + title);
        offer.setStatus(OfferStatus.ACTIVE);
        offer.setCategory(category);
        offer.setUser(user);
        return offerRepository.save(offer);
    }
}
