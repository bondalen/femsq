package com.femsq.database.model;

import java.util.Objects;

/**
 * Lookup месяца для формы периода ({@code ags.mmmm}).
 *
 * @param mKey ключ
 * @param mCs  подпись («01 январь» …)
 */
public record RaPeriodMonthLookup(Integer mKey, String mCs) {

    public RaPeriodMonthLookup {
        Objects.requireNonNull(mKey, "mKey");
        Objects.requireNonNull(mCs, "mCs");
    }
}
