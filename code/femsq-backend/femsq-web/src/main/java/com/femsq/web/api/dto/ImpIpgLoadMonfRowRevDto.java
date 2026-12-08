package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO ревизии staging Monf ({@code ags.impIpgLoadMonfRowRev}) — строка Excel вне Row с причиной.
 *
 * <p>Суммы в GraphQL — Float (как Row); в БД decimal(23,8).
 */
public record ImpIpgLoadMonfRowRevDto(
        int id,
        int monfKey,
        int shKey,
        int excelRow,
        String code,
        String name,
        Double limYear,
        List<Double> quarters,
        List<Double> months,
        String reason,
        String note,
        /** ISO-8601 local datetime или null. */
        String created) {
}
