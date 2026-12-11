package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.util.AggAxisKind;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * SE оси T для accept lim (§6.6.9.13.3 / four-baskets §3): авторитет {@code limYear},
 * δ → последний месяц с ненулевым lim, cascade влево (без ухода ниже 0).
 *
 * <p>Ось C (PART) — отдельно после stamp; здесь только ROOT@212 месяцы.
 */
public final class MonfAcceptLimSe {

    private MonfAcceptLimSe() {
    }

    /**
     * Итог SE по одной ROOT-строке.
     *
     * @param seMonthIndex 1..12 или {@code null}
     */
    public record Result(
            ImpIpgLoadMonfRow row,
            AggAxisKind kind,
            BigDecimal deltaBefore,
            Integer seMonthIndex,
            String logCode) {
    }

    /**
     * Устанавливает {@code limYear} и согласует месяцы SE; штампует {@code ipgPn}.
     *
     * @param row       ROOT-носитель
     * @param limYear   целевой SmTtl (уже roundMln)
     * @param ipgpKey   ключ пункта
     */
    public static Result apply(ImpIpgLoadMonfRow row, BigDecimal limYear, int ipgpKey) {
        Objects.requireNonNull(row, "row");
        BigDecimal year = FemsqMoney.roundMln(limYear);
        BigDecimal[] months = monthsOf(row);
        int scale = FemsqMoney.SCALE_MLN;

        boolean anyMonth = false;
        BigDecimal sum = BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP);
        for (int i = 0; i < 12; i++) {
            months[i] = FemsqMoney.roundMln(months[i]);
            if (isNonZero(months[i])) {
                anyMonth = true;
            }
            sum = sum.add(FemsqMoney.nz(months[i]));
        }

        boolean hasYear = isNonZero(year);
        if (!hasYear && !anyMonth) {
            ImpIpgLoadMonfRow stamped = withLimIpg(row, year, quartersOf(row), months, ipgpKey, false);
            return new Result(stamped, AggAxisKind.OK, BigDecimal.ZERO.setScale(scale), null, "SE_OK");
        }
        if (hasYear && !anyMonth) {
            ImpIpgLoadMonfRow stamped = withLimIpg(row, year, quartersOf(row), months, ipgpKey, false);
            return new Result(stamped, AggAxisKind.STRUCT, year, null, "SE_STRUCT");
        }
        if (!hasYear && anyMonth) {
            ImpIpgLoadMonfRow stamped = withLimIpg(row, year, quartersOf(row), months, ipgpKey, false);
            return new Result(stamped, AggAxisKind.STRUCT, sum.negate(), null, "SE_STRUCT");
        }

        BigDecimal delta = year.subtract(sum);
        BigDecimal absDelta = delta.abs();
        if (absDelta.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal[] q = deriveQuarters(months, hadQuarters(row));
            ImpIpgLoadMonfRow stamped = withLimIpg(row, year, q, months, ipgpKey, false);
            return new Result(stamped, AggAxisKind.OK, delta, null, "SE_OK");
        }

        // Accept lim — явное действие оператора: SE всегда пытаемся (A-hard не стопит).
        // BLOCK только если cascade не вмещается без ухода ниже 0.
        int seIdx = lastNonZeroIndex(months);
        BigDecimal remaining = delta;
        Integer appliedMonth = null;
        for (int i = seIdx; i >= 0; i--) {
            BigDecimal cur = FemsqMoney.nz(months[i]);
            BigDecimal next = cur.add(remaining);
            if (next.compareTo(BigDecimal.ZERO) >= 0) {
                months[i] = next.compareTo(BigDecimal.ZERO) == 0
                        ? null
                        : next.setScale(scale, RoundingMode.HALF_UP);
                remaining = BigDecimal.ZERO.setScale(scale);
                appliedMonth = i + 1;
                break;
            }
            if (i == 0) {
                // не вмещается без ухода ниже 0
                ImpIpgLoadMonfRow stamped = withLimIpg(
                        row, year, quartersOf(row), monthsOf(row), ipgpKey, true);
                return new Result(stamped, AggAxisKind.BLOCK, delta, null, "SE_BLOCK");
            }
            // уводим месяц в 0, остаток дальше влево
            months[i] = null;
            remaining = next;
        }
        if (remaining.compareTo(BigDecimal.ZERO) != 0 || appliedMonth == null) {
            ImpIpgLoadMonfRow stamped = withLimIpg(
                    row, year, quartersOf(row), monthsOf(row), ipgpKey, true);
            return new Result(stamped, AggAxisKind.BLOCK, delta, null, "SE_BLOCK");
        }

        for (int i = 0; i < 12; i++) {
            months[i] = FemsqMoney.roundMln(months[i]);
        }
        BigDecimal[] q = deriveQuarters(months, hadQuarters(row));
        AggAxisKind kind = absDelta.compareTo(FemsqMoney.EPS_Q_MLN) <= 0
                ? AggAxisKind.QUANTUM_FIX
                : AggAxisKind.AUTHOR_FIX;
        String code = kind == AggAxisKind.QUANTUM_FIX ? "SE_QUANTUM" : "SE_AUTHOR";
        ImpIpgLoadMonfRow stamped = withLimIpg(row, year, q, months, ipgpKey, false);
        return new Result(stamped, kind, delta, appliedMonth, code);
    }

    private static int lastNonZeroIndex(BigDecimal[] months) {
        for (int i = 11; i >= 0; i--) {
            if (isNonZero(months[i])) {
                return i;
            }
        }
        return 11;
    }

    private static boolean hadQuarters(ImpIpgLoadMonfRow row) {
        return isNonZero(row.iilmrQ1())
                || isNonZero(row.iilmrQ2())
                || isNonZero(row.iilmrQ3())
                || isNonZero(row.iilmrQ4());
    }

    private static BigDecimal[] deriveQuarters(BigDecimal[] months, boolean keep) {
        BigDecimal[] q = new BigDecimal[4];
        if (!keep) {
            return q;
        }
        for (int i = 0; i < 4; i++) {
            BigDecimal sum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
            for (int m = 0; m < 3; m++) {
                sum = sum.add(FemsqMoney.nz(months[i * 3 + m]));
            }
            q[i] = sum.compareTo(BigDecimal.ZERO) == 0 ? null : FemsqMoney.roundMln(sum);
        }
        return q;
    }

    private static BigDecimal[] monthsOf(ImpIpgLoadMonfRow row) {
        return new BigDecimal[] {
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12()
        };
    }

    private static BigDecimal[] quartersOf(ImpIpgLoadMonfRow row) {
        return new BigDecimal[] {
                FemsqMoney.roundMln(row.iilmrQ1()),
                FemsqMoney.roundMln(row.iilmrQ2()),
                FemsqMoney.roundMln(row.iilmrQ3()),
                FemsqMoney.roundMln(row.iilmrQ4())
        };
    }

    private static ImpIpgLoadMonfRow withLimIpg(
            ImpIpgLoadMonfRow row,
            BigDecimal limYear,
            BigDecimal[] q,
            BigDecimal[] m,
            int ipgpKey,
            boolean blockHard) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(),
                row.iilmrMonf(),
                row.iilmrSh(),
                row.iilmrExcelRow(),
                row.iilmrCode(),
                row.iilmrName(),
                limYear,
                q[0], q[1], q[2], q[3],
                m[0], m[1], m[2], m[3], m[4], m[5],
                m[6], m[7], m[8], m[9], m[10], m[11],
                row.iilmrCstAgPn(),
                row.iilmrStcKey(),
                ipgpKey,
                row.iilmrOgKey(),
                "ROOT",
                row.iilmrMergedInto(),
                blockHard,
                row.iilmrBlockStart(),
                row.iilmrBlockEnd(),
                row.iilmrNote(),
                row.iilmrCreated());
    }

    private static boolean isNonZero(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) != 0;
    }
}
