package com.femsq.web.api.dto;

/**
 * DTO строки обзора распознавания cost ∈ AGG (C2 §6.6.9 UX C).
 */
public record ImpIpgMonfAggCostReviewRowDto(
        Integer excelRow,
        String name,
        Integer stcKey,
        String role,
        String nameStatus,
        String gridStatus,
        Integer aggNum,
        Integer schemeKey) {
}
