package com.femsq.database.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Период отчётности агентов ({@code ags.ra_period}).
 *
 * @param key           PK
 * @param y             FK {@code yyyy.yKey}
 * @param m             FK {@code mmmm.mKey}
 * @param p             подпись («1-я половина» …)
 * @param rapDatePeriod дата периода (computed {@code ags.fnRaPeriodDate})
 * @param label         подпись choice: {@code yyyy, mCs, p}
 * @param yyyy          календарный год из {@code yyyy.yyyy}
 * @param mCs           подпись месяца из {@code mmmm.mCs}
 */
public record RaPeriod(
        Integer key,
        Integer y,
        Integer m,
        String p,
        LocalDate rapDatePeriod,
        String label,
        Integer yyyy,
        String mCs
) {

    public RaPeriod {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(y, "y");
        Objects.requireNonNull(m, "m");
        Objects.requireNonNull(p, "p");
    }
}
