package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Пакетная вставка staging AggRow (C2 §6.6.9.5).
 */
public record ImpIpgLoadMonfAggRowInsert(
        int monfKey,
        int aggKey,
        int excelRow,
        String name,
        String code,
        BigDecimal limYear,
        Integer stcKey,
        String nameStatus,
        String gridStatus
) {
}
