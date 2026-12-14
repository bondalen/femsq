package com.femsq.database.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Нормализованная серия месяцев для bulk Apply (§6.6.11): один (plPn/ipgp, stCost).
 *
 * @param ipgpKey   пункт ИП
 * @param stCost    статья (212 = total + wide sync)
 * @param months12  длина 12; null/0 — месяц отсутствует
 * @param limYear   год (только stCost=212; иначе null)
 * @param quarters  длина 4 (только stCost=212; иначе null)
 */
public record IpgUtPlMonthSeriesWrite(
        int ipgpKey,
        int stCost,
        BigDecimal[] months12,
        BigDecimal limYear,
        BigDecimal[] quarters) {

    public IpgUtPlMonthSeriesWrite {
        Objects.requireNonNull(months12, "months12");
        if (months12.length != 12) {
            throw new IllegalArgumentException("months12 must be length 12");
        }
        if (stCost == 212) {
            Objects.requireNonNull(quarters, "quarters");
            if (quarters.length != 4) {
                throw new IllegalArgumentException("quarters must be length 4 for stCost=212");
            }
        }
    }
}
