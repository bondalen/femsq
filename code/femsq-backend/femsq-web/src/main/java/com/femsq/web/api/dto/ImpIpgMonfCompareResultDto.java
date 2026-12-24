package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO итога §6.7 / §6.9.1.8 / §6.7.x / §6.11.9.4 compare.
 */
public record ImpIpgMonfCompareResultDto(
        int monfKey,
        int utPlKey,
        int ipgKey,
        int rowCount,
        int axisTOkCount,
        int excelOkCount,
        int gipOkCount,
        int partCount,
        int partOkCount,
        int axisCOkCount,
        int axisCChecked,
        int monthAxisOkCount,
        int monthAxisChecked,
        List<ImpIpgMonfCompareRowDto> rows,
        String logHtml,
        ImpIpgMonfCoverageAgentTotalsDto agentTotals) {
}
