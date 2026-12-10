package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO итога «Распознать cost» (B0+B1), C2 §6.6.9 UX C / .10 лог.
 */
public record ImpIpgMonfAggCostRecognizeResultDto(
        int monfKey,
        String filter,
        int aggWindowCount,
        int inAggCount,
        int stampedCount,
        int skippedFilter,
        int ambiguousCount,
        List<String> problems,
        List<ImpIpgMonfAggCostReviewRowDto> rows,
        String logHtml) {
}
