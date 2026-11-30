package com.example.bartexchangeai.perf;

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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * SC-002: замер времени ответа на прогретом приложении — попадание в кэш против вызова модели.
 * Вызов модели имитируется задержкой 1000 мс: платный API в тестах не дёргается (конституция, III).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"test", "ai-cache"})
class RecommendationCachePerformanceTest {

    private static final int WARMUP = 50;
    private static final int SAMPLES = 300;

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
    void cacheHitP95AndModelCallLatency() {
        String suffix = String.valueOf(System.nanoTime() % 1_000_000_000L);
        String username = "perf" + suffix;
        String token = register(username);
        User bob = createUser("bob" + suffix, "bob" + suffix + "@test.com");
        Category category = createCategory("Electronics" + suffix);
        Offer offer = createOffer("Bob's Laptop", category, bob);
        when(callResponseSpec.entity(any(ParameterizedTypeReference.class)))
                .thenReturn(List.of(new RecommendationDto(offer.getId(), "Bob's Laptop",
                        "Electronics", 0.9, "match")));

        for (int i = 0; i < WARMUP; i++) {
            assertEquals(200, callRecommendations(token, username).getStatusCode().value());
        }

        long[] samples = new long[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) {
            long start = System.nanoTime();
            ResponseEntity<String> response = callRecommendations(token, username);
            samples[i] = System.nanoTime() - start;
            assertEquals(200, response.getStatusCode().value());
        }
        Arrays.sort(samples);
        double p50 = ms(samples[SAMPLES / 2]);
        double p95 = ms(samples[(int) Math.ceil(SAMPLES * 0.95) - 1]);
        double p99 = ms(samples[SAMPLES - 1]);

        recommendationCache.invalidateAll();
        doAnswer(invocation -> {
            TimeUnit.MILLISECONDS.sleep(1000);
            return List.of(new RecommendationDto(offer.getId(), "Bob's Laptop",
                    "Electronics", 0.9, "match"));
        }).when(callResponseSpec).entity(any(ParameterizedTypeReference.class));

        long missStart = System.nanoTime();
        ResponseEntity<String> miss = callRecommendations(token, username);
        double missMs = ms(System.nanoTime() - missStart);
        assertEquals(200, miss.getStatusCode().value());

        System.out.printf("SC-002 p50=%.2fms p95=%.2fms p99=%.2fms miss=%.2fms%n",
                p50, p95, p99, missMs);

        double strictBound = "true".equalsIgnoreCase(System.getenv("SC002_STRICT")) ? 50.0 : 200.0;
        assertTrue(p95 <= strictBound,
                () -> "p95 кэша " + p95 + " мс превышает " + strictBound + " мс");
        assertTrue(missMs >= 1000.0, () -> "вызов модели короче 1000 мс: " + missMs);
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

    private ResponseEntity<String> callRecommendations(String token, String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("пользователь не найден"));
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        return rest.exchange("/api/recommendations/user/" + user.getId(), HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
    }

    private static double ms(long nanos) {
        return nanos / 1_000_000.0;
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
