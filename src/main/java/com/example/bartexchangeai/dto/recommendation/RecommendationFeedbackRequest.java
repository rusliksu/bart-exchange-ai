package com.example.bartexchangeai.dto.recommendation;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationFeedbackRequest {

    @NotNull(message = "Поле useful обязательно")
    private Boolean useful;
}
