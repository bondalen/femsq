package com.femsq.web.api.dto;

import java.time.LocalDate;

/**
 * DTO периода {@code ags.ra_period}.
 */
public record RaPeriodDto(
        Integer key,
        Integer y,
        Integer m,
        String p,
        LocalDate rapDatePeriod,
        String label,
        Integer yyyy,
        String mCs
) {
}
