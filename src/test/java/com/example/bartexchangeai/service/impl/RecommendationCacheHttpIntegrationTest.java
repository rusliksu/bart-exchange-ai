package com.example.bartexchangeai.service.impl;

import com.example.bartexchangeai.dto.RecommendationDto;
import com.example.bartexchangeai.dto.UserDto;
import com.example.bartexchangeai.model.offer.Category;
import com.example.bartexchangeai.model.offer.Offer;
import com.example.bartexchangeai.model.offer.OfferStatus;
import com.example.bartexchangeai.model.user.Role;
import com.example.bartexchangeai.model.user.User;
import com.example.bartexchangeai.repository.CategoryRepository;
import com.example.bartexchangeai.repository.OfferRepository;
import com.example.bartexchangeai.repository.UserRepository;
import com.example.bartexchangeai.service.cache.RecommendationCache;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T028: сценарии quickstart через HTTP с подменённым ChatClient.
 * Профиль ai-cache включает боевой RecommendationServiceImpl вместо dev-мока.
 */
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles({"test", "ai-cache"})
@Transactional
class RecommendationCacheHttpIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private OfferRepository offerRepository;

    @Autowired
    private RecommendationCache recommendationCache;

    @Autowired
    private ObjectMapper objectMapper;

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
    void secondHttpRequestIsServedFromCache() throws Exception {
        User alice = createUser("alice", "alice@test.com");
        User bob = createUser("bob", "bob@test.com");
        Category category = createCategory("Electronics");
        Offer offer = createOffer("Bob's Laptop", category, bob);
        stubModelAnswer(offer.getId());

        mockMvc.perform(get("/api/recommendations/user/" + alice.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].offerTitle").value("Bob's Laptop"));
        mockMvc.perform(get("/api/recommendations/user/" + alice.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].offerTitle").value("Bob's Laptop"));

        verify(chatClient, times(1)).prompt();
    }

    @Test
    @WithMockUser(username = "alice")
    void profileUpdateInvalidatesCachedRecommendations() throws Exception {
        User alice = createUser("alice", "alice@test.com");
        User bob = createUser("bob", "bob@test.com");
        Category category = createCategory("Electronics");
        Offer offer = createOffer("Bob's Laptop", category, bob);
        stubModelAnswer(offer.getId());

        mockMvc.perform(get("/api/recommendations/user/" + alice.getId()))
                .andExpect(status().isOk());
        verify(chatClient, times(1)).prompt();

        UserDto update = new UserDto();
        update.setUsername("alice-updated");
        update.setEmail("alice-updated@test.com");
        mockMvc.perform(put("/api/users/" + alice.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/recommendations/user/" + alice.getId()))
                .andExpect(status().isOk());

        verify(chatClient, times(2)).prompt();
    }

    private void stubModelAnswer(Long offerId) {
        when(callResponseSpec.entity(any(ParameterizedTypeReference.class)))
                .thenReturn(List.of(new RecommendationDto(offerId, "Bob's Laptop", "Electronics", 0.9, "match")));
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
