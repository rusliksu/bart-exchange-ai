package com.example.bartexchangeai.controller;

import com.example.bartexchangeai.dto.recommendation.CategoryQualityDto;
import com.example.bartexchangeai.dto.recommendation.QualitySummaryDto;
import com.example.bartexchangeai.dto.recommendation.WeeklyQualityDto;
import com.example.bartexchangeai.dto.recommendation.RecommendationFeedbackDto;
import com.example.bartexchangeai.dto.recommendation.RecommendationFeedbackRequest;
import com.example.bartexchangeai.service.RecommendationFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
@Tag(name = "Recommendation feedback", description = "Usefulness votes and quality summary")
public class RecommendationFeedbackController {

    private final RecommendationFeedbackService feedbackService;

    @PostMapping("/{offerId}/feedback")
    @Operation(summary = "Rate a recommendation as useful or not useful")
    public ResponseEntity<RecommendationFeedbackDto> rate(@PathVariable Long offerId,
                                                          @Valid @RequestBody RecommendationFeedbackRequest request,
                                                          Authentication authentication) {
        RecommendationFeedbackService.FeedbackResult result =
                feedbackService.rate(authentication.getName(), offerId, request.getUseful());
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.feedback());
    }

    @GetMapping("/quality/weekly")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Recommendation quality by calendar week (admin only)")
    public List<WeeklyQualityDto> qualityWeekly(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return feedbackService.weeklySummary(from, to);
    }

    @GetMapping("/quality/by-category")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Aggregate recommendation quality by offer category (admin only)")
    public List<CategoryQualityDto> qualityByCategory(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return feedbackService.categorySummary(from, to);
    }

    @GetMapping("/quality")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Aggregate recommendation quality for a period (admin only)")
    public QualitySummaryDto quality(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return feedbackService.summary(from, to);
    }
}
