package com.example.bartexchangeai.service.impl;

import com.example.bartexchangeai.dto.recommendation.CategoryQualityDto;
import com.example.bartexchangeai.dto.recommendation.QualityCardDto;
import com.example.bartexchangeai.dto.recommendation.QualitySummaryDto;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SC-001: числа карточки совпадают с метриками, которые отдают API за тот же период.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:quality-card-consistency;DB_CLOSE_DELAY=-1"
})
@ActiveProfiles("test")
@Transactional
class QualityCardConsistencyTest {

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

    @Test
    void cardNumbersMatchUnderlyingMetrics() {
        User alice = createUser("alice-card");
        User bob = createUser("bob-card");
        Category electronics = createCategory("CardElectronics");
        Category books = createCategory("CardBooks");
        Offer laptop = createOffer("Card laptop", electronics, bob);
        Offer book = createOffer("Card book", books, bob);

        feedbackRepository.save(feedback(alice, laptop, true));
        feedbackRepository.save(feedback(bob, laptop, false));
        feedbackRepository.save(feedback(alice, book, true));

        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(27);

        QualityCardDto card = feedbackService.qualityCard(from, today);
        QualitySummaryDto summary = feedbackService.summary(from, today);
        List<WeeklyQualityDto> weeks = feedbackService.weeklySummary(from, today);
        List<CategoryQualityDto> categories = feedbackService.categorySummary(from, today);

        assertEquals(summary.getTotal(), card.getTotal());
        assertEquals(summary.getUseful(), card.getUseful());
        assertEquals(summary.getRatio(), card.getRatio(), 1e-9);
        assertEquals(Math.min(weeks.size(), 4), card.getWeeks().size());
        assertEquals(Math.min(categories.size(), 5), card.getCategories().size());
        if (!weeks.isEmpty()) {
            assertEquals(weeks.get(weeks.size() - 1).getWeekStart(),
                    card.getWeeks().get(card.getWeeks().size() - 1).getWeekStart());
        }
        if (!categories.isEmpty()) {
            assertEquals(categories.get(0).getCategoryName(), card.getCategories().get(0).getCategoryName());
        }
        assertTrue(card.isMetricsAvailable());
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
