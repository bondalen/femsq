package com.femsq.web.api.dto;

/**
 * GraphQL DTO кандидата staging ROOT для корзины 2.
 */
public record ImpIpgMonfPassportStagingRefDto(
        int rowKey,
        int excelRow,
        int shKey,
        String name,
        Double limYear,
        Integer ogKey,
        String label) {
}
