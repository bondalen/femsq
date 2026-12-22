package com.femsq.web.ipg.excel;

import com.femsq.database.util.AggAxis;
import com.femsq.database.util.AggAxisKind;
import com.femsq.database.util.AggYearMonthsResult;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;

/**
 * Ось T для LdM: год — ключ сопоставления с пунктом ИП, его нельзя подменять суммой месяцев.
 *
 * <p>Q по-прежнему правит декабрь. Класс A общего {@link AggAxis} (год ← ΣM) на LdM
 * не применяется: год остаётся, строка не считается согласованной.
 */
public final class MonfLdMAxisT {

    private MonfLdMAxisT() {
    }

    /**
     * Сверяет год и месяцы, не меняя {@code limYear} при классе A.
     *
     * @param limYear год Excel / staging
     * @param months  12 месяцев
     * @return результат; при A {@code limYear} равен исходному после {@code roundMln}
     */
    public static AggYearMonthsResult reconcileKeepYear(BigDecimal limYear, BigDecimal[] months) {
        AggYearMonthsResult raw = AggAxis.reconcileYearMonthsMln(limYear, months);
        if (raw.kind() != AggAxisKind.AUTHOR_FIX) {
            return raw;
        }
        return new AggYearMonthsResult(
                AggAxisKind.AUTHOR_FIX,
                FemsqMoney.roundMln(limYear),
                raw.months(),
                raw.deltaBefore(),
                raw.logCode());
    }

    /**
     * Год после шага оси T допустим к записи только при OK и Q.
     *
     * @param kind класс δ
     * @return {@code true}, если год и месяцы согласованы (Q уже поправил декабрь)
     */
    public static boolean yearMonthsSettled(AggAxisKind kind) {
        return kind == AggAxisKind.OK || kind == AggAxisKind.QUANTUM_FIX;
    }
}
