package com.example.bartexchangeai.service.impl;

import com.example.bartexchangeai.dto.recommendation.CategoryQualityDto;
import com.example.bartexchangeai.dto.recommendation.WeeklyQualityDto;
import com.example.bartexchangeai.dto.recommendation.QualityCardDto;
import com.example.bartexchangeai.dto.recommendation.QualitySummaryDto;
import com.example.bartexchangeai.dto.recommendation.RecommendationFeedbackDto;
import com.example.bartexchangeai.exception.InvalidOperationException;
import com.example.bartexchangeai.exception.ResourceNotFoundException;
import com.example.bartexchangeai.mapper.RecommendationFeedbackMapper;
import com.example.bartexchangeai.model.offer.Offer;
import com.example.bartexchangeai.model.offer.OfferStatus;
import com.example.bartexchangeai.model.recommendation.RecommendationFeedback;
import com.example.bartexchangeai.model.user.User;
import com.example.bartexchangeai.repository.OfferRepository;
import com.example.bartexchangeai.repository.RecommendationFeedbackRepository;
import com.example.bartexchangeai.repository.UserRepository;
import com.example.bartexchangeai.service.RecommendationFeedbackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationFeedbackServiceImpl implements RecommendationFeedbackService {

    private static final int DEFAULT_WINDOW_DAYS = 30;
    private static final int DEFAULT_WEEKLY_WINDOW_DAYS = 84;
    private static final int QUALITY_CARD_DAYS = 28;
    private static final int QUALITY_CARD_WEEKS = 4;
    private static final int QUALITY_CARD_CATEGORIES = 5;

    private final RecommendationFeedbackRepository feedbackRepository;
    private final UserRepository userRepository;
    private final OfferRepository offerRepository;
    private final RecommendationFeedbackMapper feedbackMapper;

    @Override
    @Transactional
    public FeedbackResult rate(String username, Long offerId, boolean useful) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", null));
        Offer offer = offerRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("Offer", offerId));
        if (offer.getStatus() != OfferStatus.ACTIVE) {
            throw new ResourceNotFoundException("Offer", offerId);
        }

        RecommendationFeedback feedback = feedbackRepository
                .findByUserIdAndOfferId(user.getId(), offerId)
                .orElseGet(() -> {
                    RecommendationFeedback created = new RecommendationFeedback();
                    created.setUser(user);
                    created.setOffer(offer);
                    return created;
                });
        boolean created = feedback.getId() == null;
        feedback.setUseful(useful);
        RecommendationFeedback saved = feedbackRepository.save(feedback);
        log.info("Recommendation feedback {}: offerId={}, useful={}", created ? "created" : "updated",
                offerId, useful);
        return new FeedbackResult(feedbackMapper.toDto(saved), created);
    }

    @Override
    @Transactional(readOnly = true)
    public QualitySummaryDto summary(LocalDate from, LocalDate to) {
        Period period = resolvePeriod(from, to, DEFAULT_WINDOW_DAYS);
        List<Object[]> rows = feedbackRepository.aggregate(period.fromInclusive(), period.toExclusive());
        Object[] row = rows.isEmpty() ? null : rows.get(0);
        long total = row == null || row[0] == null ? 0L : ((Number) row[0]).longValue();
        long useful = row == null || row[1] == null ? 0L : ((Number) row[1]).longValue();
        double ratio = total == 0L ? 0.0 : (double) useful / total;
        return new QualitySummaryDto(period.from(), period.to(), total, useful, ratio);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryQualityDto> categorySummary(LocalDate from, LocalDate to) {
        Period period = resolvePeriod(from, to, DEFAULT_WINDOW_DAYS);
        List<Object[]> rows = feedbackRepository.aggregateByCategory(period.fromInclusive(), period.toExclusive());
        List<CategoryQualityDto> result = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            long total = row[2] == null ? 0L : ((Number) row[2]).longValue();
            long useful = row[3] == null ? 0L : ((Number) row[3]).longValue();
            double ratio = total == 0L ? 0.0 : (double) useful / total;
            result.add(new CategoryQualityDto(((Number) row[0]).longValue(), (String) row[1], total, useful, ratio));
        }
        result.sort(Comparator.comparingLong(CategoryQualityDto::getTotal).reversed()
                .thenComparingDouble(CategoryQualityDto::getRatio)
                .thenComparing(CategoryQualityDto::getCategoryName));
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WeeklyQualityDto> weeklySummary(LocalDate from, LocalDate to) {
        Period period = resolvePeriod(from, to, DEFAULT_WEEKLY_WINDOW_DAYS);
        List<Object[]> rows = feedbackRepository.weeklyVotes(period.fromInclusive(), period.toExclusive());

        Map<LocalDate, long[]> byWeek = new TreeMap<>();
        for (Object[] row : rows) {
            LocalDateTime updatedAt = (LocalDateTime) row[0];
            boolean useful = Boolean.TRUE.equals(row[1]);
            LocalDate weekStart = updatedAt.toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            long[] counters = byWeek.computeIfAbsent(weekStart, key -> new long[2]);
            counters[0]++;
            if (useful) {
                counters[1]++;
            }
        }

        List<WeeklyQualityDto> result = new ArrayList<>(byWeek.size());
        byWeek.forEach((weekStart, counters) -> {
            long total = counters[0];
            long useful = counters[1];
            double ratio = total == 0L ? 0.0 : (double) useful / total;
            result.add(new WeeklyQualityDto(weekStart, weekStart.plusDays(6), total, useful, ratio));
        });
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public QualityCardDto qualityCard(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(QUALITY_CARD_DAYS - 1L);
        try {
            QualitySummaryDto summary = summary(start, end);
            List<WeeklyQualityDto> weeks = weeklySummary(start, end);
            List<CategoryQualityDto> categories = categorySummary(start, end);

            List<WeeklyQualityDto> lastWeeks = weeks.size() > QUALITY_CARD_WEEKS
                    ? new ArrayList<>(weeks.subList(weeks.size() - QUALITY_CARD_WEEKS, weeks.size()))
                    : weeks;
            List<CategoryQualityDto> topCategories = categories.size() > QUALITY_CARD_CATEGORIES
                    ? new ArrayList<>(categories.subList(0, QUALITY_CARD_CATEGORIES))
                    : categories;

            return new QualityCardDto(summary.getTotal(), summary.getUseful(), summary.getRatio(),
                    lastWeeks, topCategories, summary.getTotal() == 0L, true);
        } catch (RuntimeException ex) {
            log.warn("Не удалось собрать карточку качества: {}", ex.getMessage());
            return new QualityCardDto(0L, 0L, 0.0, List.of(), List.of(), false, false);
        }
    }

    private Period resolvePeriod(LocalDate from, LocalDate to, int defaultDays) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(defaultDays - 1L);
        if (start.isAfter(end)) {
            throw new InvalidOperationException("Начало периода позже конца: " + start + " > " + end);
        }
        return new Period(start, end);
    }

    private record Period(LocalDate from, LocalDate to) {

        LocalDateTime fromInclusive() {
            return from.atStartOfDay();
        }

        LocalDateTime toExclusive() {
            return to.plusDays(1).atStartOfDay();
        }
    }
}
