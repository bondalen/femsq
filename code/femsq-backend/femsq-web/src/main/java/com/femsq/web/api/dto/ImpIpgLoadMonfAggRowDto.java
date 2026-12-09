package com.femsq.web.api.dto;

/**
 * DTO staging-строки cost ∈ AGG ({@code ags.impIpgLoadMonfAggRow}), C2 §6.6.9.5.
 *
 * <p>{@code limYear} в GraphQL — Float; в БД decimal(23,8).
 */
public record ImpIpgLoadMonfAggRowDto(
        int id,
        int monfKey,
        int aggKey,
        int excelRow,
        String name,
        String code,
        Double limYear,
        Integer stcKey,
        String nameStatus,
        String gridStatus,
        /** ISO-8601 local datetime или null. */
        String created) {
}
