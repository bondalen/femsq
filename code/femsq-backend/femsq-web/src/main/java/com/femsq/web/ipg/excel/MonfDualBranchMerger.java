package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * ProgPrep G′: слияние multi-филиал ROOT → один носитель <strong>до</strong> D
 * (ADR 013 / C2 §6.6.5 · §6.6.9.13.0a).
 *
 * <p>Группа: один {@code code} САК с ≥2 разными ненулевыми {@code ogKey} (lim может
 * различаться — иначе Σ не сойдётся с {@code ipgpSmTtl}). Носитель — max
 * {@code limYear} @212; tie-break — меньший excelRow. Доноры → {@code merged_into}.
 */
public final class MonfDualBranchMerger {

    private MonfDualBranchMerger() {
    }

    /**
     * Итог шага G′.
     */
    public record Result(
            List<ImpIpgLoadMonfRow> rows,
            int groupCount,
            int mergedRowCount,
            List<String> logLines) {
    }

    /**
     * Применяет слияние двоящур (G′) к staging-строкам до матча D.
     */
    public static Result merge(List<ImpIpgLoadMonfRow> input) {
        Objects.requireNonNull(input, "input");
        Map<Integer, ImpIpgLoadMonfRow> byKey = new LinkedHashMap<>();
        for (ImpIpgLoadMonfRow row : input) {
            byKey.put(row.iilmrKey(), row);
        }
        Map<String, List<ImpIpgLoadMonfRow>> groups = new HashMap<>();
        for (ImpIpgLoadMonfRow row : input) {
            if (!isRootCandidate(row)) {
                continue;
            }
            String groupKey = groupKey(row);
            if (groupKey == null) {
                continue;
            }
            groups.computeIfAbsent(groupKey, ignored -> new ArrayList<>()).add(row);
        }

        int groupCount = 0;
        int mergedRowCount = 0;
        List<String> logLines = new ArrayList<>();

        for (Map.Entry<String, List<ImpIpgLoadMonfRow>> entry : groups.entrySet()) {
            List<ImpIpgLoadMonfRow> members = entry.getValue();
            Set<Integer> ogs = new HashSet<>();
            for (ImpIpgLoadMonfRow row : members) {
                if (row.iilmrOgKey() != null && hasNonZeroShare(row)) {
                    ogs.add(row.iilmrOgKey());
                }
            }
            if (ogs.size() < 2) {
                continue;
            }
            List<ImpIpgLoadMonfRow> active = new ArrayList<>();
            for (ImpIpgLoadMonfRow row : members) {
                if (row.iilmrOgKey() != null && ogs.contains(row.iilmrOgKey()) && hasNonZeroShare(row)) {
                    active.add(row);
                }
            }
            if (active.size() < 2) {
                continue;
            }
            groupCount++;
            active.sort(Comparator
                    .comparing((ImpIpgLoadMonfRow r) -> limOrZero(r), Comparator.reverseOrder())
                    .thenComparingInt(ImpIpgLoadMonfRow::iilmrExcelRow));
            ImpIpgLoadMonfRow carrier = active.get(0);
            boolean tie = active.size() > 1
                    && limOrZero(active.get(0)).compareTo(limOrZero(active.get(1))) == 0;
            BigDecimal lim = BigDecimal.ZERO;
            BigDecimal[] q = new BigDecimal[] {z(), z(), z(), z()};
            BigDecimal[] m = new BigDecimal[] {
                    z(), z(), z(), z(), z(), z(), z(), z(), z(), z(), z(), z()
            };
            for (ImpIpgLoadMonfRow row : active) {
                lim = add(lim, row.iilmrLimYear());
                q[0] = add(q[0], row.iilmrQ1());
                q[1] = add(q[1], row.iilmrQ2());
                q[2] = add(q[2], row.iilmrQ3());
                q[3] = add(q[3], row.iilmrQ4());
                m[0] = add(m[0], row.iilmrM01());
                m[1] = add(m[1], row.iilmrM02());
                m[2] = add(m[2], row.iilmrM03());
                m[3] = add(m[3], row.iilmrM04());
                m[4] = add(m[4], row.iilmrM05());
                m[5] = add(m[5], row.iilmrM06());
                m[6] = add(m[6], row.iilmrM07());
                m[7] = add(m[7], row.iilmrM08());
                m[8] = add(m[8], row.iilmrM09());
                m[9] = add(m[9], row.iilmrM10());
                m[10] = add(m[10], row.iilmrM11());
                m[11] = add(m[11], row.iilmrM12());
            }
            ImpIpgLoadMonfRow mergedCarrier = withMeasures(
                    carrier,
                    FemsqMoney.roundMln(lim),
                    roundAll(q),
                    roundAll(m),
                    null);
            byKey.put(mergedCarrier.iilmrKey(), mergedCarrier);
            StringBuilder others = new StringBuilder();
            for (int i = 1; i < active.size(); i++) {
                ImpIpgLoadMonfRow donor = active.get(i);
                ImpIpgLoadMonfRow zeroed = withMeasures(
                        donor,
                        BigDecimal.ZERO,
                        new BigDecimal[] {z(), z(), z(), z()},
                        new BigDecimal[] {
                                z(), z(), z(), z(), z(), z(), z(), z(), z(), z(), z(), z()
                        },
                        carrier.iilmrKey());
                byKey.put(zeroed.iilmrKey(), zeroed);
                mergedRowCount++;
                if (!others.isEmpty()) {
                    others.append(',');
                }
                others.append(donor.iilmrKey()).append("@og=").append(donor.iilmrOgKey());
            }
            String line = "G′ group " + entry.getKey()
                    + " carrier=" + carrier.iilmrKey()
                    + "@og=" + carrier.iilmrOgKey()
                    + " limΣ=" + FemsqMoney.roundMln(lim).toPlainString()
                    + " merged=[" + others + "]";
            if (tie) {
                line += " (tie-break: first excelRow)";
            }
            logLines.add(line);
        }

        return new Result(List.copyOf(byKey.values()), groupCount, mergedRowCount, List.copyOf(logLines));
    }

    private static boolean isRootCandidate(ImpIpgLoadMonfRow row) {
        return "ROOT".equals(row.iilmrRole())
                && row.iilmrMergedInto() == null
                && row.iilmrStcKey() == null;
    }

    /**
     * Ключ G′: код САК (lim не входит — split lim как раз повод к слиянию).
     */
    private static String groupKey(ImpIpgLoadMonfRow row) {
        if (row.iilmrCode() == null || row.iilmrCode().isBlank()) {
            return null;
        }
        return "code:" + row.iilmrCode().trim();
    }

    private static boolean hasNonZeroShare(ImpIpgLoadMonfRow row) {
        return limOrZero(row).compareTo(BigDecimal.ZERO) != 0;
    }

    private static BigDecimal limOrZero(ImpIpgLoadMonfRow row) {
        BigDecimal lim = FemsqMoney.roundMln(row.iilmrLimYear());
        return lim == null ? BigDecimal.ZERO : lim;
    }

    private static BigDecimal z() {
        return BigDecimal.ZERO;
    }

    private static BigDecimal add(BigDecimal left, BigDecimal right) {
        BigDecimal a = left == null ? BigDecimal.ZERO : left;
        BigDecimal b = right == null ? BigDecimal.ZERO : right;
        return a.add(b);
    }

    private static BigDecimal[] roundAll(BigDecimal[] values) {
        BigDecimal[] out = new BigDecimal[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = FemsqMoney.roundMln(values[i]);
        }
        return out;
    }

    private static ImpIpgLoadMonfRow withMeasures(
            ImpIpgLoadMonfRow row,
            BigDecimal limYear,
            BigDecimal[] q,
            BigDecimal[] m,
            Integer mergedInto) {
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
                row.iilmrIpgPn(),
                row.iilmrOgKey(),
                row.iilmrRole(),
                mergedInto,
                row.iilmrBlockHard(),
                row.iilmrBlockStart(),
                row.iilmrBlockEnd(),
                row.iilmrNote(),
                row.iilmrCreated());
    }
}
