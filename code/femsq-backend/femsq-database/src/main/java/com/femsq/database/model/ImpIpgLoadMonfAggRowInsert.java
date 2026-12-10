package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Пакетная вставка staging AggRow (C2 §6.6.9.5 / .7).
 *
 * @param stcSource  {@code AUTO|MANUAL}; null → AUTO
 * @param stcAutoKey авто-кандидат (до MANUAL)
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
        String gridStatus,
        String stcSource,
        Integer stcAutoKey
) {

    /** Источник штампа — автомат. */
    public static final String STC_AUTO = "AUTO";

    /** Источник штампа — ручной выбор оператора. */
    public static final String STC_MANUAL = "MANUAL";

    /**
     * Компактный конструктор: нормализует {@code stcSource}.
     */
    public ImpIpgLoadMonfAggRowInsert {
        if (stcSource == null || stcSource.isBlank()) {
            stcSource = STC_AUTO;
        } else {
            stcSource = stcSource.trim().toUpperCase();
        }
    }

    /**
     * Вставка AUTO (тесты / штамп B1).
     */
    public static ImpIpgLoadMonfAggRowInsert auto(
            int monfKey,
            int aggKey,
            int excelRow,
            String name,
            String code,
            BigDecimal limYear,
            Integer stcKey,
            String nameStatus,
            String gridStatus) {
        return new ImpIpgLoadMonfAggRowInsert(
                monfKey,
                aggKey,
                excelRow,
                name,
                code,
                limYear,
                stcKey,
                nameStatus,
                gridStatus,
                STC_AUTO,
                stcKey);
    }
}
