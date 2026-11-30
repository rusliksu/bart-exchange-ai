package com.example.bartexchangeai.service;

import com.example.bartexchangeai.dto.recommendation.CategoryQualityDto;
import com.example.bartexchangeai.dto.recommendation.QualitySummaryDto;
import com.example.bartexchangeai.dto.recommendation.QualityCardDto;
import com.example.bartexchangeai.dto.recommendation.RecommendationFeedbackDto;
import com.example.bartexchangeai.dto.recommendation.WeeklyQualityDto;

import java.time.LocalDate;
import java.util.List;

public interface RecommendationFeedbackService {

    FeedbackResult rate(String username, Long offerId, boolean useful);

    QualitySummaryDto summary(LocalDate from, LocalDate to);

    List<CategoryQualityDto> categorySummary(LocalDate from, LocalDate to);

    List<WeeklyQualityDto> weeklySummary(LocalDate from, LocalDate to);

    QualityCardDto qualityCard(LocalDate from, LocalDate to);

    record FeedbackResult(RecommendationFeedbackDto feedback, boolean created) {
    }
}
