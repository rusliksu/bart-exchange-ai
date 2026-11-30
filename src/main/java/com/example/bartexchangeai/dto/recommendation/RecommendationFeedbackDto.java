package com.example.bartexchangeai.dto.recommendation;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationFeedbackDto {

    private Long id;
    private Long offerId;
    private boolean useful;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
