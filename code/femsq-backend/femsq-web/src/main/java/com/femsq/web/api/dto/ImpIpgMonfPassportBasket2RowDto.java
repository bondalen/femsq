package com.femsq.web.api.dto;

import java.util.List;

/**
 * GraphQL DTO строки корзины 2 (очередь паспортов).
 */
public record ImpIpgMonfPassportBasket2RowDto(
        String rowKey,
        String view,
        String code,
        Integer ipgpKey,
        String ipgPnLabel,
        Double smTtl,
        Integer stagingRowKey,
        Integer stagingExcelRow,
        Integer stagingShKey,
        String stagingLabel,
        Double limExcel,
        Double delta,
        int candidatesCount,
        List<ImpIpgMonfPassportStagingRefDto> candidates,
        String status,
        Integer schemeKey,
        String schemeName) {
}
