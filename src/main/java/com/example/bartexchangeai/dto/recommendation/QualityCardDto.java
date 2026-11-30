package com.example.bartexchangeai.dto.recommendation;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QualityCardDto {

    private long total;
    private long useful;
    private double ratio;
    private List<WeeklyQualityDto> weeks;
    private List<CategoryQualityDto> categories;
    private boolean empty;
    private boolean metricsAvailable;
}
