package com.example.bartexchangeai.service.impl;

import com.example.bartexchangeai.model.exchange.Exchange;
import com.example.bartexchangeai.model.exchange.ExchangeStatus;
import com.example.bartexchangeai.model.offer.Category;
import com.example.bartexchangeai.model.offer.Offer;
import com.example.bartexchangeai.model.offer.OfferStatus;
import com.example.bartexchangeai.model.user.Review;
import com.example.bartexchangeai.model.user.User;
import com.example.bartexchangeai.repository.CategoryRepository;
import com.example.bartexchangeai.repository.ExchangeRepository;
import com.example.bartexchangeai.repository.OfferRepository;
import com.example.bartexchangeai.repository.ReviewRepository;
import com.example.bartexchangeai.repository.UserRepository;
import com.example.bartexchangeai.service.cache.RecommendationCache;
import com.example.bartexchangeai.dto.OfferDto;
import com.example.bartexchangeai.dto.ReviewDto;
import com.example.bartexchangeai.dto.UserDto;
import com.example.bartexchangeai.mapper.ExchangeMapper;
import com.example.bartexchangeai.mapper.OfferMapper;
import com.example.bartexchangeai.mapper.ReviewMapper;
import com.example.bartexchangeai.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationCacheInvalidationTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private OfferRepository offerRepository;

    @Mock
    private ExchangeRepository exchangeRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UserMapper userMapper;

    @Mock
    private OfferMapper offerMapper;

    @Mock
    private ExchangeMapper exchangeMapper;

    @Mock
    private ReviewMapper reviewMapper;

    @Mock
    private RecommendationCache recommendationCache;

    @Test
    void userUpdateInvalidatesOnlyThatUser() {
        User user = user(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.existsByUsername("alice-new")).thenReturn(false);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(userRepository.save(user)).thenReturn(user);

        UserDto dto = new UserDto();
        dto.setUsername("alice-new");
        dto.setEmail("new@example.com");

        UserServiceImpl service = new UserServiceImpl(userRepository, userMapper, recommendationCache);
        service.update(1L, dto);

        verify(recommendationCache).invalidate(1L);
    }

    @Test
    void offerUpdateInvalidatesAllEntries() {
        Offer offer = offer(10L);
        when(offerRepository.findById(10L)).thenReturn(Optional.of(offer));
        when(offerRepository.save(offer)).thenReturn(offer);

        OfferDto dto = new OfferDto();
        dto.setTitle("Новый ноутбук");

        OfferServiceImpl service = new OfferServiceImpl(offerRepository, userRepository,
                categoryRepository, offerMapper, recommendationCache);
        service.update(10L, dto);

        verify(recommendationCache).invalidateAll();
    }

    @Test
    void exchangeStatusChangeInvalidatesAllEntries() {
        Exchange exchange = new Exchange();
        exchange.setId(20L);
        exchange.setStatus(ExchangeStatus.PENDING);
        when(exchangeRepository.findById(20L)).thenReturn(Optional.of(exchange));
        when(exchangeRepository.save(exchange)).thenReturn(exchange);

        ExchangeServiceImpl service = new ExchangeServiceImpl(exchangeRepository, userRepository,
                offerRepository, exchangeMapper, recommendationCache);
        service.updateStatus(20L, ExchangeStatus.COMPLETED);

        verify(recommendationCache).invalidateAll();
    }

    @Test
    void reviewUpdateInvalidatesAllEntries() {
        Review review = new Review();
        review.setId(30L);
        when(reviewRepository.findById(30L)).thenReturn(Optional.of(review));
        when(reviewRepository.save(review)).thenReturn(review);

        ReviewDto dto = new ReviewDto();
        dto.setRating(5);

        ReviewServiceImpl service = new ReviewServiceImpl(reviewRepository, reviewMapper, recommendationCache);
        service.update(30L, dto);

        verify(recommendationCache).invalidateAll();
    }

    private User user(Long id) {
        User user = new User();
        user.setId(id);
        user.setUsername("alice");
        user.setEmail("alice@example.com");
        return user;
    }

    private Offer offer(Long id) {
        Offer offer = new Offer();
        offer.setId(id);
        offer.setTitle("Ноутбук");
        offer.setStatus(OfferStatus.ACTIVE);
        Category category = new Category();
        category.setId(1L);
        category.setName("Электроника");
        offer.setCategory(category);
        return offer;
    }
}
