package com.femsq.database.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Staging-строка cost ∈ AGG ({@code ags.impIpgLoadMonfAggRow}), C2 §6.6.9.5 / .7 / §6.11.9.1.
 *
 * @param iilmarKey         PK
 * @param iilmarMonf        FK {@code impIpgLoadMonf}
 * @param iilmarAgg         FK {@code impIpgLoadMonfAgg}
 * @param iilmarExcelRow    строка Excel ({@code <0} — синтетика HOLE)
 * @param iilmarName        имя
 * @param iilmarCode        код
 * @param iilmarLimYear     lim год (млн ₽, scale 8)
 * @param iilmarStcKey      штамп stCost (авто или ручной)
 * @param iilmarStcSource   {@code AUTO|MANUAL}
 * @param iilmarStcAutoKey  авто-кандидат до ручного выбора
 * @param iilmarNameStatus  {@code OK|NONE|AMBIGUOUS|FILTERED|WARN_FILTER}
 * @param iilmarGridStatus  сетка B1s
 * @param iilmarCreated     создано
 * @param months            12 месяцев млн ₽
 * @param iilmarRole        {@code COST|TOTAL}
 */
public record ImpIpgLoadMonfAggRow(
        int iilmarKey,
        int iilmarMonf,
        int iilmarAgg,
        int iilmarExcelRow,
        String iilmarName,
        String iilmarCode,
        BigDecimal iilmarLimYear,
        Integer iilmarStcKey,
        String iilmarStcSource,
        Integer iilmarStcAutoKey,
        String iilmarNameStatus,
        String iilmarGridStatus,
        LocalDateTime iilmarCreated,
        List<BigDecimal> months,
        String iilmarRole
) {

    /**
     * Компактный конструктор: нормализует месяцы и роль.
     */
    public ImpIpgLoadMonfAggRow {
        months = ImpIpgLoadMonfAggRowInsert.copyMonths(months);
        if (iilmarRole == null || iilmarRole.isBlank()) {
            iilmarRole = ImpIpgLoadMonfAggRowInsert.ROLE_COST;
        } else {
            iilmarRole = iilmarRole.trim().toUpperCase();
        }
    }

    /**
     * Совместимый конструктор без месяцев (legacy mapping).
     */
    public ImpIpgLoadMonfAggRow(
            int iilmarKey,
            int iilmarMonf,
            int iilmarAgg,
            int iilmarExcelRow,
            String iilmarName,
            String iilmarCode,
            BigDecimal iilmarLimYear,
            Integer iilmarStcKey,
            String iilmarStcSource,
            Integer iilmarStcAutoKey,
            String iilmarNameStatus,
            String iilmarGridStatus,
            LocalDateTime iilmarCreated) {
        this(
                iilmarKey,
                iilmarMonf,
                iilmarAgg,
                iilmarExcelRow,
                iilmarName,
                iilmarCode,
                iilmarLimYear,
                iilmarStcKey,
                iilmarStcSource,
                iilmarStcAutoKey,
                iilmarNameStatus,
                iilmarGridStatus,
                iilmarCreated,
                null,
                ImpIpgLoadMonfAggRowInsert.ROLE_COST);
    }

    /**
     * Строка «Всего» агента.
     */
    public boolean isAgentTotal() {
        return ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL.equals(iilmarRole);
    }
}
