package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Пакетная вставка staging Row (без stamps ProgPrep).
 */
public record ImpIpgLoadMonfRowInsert(
        int monfKey,
        int shKey,
        int excelRow,
        String code,
        String name,
        BigDecimal limYear,
        BigDecimal[] quarters,
        BigDecimal[] months,
        String role,
        String note
) {
}
