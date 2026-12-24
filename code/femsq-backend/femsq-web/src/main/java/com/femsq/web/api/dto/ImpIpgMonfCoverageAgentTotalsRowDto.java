package com.femsq.web.api.dto;

import java.math.BigDecimal;

/**
 * DTO строки «Покрытие → Итоги агента» (§6.11.9.3).
 */
public record ImpIpgMonfCoverageAgentTotalsRowDto(
        String role,
        Integer excelRow,
        Integer stcKey,
        String name,
        boolean inFilter,
        BigDecimal fileYear,
        BigDecimal fileMonthSum,
        BigDecimal utPlYear,
        BigDecimal utPlMonthSum,
        BigDecimal ipgPnYear,
        BigDecimal diffFileUtPl,
        BigDecimal diffFileIpgp,
        BigDecimal yearMonthsDelta,
        String klass) {
}
