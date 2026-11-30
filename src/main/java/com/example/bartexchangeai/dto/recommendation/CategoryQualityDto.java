package com.example.bartexchangeai.dto.recommendation;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CategoryQualityDto {

    private Long categoryId;
    private String categoryName;
    private long total;
    private long useful;
    private double ratio;
}
