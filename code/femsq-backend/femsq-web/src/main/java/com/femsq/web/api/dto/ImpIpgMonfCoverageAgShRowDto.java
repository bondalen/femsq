package com.femsq.web.api.dto;

import java.math.BigDecimal;

/**
 * DTO сводки агент×схема §6.11.6 (Access GrAgSh).
 */
public record ImpIpgMonfCoverageAgShRowDto(
        String agentName,
        int schemeKey,
        String schemeName,
        int pointCount,
        int coveredCount,
        int missingCount,
        int sitePassCount,
        BigDecimal sumSmTtl,
        BigDecimal sumUtPlLim,
        BigDecimal diffSm,
        boolean stubScheme,
        boolean stubAfterPlan) {
}
