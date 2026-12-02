package com.femsq.web.api.dto;

/**
 * DTO диапазона схем Monf ({@code ags.impIpgLoadMonfSh}), C2 §6.6.3.
 */
public record ImpIpgLoadMonfShDto(
        int id,
        int monfKey,
        int schemeKey,
        int num,
        int startRow,
        int endRow,
        String note,
        /** ISO-8601 local datetime или null. */
        String created) {
}
