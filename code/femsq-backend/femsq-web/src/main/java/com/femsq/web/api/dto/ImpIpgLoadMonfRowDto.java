package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO строки staging Monf ({@code ags.impIpgLoadMonfRow}), C2 §6.6.3.
 *
 * <p>Суммы в GraphQL — Float (как Monf parse); в БД decimal(23,8).
 */
public record ImpIpgLoadMonfRowDto(
        int id,
        int monfKey,
        int shKey,
        int excelRow,
        String code,
        String name,
        Double limYear,
        List<Double> quarters,
        List<Double> months,
        Integer cstAgPn,
        Integer stcKey,
        Integer ipgPn,
        Integer ogKey,
        String role,
        Integer mergedInto,
        boolean blockHard,
        Integer blockStart,
        Integer blockEnd,
        String note,
        /** ISO-8601 local datetime или null. */
        String created) {
}
