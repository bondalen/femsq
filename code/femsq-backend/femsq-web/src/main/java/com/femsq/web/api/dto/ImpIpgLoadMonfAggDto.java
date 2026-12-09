package com.femsq.web.api.dto;

/**
 * DTO AGG-окна Monf ({@code ags.impIpgLoadMonfAgg}), C2 §6.6.9.
 */
public record ImpIpgLoadMonfAggDto(
        int id,
        int monfKey,
        /** {@code null} — общий блок агента. */
        Integer schemeKey,
        int num,
        int startRow,
        int endRow,
        String note,
        /** ISO-8601 local datetime или null. */
        String created) {
}
