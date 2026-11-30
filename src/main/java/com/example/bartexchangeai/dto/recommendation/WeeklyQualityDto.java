package com.example.bartexchangeai.dto.recommendation;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WeeklyQualityDto {

    private LocalDate weekStart;
    private LocalDate weekEnd;
    private long total;
    private long useful;
    private double ratio;
}
