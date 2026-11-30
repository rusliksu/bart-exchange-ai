package com.example.bartexchangeai.dto.recommendation;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QualitySummaryDto {

    private LocalDate from;
    private LocalDate to;
    private long total;
    private long useful;
    private double ratio;
}
