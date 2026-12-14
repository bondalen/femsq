package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Σ месяцев LmMn по паре (plPn, stCost) — bulk Compare §6.10.6.4.
 *
 * @param plPnKey  заголовок {@code ipgUtPlP}
 * @param stCost   код затрат
 * @param limSum   сумма {@code iuplpmLim} по месяцам
 */
public record IpgUtPlPnLmMnStcSum(
        int plPnKey,
        int stCost,
        BigDecimal limSum
) {
}
