package com.example.bartexchangeai.controller;

import com.example.bartexchangeai.dto.recommendation.CategoryQualityDto;
import com.example.bartexchangeai.dto.recommendation.QualitySummaryDto;
import com.example.bartexchangeai.dto.recommendation.WeeklyQualityDto;
import com.example.bartexchangeai.dto.recommendation.RecommendationFeedbackDto;
import com.example.bartexchangeai.exception.InvalidOperationException;
import com.example.bartexchangeai.exception.ResourceNotFoundException;
import com.example.bartexchangeai.service.RecommendationFeedbackService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecommendationFeedbackControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private RecommendationFeedbackService feedbackService;

    @Test
    @WithMockUser(username = "alice")
    void firstVoteReturns201() throws Exception {
        RecommendationFeedbackDto dto = new RecommendationFeedbackDto(
                100L, 10L, true, LocalDateTime.now(), LocalDateTime.now());
        when(feedbackService.rate("alice", 10L, true))
                .thenReturn(new RecommendationFeedbackService.FeedbackResult(dto, true));

        mockMvc.perform(post("/api/recommendations/10/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("useful", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.offerId").value(10))
                .andExpect(jsonPath("$.useful").value(true));
    }

    @Test
    @WithMockUser(username = "alice")
    void repeatedVoteReturns200() throws Exception {
        RecommendationFeedbackDto dto = new RecommendationFeedbackDto(
                100L, 10L, false, LocalDateTime.now(), LocalDateTime.now());
        when(feedbackService.rate("alice", 10L, false))
                .thenReturn(new RecommendationFeedbackService.FeedbackResult(dto, false));

        mockMvc.perform(post("/api/recommendations/10/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("useful", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.useful").value(false));
    }

    @Test
    @WithMockUser(username = "alice")
    void missingUsefulReturns400() throws Exception {
        mockMvc.perform(post("/api/recommendations/10/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void qualityReturnsSummaryForAdmin() throws Exception {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 30);
        when(feedbackService.summary(from, to))
                .thenReturn(new QualitySummaryDto(from, to, 10, 6, 0.6));

        mockMvc.perform(get("/api/recommendations/quality")
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(10))
                .andExpect(jsonPath("$.useful").value(6))
                .andExpect(jsonPath("$.ratio").value(0.6));
    }

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void weeklyReturnsRowsForAdmin() throws Exception {
        LocalDate firstWeek = LocalDate.of(2026, 11, 2);
        when(feedbackService.weeklySummary(null, null)).thenReturn(List.of(
                new WeeklyQualityDto(firstWeek, firstWeek.plusDays(6), 12, 9, 0.75),
                new WeeklyQualityDto(firstWeek.plusWeeks(2), firstWeek.plusWeeks(2).plusDays(6), 10, 3, 0.3)));

        mockMvc.perform(get("/api/recommendations/quality/weekly"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].weekStart").value("2026-11-02"))
                .andExpect(jsonPath("$[0].ratio").value(0.75));
    }

    @Test
    void weeklyWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/recommendations/quality/weekly"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "alice")
    void weeklyForRegularUserReturns403() throws Exception {
        mockMvc.perform(get("/api/recommendations/quality/weekly"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void weeklyInvalidPeriodReturns400() throws Exception {
        when(feedbackService.weeklySummary(any(), any()))
                .thenThrow(new InvalidOperationException("Начало периода позже конца"));

        mockMvc.perform(get("/api/recommendations/quality/weekly")
                        .param("from", "2026-12-01")
                        .param("to", "2026-11-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void weeklyEmptyPeriodReturnsEmptyArray() throws Exception {
        when(feedbackService.weeklySummary(null, null)).thenReturn(List.of());

        mockMvc.perform(get("/api/recommendations/quality/weekly"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void qualityByCategoryReturnsRowsForAdmin() throws Exception {
        when(feedbackService.categorySummary(null, null)).thenReturn(List.of(
                new CategoryQualityDto(1L, "Electronics", 10, 3, 0.3),
                new CategoryQualityDto(2L, "Books", 10, 9, 0.9)));

        mockMvc.perform(get("/api/recommendations/quality/by-category"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].categoryName").value("Electronics"))
                .andExpect(jsonPath("$[0].ratio").value(0.3));
    }

    @Test
    @WithMockUser(username = "alice")
    void qualityByCategoryForRegularUserReturns403() throws Exception {
        mockMvc.perform(get("/api/recommendations/quality/by-category"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void qualityByCategoryInvalidPeriodReturns400() throws Exception {
        when(feedbackService.categorySummary(any(), any()))
                .thenThrow(new InvalidOperationException("Начало периода позже конца"));

        mockMvc.perform(get("/api/recommendations/quality/by-category")
                        .param("from", "2026-12-01")
                        .param("to", "2026-11-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void qualityByCategoryEmptyPeriodReturnsEmptyArray() throws Exception {
        when(feedbackService.categorySummary(null, null)).thenReturn(List.of());

        mockMvc.perform(get("/api/recommendations/quality/by-category"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @WithMockUser(username = "alice")
    void qualityForRegularUserReturns403() throws Exception {
        mockMvc.perform(get("/api/recommendations/quality"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "alice", roles = "ADMIN")
    void qualityWithInvalidPeriodReturns400() throws Exception {
        when(feedbackService.summary(any(), any()))
                .thenThrow(new InvalidOperationException("Начало периода позже конца"));

        mockMvc.perform(get("/api/recommendations/quality")
                        .param("from", "2026-12-01")
                        .param("to", "2026-11-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void voteWithoutAuthenticationReturns401() throws Exception {
        mockMvc.perform(post("/api/recommendations/10/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("useful", true))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "alice")
    void unknownOfferReturns404() throws Exception {
        when(feedbackService.rate(anyString(), anyLong(), anyBoolean()))
                .thenThrow(new ResourceNotFoundException("Offer", 10L));

        mockMvc.perform(post("/api/recommendations/10/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("useful", true))))
                .andExpect(status().isNotFound());
    }
}
