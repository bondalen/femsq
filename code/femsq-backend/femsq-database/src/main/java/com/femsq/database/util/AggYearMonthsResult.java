package com.femsq.database.util;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Objects;

/**
 * Результат согласования оси T: {@code limYear ≟ Σ M01…M12} (ADR 012 / O2 DoD B).
 *
 * @param kind        класс δ
 * @param limYear     год после обработки
 * @param months      M01…M12 после обработки (длина 12)
 * @param deltaBefore δ = limYear − ΣM до fix
 * @param logCode     {@code AGG_*}
 */
public record AggYearMonthsResult(
        AggAxisKind kind,
        BigDecimal limYear,
        BigDecimal[] months,
        BigDecimal deltaBefore,
        String logCode
) {
    public AggYearMonthsResult {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(logCode, "logCode");
        months = months == null ? new BigDecimal[12] : Arrays.copyOf(months, 12);
    }

    /** Можно ли писать строку в домен (не BLOCK). */
    public boolean writable() {
        return kind != AggAxisKind.BLOCK;
    }
}
