package com.example.bartexchangeai.service.impl;

import com.example.bartexchangeai.dto.recommendation.CategoryQualityDto;
import com.example.bartexchangeai.dto.recommendation.QualityCardDto;
import com.example.bartexchangeai.dto.recommendation.QualitySummaryDto;
import com.example.bartexchangeai.dto.recommendation.WeeklyQualityDto;
import com.example.bartexchangeai.dto.recommendation.RecommendationFeedbackDto;
import com.example.bartexchangeai.exception.InvalidOperationException;
import com.example.bartexchangeai.exception.ResourceNotFoundException;
import com.example.bartexchangeai.mapper.RecommendationFeedbackMapper;
import com.example.bartexchangeai.model.offer.Category;
import com.example.bartexchangeai.model.offer.Offer;
import com.example.bartexchangeai.model.offer.OfferStatus;
import com.example.bartexchangeai.model.recommendation.RecommendationFeedback;
import com.example.bartexchangeai.model.user.User;
import com.example.bartexchangeai.repository.OfferRepository;
import com.example.bartexchangeai.repository.RecommendationFeedbackRepository;
import com.example.bartexchangeai.repository.UserRepository;
import com.example.bartexchangeai.service.RecommendationFeedbackService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationFeedbackServiceImplTest {

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OfferRepository offerRepository;

    @Mock
    private RecommendationFeedbackMapper feedbackMapper;

    @InjectMocks
    private RecommendationFeedbackServiceImpl service;

    @Test
    void firstVoteCreatesFeedback() {
        User user = user(1L, "alice");
        Offer offer = offer(10L, OfferStatus.ACTIVE);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(offerRepository.findById(10L)).thenReturn(Optional.of(offer));
        when(feedbackRepository.findByUserIdAndOfferId(1L, 10L)).thenReturn(Optional.empty());
        when(feedbackRepository.save(any(RecommendationFeedback.class)))
                .thenAnswer(inv -> {
                    RecommendationFeedback f = inv.getArgument(0);
                    f.setId(100L);
                    return f;
                });
        when(feedbackMapper.toDto(any(RecommendationFeedback.class)))
                .thenReturn(new RecommendationFeedbackDto(100L, 10L, true, null, null));

        RecommendationFeedbackService.FeedbackResult result = service.rate("alice", 10L, true);

        assertTrue(result.created());
        assertEquals(100L, result.feedback().getId());
        ArgumentCaptor<RecommendationFeedback> captor = ArgumentCaptor.forClass(RecommendationFeedback.class);
        verify(feedbackRepository).save(captor.capture());
        assertEquals(true, captor.getValue().isUseful());
        assertEquals(1L, captor.getValue().getUser().getId());
    }

    @Test
    void repeatedVoteUpdatesExistingRow() {
        User user = user(1L, "alice");
        Offer offer = offer(10L, OfferStatus.ACTIVE);
        RecommendationFeedback existing = new RecommendationFeedback();
        existing.setId(100L);
        existing.setUser(user);
        existing.setOffer(offer);
        existing.setUseful(true);

        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(offerRepository.findById(10L)).thenReturn(Optional.of(offer));
        when(feedbackRepository.findByUserIdAndOfferId(1L, 10L)).thenReturn(Optional.of(existing));
        when(feedbackRepository.save(existing)).thenReturn(existing);
        when(feedbackMapper.toDto(existing)).thenReturn(new RecommendationFeedbackDto(100L, 10L, false, null, null));

        RecommendationFeedbackService.FeedbackResult result = service.rate("alice", 10L, false);

        assertFalse(result.created());
        assertFalse(result.feedback().isUseful());
        assertEquals(100L, result.feedback().getId());
    }

    @Test
    void inactiveOfferIsNotFound() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user(1L, "alice")));
        when(offerRepository.findById(10L)).thenReturn(Optional.of(offer(10L, OfferStatus.COMPLETED)));

        assertThrows(ResourceNotFoundException.class, () -> service.rate("alice", 10L, true));
    }

    @Test
    void summaryUsesThirtyDayWindowByDefault() {
        when(feedbackRepository.aggregate(any(), any()))
                .thenReturn(java.util.Collections.singletonList(new Object[]{10L, 6L}));

        QualitySummaryDto summary = service.summary(null, null);

        LocalDate today = LocalDate.now();
        assertEquals(today.minusDays(29), summary.getFrom());
        assertEquals(today, summary.getTo());
        assertEquals(10L, summary.getTotal());
        assertEquals(6L, summary.getUseful());
        assertEquals(0.6, summary.getRatio(), 1e-9);
    }

    @Test
    void categorySummarySortsByTotalThenRatioThenName() {
        when(feedbackRepository.aggregateByCategory(any(), any())).thenReturn(List.of(
                new Object[]{1L, "Books", 10L, 9L},
                new Object[]{2L, "Electronics", 10L, 3L},
                new Object[]{3L, "Sport", 4L, 4L}));

        List<CategoryQualityDto> rows = service.categorySummary(null, null);

        assertEquals(List.of(2L, 1L, 3L), rows.stream().map(CategoryQualityDto::getCategoryId).toList());
        assertEquals(0.3, rows.get(0).getRatio(), 1e-9);
        assertEquals(0.9, rows.get(1).getRatio(), 1e-9);
    }

    @Test
    void categorySummaryBreaksTiesByName() {
        when(feedbackRepository.aggregateByCategory(any(), any())).thenReturn(List.of(
                new Object[]{5L, "Zoo", 4L, 2L},
                new Object[]{6L, "Auto", 4L, 2L}));

        List<CategoryQualityDto> rows = service.categorySummary(null, null);

        assertEquals(List.of(6L, 5L), rows.stream().map(CategoryQualityDto::getCategoryId).toList());
    }

    @Test
    void categorySummaryUsesDefaultPeriodAndHandlesEmptyResult() {
        when(feedbackRepository.aggregateByCategory(any(), any())).thenReturn(List.of());

        List<CategoryQualityDto> rows = service.categorySummary(null, null);

        assertTrue(rows.isEmpty());
        LocalDate today = LocalDate.now();
        verify(feedbackRepository).aggregateByCategory(
                today.minusDays(29).atStartOfDay(), today.plusDays(1).atStartOfDay());
    }

    @Test
    void qualityCardLimitsWeeksAndCategories() {
        when(feedbackRepository.aggregate(any(), any()))
                .thenReturn(java.util.Collections.singletonList(new Object[]{30L, 20L}));
        java.util.List<Object[]> weeks = java.util.List.of(
                new Object[]{weekOf(0).atTime(9, 0), true},
                new Object[]{weekOf(1).atTime(9, 0), true},
                new Object[]{weekOf(2).atTime(9, 0), false},
                new Object[]{weekOf(3).atTime(9, 0), true},
                new Object[]{weekOf(4).atTime(9, 0), true},
                new Object[]{weekOf(5).atTime(9, 0), false});
        when(feedbackRepository.weeklyVotes(any(), any())).thenReturn(weeks);
        java.util.List<Object[]> categories = java.util.List.of(
                new Object[]{1L, "A", 10L, 1L},
                new Object[]{2L, "B", 9L, 1L},
                new Object[]{3L, "C", 8L, 1L},
                new Object[]{4L, "D", 7L, 1L},
                new Object[]{5L, "E", 6L, 1L},
                new Object[]{6L, "F", 5L, 1L},
                new Object[]{7L, "G", 4L, 1L});
        when(feedbackRepository.aggregateByCategory(any(), any())).thenReturn(categories);

        QualityCardDto card = service.qualityCard(null, null);

        assertEquals(4, card.getWeeks().size());
        assertEquals(5, card.getCategories().size());
        assertEquals("A", card.getCategories().get(0).getCategoryName());
        assertEquals(30L, card.getTotal());
        assertFalse(card.isEmpty());
        assertTrue(card.isMetricsAvailable());
    }

    @Test
    void qualityCardMarksEmptyPeriod() {
        when(feedbackRepository.aggregate(any(), any()))
                .thenReturn(java.util.Collections.singletonList(new Object[]{0L, 0L}));
        when(feedbackRepository.weeklyVotes(any(), any())).thenReturn(java.util.List.of());
        when(feedbackRepository.aggregateByCategory(any(), any())).thenReturn(java.util.List.of());

        QualityCardDto card = service.qualityCard(null, null);

        assertTrue(card.isEmpty());
        assertTrue(card.isMetricsAvailable());
        assertEquals(0L, card.getTotal());
    }

    @Test
    void qualityCardSurvivesMetricFailure() {
        when(feedbackRepository.aggregate(any(), any())).thenThrow(new RuntimeException("db down"));

        QualityCardDto card = service.qualityCard(null, null);

        assertFalse(card.isMetricsAvailable());
        assertEquals(0L, card.getTotal());
    }

    @Test
    void weeklySummaryGroupsByWeekAndSkipsEmptyWeeks() {
        LocalDate monday = LocalDate.of(2026, 11, 2);
        when(feedbackRepository.weeklyVotes(any(), any())).thenReturn(List.of(
                new Object[]{monday.atTime(10, 0), true},
                new Object[]{monday.plusDays(1).atTime(12, 0), false},
                new Object[]{monday.plusWeeks(2).atTime(9, 0), true}));

        List<WeeklyQualityDto> rows = service.weeklySummary(monday, monday.plusWeeks(2).plusDays(6));

        assertEquals(2, rows.size());
        assertEquals(monday, rows.get(0).getWeekStart());
        assertEquals(monday.plusDays(6), rows.get(0).getWeekEnd());
        assertEquals(2L, rows.get(0).getTotal());
        assertEquals(1L, rows.get(0).getUseful());
        assertEquals(0.5, rows.get(0).getRatio(), 1e-9);
        assertEquals(monday.plusWeeks(2), rows.get(1).getWeekStart(), "неделя без оценок не появляется");
    }

    @Test
    void weeklySummarySortsWeeksAscending() {
        LocalDate monday = LocalDate.of(2026, 11, 2);
        when(feedbackRepository.weeklyVotes(any(), any())).thenReturn(List.of(
                new Object[]{monday.plusWeeks(1).atTime(9, 0), true},
                new Object[]{monday.atTime(9, 0), true}));

        List<WeeklyQualityDto> rows = service.weeklySummary(monday, monday.plusWeeks(1).plusDays(6));

        assertEquals(List.of(monday, monday.plusWeeks(1)),
                rows.stream().map(WeeklyQualityDto::getWeekStart).toList());
    }

    @Test
    void weeklySummaryUsesTwelveWeekWindowByDefault() {
        when(feedbackRepository.weeklyVotes(any(), any())).thenReturn(List.of());

        service.weeklySummary(null, null);

        LocalDate today = LocalDate.now();
        verify(feedbackRepository).weeklyVotes(
                today.minusDays(83).atStartOfDay(), today.plusDays(1).atStartOfDay());
    }

    @Test
    void weeklySummaryRejectsInvertedPeriod() {
        assertThrows(InvalidOperationException.class,
                () -> service.weeklySummary(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1)));
    }

    @Test
    void categorySummaryRejectsInvertedPeriod() {
        assertThrows(InvalidOperationException.class,
                () -> service.categorySummary(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1)));
    }

    @Test
    void emptyPeriodGivesZeroRatio() {
        when(feedbackRepository.aggregate(any(), any()))
                .thenReturn(java.util.Collections.singletonList(new Object[]{0L, 0L}));

        QualitySummaryDto summary = service.summary(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

        assertEquals(0L, summary.getTotal());
        assertEquals(0.0, summary.getRatio(), 1e-9);
    }

    @Test
    void fromAfterToIsRejected() {
        assertThrows(InvalidOperationException.class,
                () -> service.summary(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1)));
    }

    private LocalDate weekOf(int weeksAgo) {
        return LocalDate.now().minusWeeks(weeksAgo)
                .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
    }

    private User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        return user;
    }

    private Offer offer(Long id, OfferStatus status) {
        Offer offer = new Offer();
        offer.setId(id);
        offer.setStatus(status);
        Category category = new Category();
        category.setId(1L);
        offer.setCategory(category);
        return offer;
    }
}
