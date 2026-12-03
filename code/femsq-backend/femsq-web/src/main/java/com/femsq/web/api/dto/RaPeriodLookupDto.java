package com.femsq.web.api.dto;

import java.time.LocalDate;

/**
 * Lookup периода отчёта (enriched, Access {@code ra_period_choice}).
 */
public record RaPeriodLookupDto(
        Integer key,
        String p,
        Integer y,
        Integer m,
        LocalDate rapDatePeriod,
        String label,
        Integer yyyy,
        String mCs
) {
}
