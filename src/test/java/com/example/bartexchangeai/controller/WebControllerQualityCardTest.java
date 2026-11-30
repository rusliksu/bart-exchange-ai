package com.example.bartexchangeai.controller;

import com.example.bartexchangeai.dto.recommendation.CategoryQualityDto;
import com.example.bartexchangeai.dto.recommendation.QualityCardDto;
import com.example.bartexchangeai.dto.recommendation.WeeklyQualityDto;
import com.example.bartexchangeai.service.RecommendationFeedbackService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US1/US3/US4: что видит администратор, что не видят остальные, и как ведут себя заглушки.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebControllerQualityCardTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecommendationFeedbackService feedbackService;

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void adminSeesQualityCard() throws Exception {
        when(feedbackService.qualityCard(any(), any())).thenReturn(card());

        String html = getWeb();

        assertTrue(html.contains("Качество рекомендаций"), "карточка должна быть в HTML");
        assertTrue(html.contains(">10<"), "число оценок должно быть в HTML");
        assertTrue(html.contains("70.0%"), "доля должна быть в HTML");
        assertTrue(html.contains("Электроника: 30.0% (10 оценок)"));
    }

    @Test
    @WithMockUser(username = "bob")
    void regularUserDoesNotSeeQualityCard() throws Exception {
        String html = getWeb();

        assertFalse(html.contains("Качество рекомендаций"), "карточки не должно быть");
        assertFalse(html.contains("70.0%"), "чисел качества не должно быть");
        verify(feedbackService, never()).qualityCard(any(), any());
    }

    @Test
    void anonymousDoesNotSeeQualityCard() throws Exception {
        String html = getWeb();

        assertFalse(html.contains("Качество рекомендаций"));
        assertFalse(html.contains("70.0%"));
        verify(feedbackService, never()).qualityCard(any(), any());
    }

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void adminSeesPlaceholderWhenNoVotes() throws Exception {
        when(feedbackService.qualityCard(any(), any()))
                .thenReturn(new QualityCardDto(0L, 0L, 0.0, List.of(), List.of(), true, true));

        String html = getWeb();

        assertTrue(html.contains("Данных пока нет"));
        assertFalse(html.contains("70.0%"));
    }

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void adminSeesPlaceholderWhenMetricsFail() throws Exception {
        when(feedbackService.qualityCard(any(), any()))
                .thenReturn(new QualityCardDto(0L, 0L, 0.0, List.of(), List.of(), false, false));

        String html = getWeb();

        assertTrue(html.contains("Данные недоступны"));
        assertFalse(html.contains("Данных пока нет"));
    }

    private String getWeb() throws Exception {
        return mockMvc.perform(get("/web").locale(java.util.Locale.ENGLISH))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private QualityCardDto card() {
        LocalDate weekStart = LocalDate.of(2026, 11, 2);
        return new QualityCardDto(10L, 7L, 0.7,
                List.of(new WeeklyQualityDto(weekStart, weekStart.plusDays(6), 10L, 7L, 0.7)),
                List.of(new CategoryQualityDto(1L, "Электроника", 10L, 3L, 0.3)),
                false, true);
    }
}
