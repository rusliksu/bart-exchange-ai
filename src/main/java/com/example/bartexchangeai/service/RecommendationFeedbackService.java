package com.example.bartexchangeai.service;

import com.example.bartexchangeai.dto.recommendation.QualitySummaryDto;
import com.example.bartexchangeai.dto.recommendation.RecommendationFeedbackDto;

import java.time.LocalDate;

public interface RecommendationFeedbackService {

    FeedbackResult rate(String username, Long offerId, boolean useful);

    QualitySummaryDto summary(LocalDate from, LocalDate to);

    record FeedbackResult(RecommendationFeedbackDto feedback, boolean created) {
    }
}
