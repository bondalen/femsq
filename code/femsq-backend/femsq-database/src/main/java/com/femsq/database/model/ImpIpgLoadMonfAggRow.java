package com.femsq.database.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Staging-строка cost ∈ AGG ({@code ags.impIpgLoadMonfAggRow}), C2 §6.6.9.5 / .7.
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
        LocalDateTime iilmarCreated
) {
}
