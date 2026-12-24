package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO staging-строки cost ∈ AGG ({@code ags.impIpgLoadMonfAggRow}), C2 §6.6.9.5 / .7 / §6.11.9.1.
 *
 * <p>{@code limYear} и {@code months} в GraphQL — Float; в БД decimal(23,8).
 * Поля пути/подсказки — вычисляемые для UI обзора (не колонки БД).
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
        /** {@code AUTO|MANUAL}. */
        String stcSource,
        Integer stcAutoKey,
        String nameStatus,
        String gridStatus,
        /** ISO-8601 local datetime или null. */
        String created,
        String domainPath,
        Integer domainDepth,
        Integer missingParentKey,
        String missingParentName,
        String actionHint,
        /** {@code COST|TOTAL}. */
        String role,
        /** 12 месяцев млн ₽. */
        List<Double> months) {
}
