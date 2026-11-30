package com.example.bartexchangeai.controller;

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
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Удаление оффера с оценками упирается во внешний ключ: API обязан ответить 409, а не 500.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OfferDeleteConflictTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private OfferRepository offerRepository;

    @Autowired
    private RecommendationFeedbackRepository feedbackRepository;

    @Test
    @WithMockUser(username = "admin-conflict", roles = "ADMIN")
    void offerWithFeedbackCannotBeDeleted() throws Exception {
        User owner = createUser("owner-conflict");
        User voter = createUser("voter-conflict");
        Category category = createCategory("ConflictCategory");
        Offer offer = createOffer("Conflict offer", category, owner);

        RecommendationFeedback feedback = new RecommendationFeedback();
        feedback.setUser(voter);
        feedback.setOffer(offer);
        feedback.setUseful(true);
        feedbackRepository.save(feedback);

        mockMvc.perform(delete("/api/offers/" + offer.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("целостность")));

        assertTrue(offerRepository.existsById(offer.getId()), "оффер не должен исчезнуть");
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
