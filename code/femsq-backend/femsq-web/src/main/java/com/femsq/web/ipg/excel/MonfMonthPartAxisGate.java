package com.femsq.web.ipg.excel;

import com.femsq.database.model.IpgUtPlPnLmMnCell;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Gate §6.7.x: ∀ месяц m ∈ 1…12 сверка Σ PART(m) vs LmMn@212(m) (после {@code roundMln}).
 *
 * <p>Матрица статья×месяц — не в UI покрытия; сверка в Compare / post-Apply.
 * При scoped-фильтре (TRIPLET/CUSTOM) полный 212 может превышать Σ whitelist —
 * режим {@code scopedAllowSurplus}: mismatch только если ΣPART &gt; @212.
 */
public final class MonfMonthPartAxisGate {

    public static final int ST_TOTAL = 212;

    private MonfMonthPartAxisGate() {
    }

    /**
     * Расхождение по одному месяцу одного UtPlP.
     *
     * @param plPnKey   заголовок
     * @param month     1…12
     * @param sum212    Σ@212
     * @param sumParts  Σ PART
     * @param delta     sum212 − sumParts
     */
    public record MonthMismatch(
            int plPnKey,
            int month,
            BigDecimal sum212,
            BigDecimal sumParts,
            BigDecimal delta) {
    }

    /**
     * Итог по плану.
     *
     * @param checkedPlPn  UtPlP с ненулевым 212 или PART в каком-либо месяце
     * @param okPlPn       все 12 месяцев сошлись (==0)
     * @param mismatchMonths число месяцев с δ≠0
     * @param mismatches   детали (ограничить снаружи top-N)
     */
    public record Result(
            int checkedPlPn,
            int okPlPn,
            int mismatchMonths,
            List<MonthMismatch> mismatches) {
    }

    /**
     * Проверка ячеек LmMn плана (строгий ==, как ALL).
     *
     * @param cells    все ячейки плана (или одного UtPlP)
     * @param partKeys ключи PART; {@code null}/пусто → все stCost ≠ 212
     */
    public static Result evaluate(List<IpgUtPlPnLmMnCell> cells, Set<Integer> partKeys) {
        return evaluate(cells, partKeys, false);
    }

    /**
     * Проверка ячеек LmMn плана.
     *
     * @param cells               все ячейки плана
     * @param partKeys            ключи PART; пусто → все ≠ 212
     * @param scopedAllowSurplus  true → 212≥ΣPART ок; mismatch только ΣPART&gt;212
     */
    public static Result evaluate(
            List<IpgUtPlPnLmMnCell> cells,
            Set<Integer> partKeys,
            boolean scopedAllowSurplus) {
        Objects.requireNonNull(cells, "cells");
        Set<Integer> parts = normalizePartKeys(partKeys);

        // plPn → stc → month → lim
        Map<Integer, Map<Integer, Map<Integer, BigDecimal>>> byPn = new HashMap<>();
        for (IpgUtPlPnLmMnCell cell : cells) {
            if (cell == null) {
                continue;
            }
            int mn = cell.iuplpmMn();
            if (mn < 1 || mn > 12) {
                continue;
            }
            byPn
                    .computeIfAbsent(cell.iuplpmPlPn(), ignored -> new HashMap<>())
                    .computeIfAbsent(cell.iuplpmStCost(), ignored -> new HashMap<>())
                    .put(mn, FemsqMoney.roundMln(cell.iuplpmLim()));
        }

        int checked = 0;
        int ok = 0;
        int mismatchMonths = 0;
        List<MonthMismatch> mismatches = new ArrayList<>();

        for (Map.Entry<Integer, Map<Integer, Map<Integer, BigDecimal>>> e : byPn.entrySet()) {
            int plPn = e.getKey();
            Map<Integer, Map<Integer, BigDecimal>> byStc = e.getValue();
            Map<Integer, BigDecimal> totalByMn = byStc.getOrDefault(ST_TOTAL, Map.of());

            boolean any = false;
            boolean allOk = true;
            for (int m = 1; m <= 12; m++) {
                BigDecimal sum212 = FemsqMoney.nz(FemsqMoney.roundMln(totalByMn.get(m)));
                BigDecimal sumParts = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
                for (Map.Entry<Integer, Map<Integer, BigDecimal>> stcEntry : byStc.entrySet()) {
                    int stc = stcEntry.getKey();
                    if (stc == ST_TOTAL) {
                        continue;
                    }
                    if (!parts.isEmpty() && !parts.contains(stc)) {
                        continue;
                    }
                    sumParts = sumParts.add(FemsqMoney.nz(FemsqMoney.roundMln(stcEntry.getValue().get(m))));
                }
                sumParts = FemsqMoney.roundMln(sumParts);
                if (sum212.compareTo(BigDecimal.ZERO) == 0
                        && sumParts.compareTo(BigDecimal.ZERO) == 0) {
                    continue;
                }
                any = true;
                boolean monthOk = scopedAllowSurplus
                        ? sumParts.compareTo(sum212) <= 0
                        : sum212.compareTo(sumParts) == 0;
                if (!monthOk) {
                    allOk = false;
                    mismatchMonths++;
                    BigDecimal delta = FemsqMoney.roundMln(sum212.subtract(sumParts));
                    mismatches.add(new MonthMismatch(plPn, m, sum212, sumParts, delta));
                }
            }
            if (any) {
                checked++;
                if (allOk) {
                    ok++;
                }
            }
        }

        return new Result(checked, ok, mismatchMonths, List.copyOf(mismatches));
    }

    /**
     * Строка лога для mismatch.
     */
    public static String formatMismatch(MonthMismatch m) {
        return "месяц " + m.month()
                + " · пункт плана " + m.plPnKey()
                + " · «Всего» " + plain(m.sum212())
                + " · сумма статей фильтра " + plain(m.sumParts())
                + " · разница " + plain(m.delta());
    }

    private static Set<Integer> normalizePartKeys(Set<Integer> partKeys) {
        if (partKeys == null || partKeys.isEmpty()) {
            return Set.of();
        }
        Set<Integer> out = new HashSet<>();
        for (Integer key : partKeys) {
            if (key != null && key != ST_TOTAL) {
                out.add(key);
            }
        }
        return Set.copyOf(out);
    }

    private static String plain(BigDecimal v) {
        return v == null ? "—" : v.toPlainString();
    }
}
