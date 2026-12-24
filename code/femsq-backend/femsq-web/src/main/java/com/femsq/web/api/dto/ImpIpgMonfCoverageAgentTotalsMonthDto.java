package com.femsq.web.api.dto;

import java.math.BigDecimal;

/**
 * DTO месяца «Всего» на «Покрытии» (§6.11.9.3).
 */
public record ImpIpgMonfCoverageAgentTotalsMonthDto(
        int month,
        BigDecimal file,
        BigDecimal utPl,
        BigDecimal diff,
        String klass) {
}
