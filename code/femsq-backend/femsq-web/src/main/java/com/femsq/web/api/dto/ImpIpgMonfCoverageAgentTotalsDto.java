package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO блока «Покрытие → Итоги агента» (§6.11.9.3).
 */
public record ImpIpgMonfCoverageAgentTotalsDto(
        String verdict,
        String verdictLabel,
        boolean fileRefused,
        int qCount,
        int aCount,
        int sCount,
        String filterLabel,
        Integer totalExcelRow,
        List<ImpIpgMonfCoverageAgentTotalsRowDto> rows,
        List<ImpIpgMonfCoverageAgentTotalsMonthDto> months,
        List<String> problemLines) {
}
