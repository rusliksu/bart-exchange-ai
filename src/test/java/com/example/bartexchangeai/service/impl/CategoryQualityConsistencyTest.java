package com.example.bartexchangeai.service.impl;

import com.example.bartexchangeai.dto.recommendation.CategoryQualityDto;
import com.example.bartexchangeai.dto.recommendation.QualitySummaryDto;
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

/**
 * US3: сумма оценок по категориям равна общему количеству оценок за тот же период (SC-002).
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:category-quality-consistency;DB_CLOSE_DELAY=-1"
})
@ActiveProfiles("test")
@Transactional
class CategoryQualityConsistencyTest {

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
    void categoryTotalsMatchOverallSummary() {
        User alice = createUser("alice-consistency");
        User bob = createUser("bob-consistency");
        Category electronics = createCategory("Electronics-consistency");
        Category books = createCategory("Books-consistency");
        Offer laptop = createOffer("Laptop", electronics, bob);
        Offer book = createOffer("Book", books, bob);

        feedbackRepository.save(feedback(alice, laptop, true));
        feedbackRepository.save(feedback(bob, laptop, false));
        feedbackRepository.save(feedback(alice, book, true));

        LocalDate today = LocalDate.now();
        List<CategoryQualityDto> rows = feedbackService.categorySummary(today, today);
        QualitySummaryDto summary = feedbackService.summary(today, today);

        long categoryTotal = rows.stream().mapToLong(CategoryQualityDto::getTotal).sum();
        assertEquals(summary.getTotal(), categoryTotal);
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
