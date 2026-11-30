package com.example.bartexchangeai.mapper;

import com.example.bartexchangeai.dto.recommendation.RecommendationFeedbackDto;
import com.example.bartexchangeai.model.recommendation.RecommendationFeedback;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface RecommendationFeedbackMapper {

    @Mapping(source = "offer.id", target = "offerId")
    RecommendationFeedbackDto toDto(RecommendationFeedback feedback);
}
