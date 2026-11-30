package com.example.bartexchangeai.service.impl;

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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:feedback-repo-tests;DB_CLOSE_DELAY=-1"
})
@ActiveProfiles("test")
@Transactional
class RecommendationFeedbackRepositoryTest {

    @Autowired
    private RecommendationFeedbackRepository feedbackRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OfferRepository offerRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    void aggregateCountsOnlyRowsInsidePeriod() {
        User alice = createUser("alice-aggregate");
        User bob = createUser("bob-aggregate");
        Category category = createCategory("Books-aggregate");
        Offer offer = createOffer("Book", category, bob);

        feedbackRepository.save(feedback(alice, offer, true));
        feedbackRepository.save(feedback(bob, offer, false));

        LocalDate today = LocalDate.now();
        Object[] row = feedbackRepository.aggregate(today.atStartOfDay(), today.plusDays(1).atStartOfDay()).get(0);

        assertEquals(2L, ((Number) row[0]).longValue());
        assertEquals(1L, ((Number) row[1]).longValue());
    }

    @Test
    void aggregateByCategoryGroupsVotes() {
        User alice = createUser("alice-cat");
        User bob = createUser("bob-cat");
        Category electronics = createCategory("Electronics-cat");
        Category books = createCategory("Books-cat");
        Offer laptop = createOffer("Laptop", electronics, bob);
        Offer book = createOffer("Book", books, bob);

        feedbackRepository.save(feedback(alice, laptop, true));
        feedbackRepository.save(feedback(bob, laptop, false));
        feedbackRepository.save(feedback(alice, book, true));

        LocalDate today = LocalDate.now();
        List<Object[]> rows = feedbackRepository.aggregateByCategory(
                today.atStartOfDay(), today.plusDays(1).atStartOfDay());

        assertEquals(2, rows.size());
        java.util.Map<String, Long> totals = rows.stream().collect(java.util.stream.Collectors.toMap(
                row -> (String) row[1],
                row -> ((Number) row[2]).longValue()));
        assertEquals(2L, totals.get("Electronics-cat"));
        assertEquals(1L, totals.get("Books-cat"));
    }

    @Test
    void aggregateByCategoryIgnoresVotesOutsidePeriod() {
        LocalDate past = LocalDate.now().minusDays(365);
        List<Object[]> rows = feedbackRepository.aggregateByCategory(
                past.atStartOfDay(), past.plusDays(1).atStartOfDay());

        assertEquals(0, rows.size());
    }

    @Test
    void weeklyVotesReturnsOnlyVotesInsidePeriod() {
        User alice = createUser("alice-weekly");
        User bob = createUser("bob-weekly");
        Category category = createCategory("WeeklyCategory");
        Offer offer = createOffer("Weekly offer", category, bob);
        feedbackRepository.save(feedback(alice, offer, true));
        feedbackRepository.save(feedback(bob, offer, false));

        LocalDate today = LocalDate.now();
        List<Object[]> rows = feedbackRepository.weeklyVotes(
                today.atStartOfDay(), today.plusDays(1).atStartOfDay());

        assertEquals(2, rows.size());
        assertTrue(rows.stream().anyMatch(row -> Boolean.TRUE.equals(row[1])));
    }

    @Test
    void emptyPeriodGivesZeroCounts() {
        LocalDate past = LocalDate.now().minusDays(365);
        Object[] row = feedbackRepository.aggregate(past.atStartOfDay(), past.plusDays(1).atStartOfDay()).get(0);

        assertEquals(0L, ((Number) row[0]).longValue());
        assertEquals(0L, ((Number) row[1]).longValue());
    }

    private RecommendationFeedback feedback(User user, Offer offer, boolean useful) {
        RecommendationFeedback feedback = new RecommendationFeedback();
        feedback.setUser(user);
        feedback.setOffer(offer);
        feedback.setUseful(useful);
        return feedback;
    }

    private User createUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@test.com");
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
