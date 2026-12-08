package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Пакетная вставка staging RowRev.
 */
public record ImpIpgLoadMonfRowRevInsert(
        int monfKey,
        int shKey,
        int excelRow,
        String code,
        String name,
        BigDecimal limYear,
        BigDecimal[] quarters,
        BigDecimal[] months,
        String reason,
        String note
) {
}
