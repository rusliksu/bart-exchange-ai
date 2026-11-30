package com.example.bartexchangeai.perf;

import com.example.bartexchangeai.dto.recommendation.WeeklyQualityDto;
import com.example.bartexchangeai.model.offer.Category;
import com.example.bartexchangeai.model.offer.Offer;
import com.example.bartexchangeai.model.offer.OfferStatus;
import com.example.bartexchangeai.model.recommendation.RecommendationFeedback;
import com.example.bartexchangeai.model.user.Role;
import com.example.bartexchangeai.model.user.User;
import com.example.bartexchangeai.repository.CategoryRepository;
import com.example.bartexchangeai.repository.OfferRepository;
import com.example.bartexchangeai.repository.RecommendationFeedbackRepository;
import com.example.bartexchangeai.repository.UserRepository;
import com.example.bartexchangeai.service.RecommendationFeedbackService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SC-003: динамика по неделям на 10 000 оценок.
 * Включается переменной SC004_PERF=true, чтобы не замедлять обычный прогон.
 * Строгий порог 150 мс включается отдельно через SC004_STRICT=true.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:perf004;DB_CLOSE_DELAY=-1"
})
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "SC004_PERF", matches = "true")
class WeeklyQualityPerformanceTest {

    private static final int USERS = 100;
    private static final int OFFERS = 100;
    private static final int SAMPLES = 20;

    @Autowired
    private RecommendationFeedbackService feedbackService;

    @Autowired
    private RecommendationFeedbackRepository feedbackRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private OfferRepository offerRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void weeklySummaryP95OnTenThousandVotes() {
        List<User> users = new ArrayList<>(USERS);
        for (int i = 0; i < USERS; i++) {
            User user = new User();
            user.setUsername("perfweek" + i);
            user.setEmail("perfweek" + i + "@test.com");
            user.setPassword("password");
            user.setRole(Role.USER);
            user.setRating(0.0f);
            users.add(user);
        }
        userRepository.saveAll(users);

        Category category = new Category();
        category.setName("PerfWeekCategory");
        categoryRepository.save(category);

        List<Offer> offers = new ArrayList<>(OFFERS);
        for (int i = 0; i < OFFERS; i++) {
            Offer offer = new Offer();
            offer.setTitle("Perf week offer " + i);
            offer.setDescription("Description " + i);
            offer.setStatus(OfferStatus.ACTIVE);
            offer.setCategory(category);
            offer.setUser(users.get(i % USERS));
            offers.add(offer);
        }
        offerRepository.saveAll(offers);

        List<RecommendationFeedback> votes = new ArrayList<>(USERS * OFFERS);
        for (User user : users) {
            for (Offer offer : offers) {
                RecommendationFeedback feedback = new RecommendationFeedback();
                feedback.setUser(user);
                feedback.setOffer(offer);
                feedback.setUseful(votes.size() % 3 == 0);
                votes.add(feedback);
            }
        }
        feedbackRepository.saveAll(votes);
        jdbcTemplate.update(
                "update recommendation_feedback set updated_at = dateadd('day', -mod(id, 84), updated_at)");

        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(83);

        List<WeeklyQualityDto> weeks = feedbackService.weeklySummary(from, today);
        long weeklyTotal = weeks.stream().mapToLong(WeeklyQualityDto::getTotal).sum();
        assertEquals(votes.size(), weeklyTotal, "динамика должна покрыть все оценки");

        for (int i = 0; i < 3; i++) {
            feedbackService.weeklySummary(from, today);
        }

        long[] samples = new long[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) {
            long start = System.nanoTime();
            feedbackService.weeklySummary(from, today);
            samples[i] = System.nanoTime() - start;
        }
        Arrays.sort(samples);
        double p50 = ms(samples[SAMPLES / 2]);
        double p95 = ms(samples[(int) Math.ceil(SAMPLES * 0.95) - 1]);
        double p99 = ms(samples[SAMPLES - 1]);
        System.out.printf("SC-004 weekly quality: votes=%d weeks=%d p50=%.2fms p95=%.2fms p99=%.2fms%n",
                votes.size(), weeks.size(), p50, p95, p99);

        if ("true".equalsIgnoreCase(System.getenv("SC004_STRICT"))) {
            assertTrue(p95 <= 150.0, () -> "p95 " + p95 + " мс превышает 150 мс");
        }
    }

    private static double ms(long nanos) {
        return nanos / 1_000_000.0;
    }
}
