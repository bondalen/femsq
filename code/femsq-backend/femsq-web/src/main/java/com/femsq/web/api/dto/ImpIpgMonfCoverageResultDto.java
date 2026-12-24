package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO итога покрытия §6.11 / §6.11.5–.6 (зерно + агент×схема + N_excel).
 */
public record ImpIpgMonfCoverageResultDto(
        int monfKey,
        int utPlKey,
        int ipgKey,
        int rowCount,
        int coveredCount,
        int missingCount,
        int okCount,
        int deltaCount,
        int sitePassCount,
        int stubSchemePointCount,
        int stubAfterPlanCount,
        int excelRowCount,
        int excelSitePassCount,
        int excelPassportCount,
        List<ImpIpgMonfCoverageRowDto> rows,
        List<ImpIpgMonfCoverageAgShRowDto> agShRows,
        ImpIpgMonfCoverageAgentTotalsDto agentTotals) {
}
