package com.femsq.web.api.dto;

/**
 * GraphQL DTO строки корзины 4 (аудит «прочего»).
 */
public record ImpIpgMonfPassportBasket4RowDto(
        String rowKey,
        int excelRow,
        int shKey,
        String role,
        String code,
        String name,
        Double limYear,
        Integer stcKey,
        String hint,
        Integer schemeKey,
        String schemeName) {
}
