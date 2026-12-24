package com.femsq.database.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Пакетная вставка staging AggRow (C2 §6.6.9.5 / .7 / §6.11.9.1).
 *
 * @param stcSource  {@code AUTO|MANUAL}; null → AUTO
 * @param stcAutoKey авто-кандидат (до MANUAL)
 * @param months     12 месяцев млн ₽; null → 12 пустых
 * @param role       {@code COST|TOTAL}; null → COST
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
        Integer stcAutoKey,
        List<BigDecimal> months,
        String role
) {

    /** Источник штампа — автомат. */
    public static final String STC_AUTO = "AUTO";

    /** Источник штампа — ручной выбор оператора. */
    public static final String STC_MANUAL = "MANUAL";

    /** Статья структуры затрат. */
    public static final String ROLE_COST = "COST";

    /** Строка «Всего» агента, не статья stCost. */
    public static final String ROLE_TOTAL = "TOTAL";

    /**
     * Компактный конструктор: нормализует {@code stcSource}, месяцы и роль.
     */
    public ImpIpgLoadMonfAggRowInsert {
        if (stcSource == null || stcSource.isBlank()) {
            stcSource = STC_AUTO;
        } else {
            stcSource = stcSource.trim().toUpperCase();
        }
        months = copyMonths(months);
        if (role == null || role.isBlank()) {
            role = ROLE_COST;
        } else {
            role = role.trim().toUpperCase();
        }
        if (!ROLE_COST.equals(role) && !ROLE_TOTAL.equals(role)) {
            role = ROLE_COST;
        }
    }

    /**
     * Совместимый конструктор без месяцев и роли (тесты / HOLE).
     */
    public ImpIpgLoadMonfAggRowInsert(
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
            Integer stcAutoKey) {
        this(
                monfKey,
                aggKey,
                excelRow,
                name,
                code,
                limYear,
                stcKey,
                nameStatus,
                gridStatus,
                stcSource,
                stcAutoKey,
                null,
                ROLE_COST);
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

    /**
     * Вставка AUTO с месяцами и ролью (§6.11.9.1).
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
            String gridStatus,
            List<BigDecimal> months,
            String role) {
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
                stcKey,
                months,
                role);
    }

    /**
     * Строка «Всего» агента.
     */
    public boolean isAgentTotal() {
        return ROLE_TOTAL.equals(role);
    }

    /**
     * Год есть, все месяцы пустые — staging до §6.11.9.1.
     */
    public boolean monthsMissing() {
        if (limYear == null) {
            return false;
        }
        for (BigDecimal month : months) {
            if (month != null) {
                return false;
            }
        }
        return true;
    }

    /**
     * Копия с новым статусом сетки; месяцы и роль сохраняются.
     */
    public ImpIpgLoadMonfAggRowInsert withGridStatus(String grid) {
        return new ImpIpgLoadMonfAggRowInsert(
                monfKey,
                aggKey,
                excelRow,
                name,
                code,
                limYear,
                stcKey,
                nameStatus,
                grid,
                stcSource,
                stcAutoKey,
                months,
                role);
    }

    /**
     * Копия с новым штампом статьи; месяцы и роль сохраняются.
     */
    public ImpIpgLoadMonfAggRowInsert withStamp(
            Integer newStcKey,
            String newNameStatus,
            String newGridStatus,
            String newSource,
            Integer newAutoKey) {
        return new ImpIpgLoadMonfAggRowInsert(
                monfKey,
                aggKey,
                excelRow,
                name,
                code,
                limYear,
                newStcKey,
                newNameStatus,
                newGridStatus,
                newSource,
                newAutoKey,
                months,
                role);
    }

    /**
     * Копия 12 месяцев; недостающие — null.
     */
    public static List<BigDecimal> copyMonths(List<BigDecimal> source) {
        List<BigDecimal> copy = new ArrayList<>(12);
        for (int i = 0; i < 12; i++) {
            if (source != null && i < source.size()) {
                copy.add(source.get(i));
            } else {
                copy.add(null);
            }
        }
        return Collections.unmodifiableList(copy);
    }
}
