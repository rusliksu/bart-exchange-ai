package com.example.bartexchangeai.service.impl;

import com.example.bartexchangeai.dto.RecommendationDto;
import com.example.bartexchangeai.exception.InvalidOperationException;
import com.example.bartexchangeai.model.offer.Category;
import com.example.bartexchangeai.model.offer.Offer;
import com.example.bartexchangeai.model.offer.OfferStatus;
import com.example.bartexchangeai.model.user.User;
import com.example.bartexchangeai.repository.ExchangeRepository;
import com.example.bartexchangeai.repository.OfferRepository;
import com.example.bartexchangeai.repository.ReviewRepository;
import com.example.bartexchangeai.repository.UserRepository;
import com.example.bartexchangeai.service.cache.RecommendationCache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceCacheTest {

    @Mock
    private ChatClient chatClient;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.CallResponseSpec callResponseSpec;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OfferRepository offerRepository;

    @Mock
    private ExchangeRepository exchangeRepository;

    @Mock
    private ReviewRepository reviewRepository;

    private RecommendationServiceImpl service;

    @BeforeEach
    void setUp() {
        RecommendationCache cache = new RecommendationCache(
                Caffeine.newBuilder()
                        .maximumSize(100)
                        .recordStats()
                        .expireAfter(RecommendationCache.ttlExpiry(Duration.ofMinutes(10), Duration.ofMinutes(2)))
                        .build(),
                true);
        service = new RecommendationServiceImpl(chatClient, userRepository, offerRepository,
                exchangeRepository, reviewRepository, cache);
        ReflectionTestUtils.setField(service, "maxResults", 5);
        ReflectionTestUtils.setField(service, "maxCandidates", 50);
    }

    @Test
    void secondCallComesFromCacheWithoutCallingModel() {
        stubCandidateData();
        List<RecommendationDto> expected = List.of(
                new RecommendationDto(10L, "Laptop", "Electronics", 0.9, "Good match"));
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
        when(callResponseSpec.entity(any(ParameterizedTypeReference.class))).thenReturn(expected);

        List<RecommendationDto> first = service.getRecommendationsForUser(1L);
        List<RecommendationDto> second = service.getRecommendationsForUser(1L);

        assertEquals(expected, first);
        assertEquals(expected, second);
        verify(chatClient, times(1)).prompt();
    }

    @Test
    void modelFailureIsNotCached() {
        stubCandidateData();
        List<RecommendationDto> expected = List.of(
                new RecommendationDto(10L, "Laptop", "Electronics", 0.9, "Good match"));
        when(chatClient.prompt())
                .thenThrow(new RuntimeException("API timeout"))
                .thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
        when(callResponseSpec.entity(any(ParameterizedTypeReference.class))).thenReturn(expected);

        assertThrows(InvalidOperationException.class, () -> service.getRecommendationsForUser(1L));
        List<RecommendationDto> second = service.getRecommendationsForUser(1L);

        assertEquals(expected, second);
        verify(chatClient, times(2)).prompt();
    }

    @Test
    void emptyPoolIsCachedForShortTtl() {
        User user = createUser(1L, "alice");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(offerRepository.findByUserId(1L)).thenReturn(Collections.emptyList());
        when(exchangeRepository.findByUserId(1L)).thenReturn(Collections.emptyList());
        when(reviewRepository.findAverageRatingByReviewedUserId(1L)).thenReturn(null);
        when(offerRepository.findByStatus(OfferStatus.ACTIVE)).thenReturn(Collections.emptyList());

        assertTrue(service.getRecommendationsForUser(1L).isEmpty());
        assertTrue(service.getRecommendationsForUser(1L).isEmpty());

        verify(userRepository, times(1)).findById(1L);
    }

    private void stubCandidateData() {
        User user = createUser(1L, "alice");
        User otherUser = createUser(2L, "bob");
        Category category = createCategory(1L, "Electronics");
        Offer candidateOffer = createOffer(10L, "Laptop", category, otherUser);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(offerRepository.findByUserId(1L)).thenReturn(Collections.emptyList());
        when(exchangeRepository.findByUserId(1L)).thenReturn(Collections.emptyList());
        when(reviewRepository.findAverageRatingByReviewedUserId(1L)).thenReturn(4.0);
        when(offerRepository.findByStatus(OfferStatus.ACTIVE)).thenReturn(List.of(candidateOffer));
        when(reviewRepository.findAverageRatingsByUserIds(Set.of(2L)))
                .thenReturn(Collections.singletonList(new Object[]{2L, 3.5}));
    }

    private User createUser(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setEmail(username + "@example.com");
        return user;
    }

    private Category createCategory(Long id, String name) {
        Category category = new Category();
        category.setId(id);
        category.setName(name);
        return category;
    }

    private Offer createOffer(Long id, String title, Category category, User user) {
        Offer offer = new Offer();
        offer.setId(id);
        offer.setTitle(title);
        offer.setDescription("Description for " + title);
        offer.setStatus(OfferStatus.ACTIVE);
        offer.setCategory(category);
        offer.setUser(user);
        return offer;
    }
}
