package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Месяц строки «Всего»: файл vs UtPl (C2 §6.11.9.3).
 *
 * @param month месяц 1…12
 * @param file  сумма файла после {@code roundMln}
 * @param utPl  сумма UtPl@212
 * @param diff  файл − UtPl
 * @param klass {@code OK|Q|A}
 */
public record ImpIpgMonfCoverageAgentTotalsMonth(
        int month,
        BigDecimal file,
        BigDecimal utPl,
        BigDecimal diff,
        String klass) {
}
