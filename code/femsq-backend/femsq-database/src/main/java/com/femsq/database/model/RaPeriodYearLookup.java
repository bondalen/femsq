package com.femsq.database.model;

import java.util.Objects;

/**
 * Lookup года для формы периода ({@code ags.yyyy}).
 *
 * @param yKey ключ
 * @param yyyy календарный год
 */
public record RaPeriodYearLookup(Integer yKey, Integer yyyy) {

    public RaPeriodYearLookup {
        Objects.requireNonNull(yKey, "yKey");
        Objects.requireNonNull(yyyy, "yyyy");
    }
}
