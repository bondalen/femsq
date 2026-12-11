package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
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
 * L2 «Перенос на стройки» для «Ход» ProgPrep (C2 §6.6.9.12.1 / inventory G3).
 *
 * <p>RU-сводка: ∪, COST по stc, строек с/без COST, PENDING; без jargon {@code whitelist}/{@code nameMap}.
 */
public final class MonfB2HodLog {

    /** Top-N кодов ROOT без COST и разрезов по stc/схемам. */
    public static final int DEFAULT_TOP = 10;

    private MonfB2HodLog() {
    }

    /**
     * Счётчики и строки лога после B2.
     *
     * @param costCount         Row COST
     * @param pendingCount      PENDING (не распознано)
     * @param rootCount         ROOT-носители
     * @param rootsWithCost     ROOT с ≥1 COST того же кода
     * @param rootsWithoutCost  ROOT без COST того же кода
     * @param lines             готовые листья L2
     */
    public record Summary(
            int costCount,
            int pendingCount,
            int rootCount,
            int rootsWithCost,
            int rootsWithoutCost,
            List<String> lines) {
    }

    /**
     * Строит сводку B2 по staging после {@link MonfAggCostWhitelistTransfer}.
     *
     * @param rows       строки после переноса
     * @param unionKeys  ∪ stamped stcKey
     * @param nameMapSize размер карты имён для переноса
     * @param stcNames   stcKey → имя (DAG), может быть пусто
     * @param topN       лимит top-списков
     */
    public static Summary summarize(
            List<ImpIpgLoadMonfRow> rows,
            Set<Integer> unionKeys,
            int nameMapSize,
            Map<Integer, String> stcNames,
            int topN) {
        Objects.requireNonNull(rows, "rows");
        Objects.requireNonNull(unionKeys, "unionKeys");
        int limit = Math.max(1, topN);
        Map<Integer, String> names = stcNames == null ? Map.of() : stcNames;

        int cost = 0;
        int pending = 0;
        Map<Integer, Integer> costByStc = new HashMap<>();
        Map<Integer, Integer> costBySh = new HashMap<>();
        Set<String> costCodes = new HashSet<>();
        List<ImpIpgLoadMonfRow> roots = new ArrayList<>();

        for (ImpIpgLoadMonfRow row : rows) {
            String role = row.iilmrRole();
            if ("ROOT".equals(role) && row.iilmrMergedInto() == null && row.iilmrStcKey() == null) {
                roots.add(row);
            }
            if (MonfAggCostStamp.ROLE_COST.equals(role) && row.iilmrStcKey() != null) {
                cost++;
                costByStc.merge(row.iilmrStcKey(), 1, Integer::sum);
                costBySh.merge(row.iilmrSh(), 1, Integer::sum);
                String code = trim(row.iilmrCode());
                if (code != null) {
                    costCodes.add(code);
                }
            } else if ("PENDING".equals(role)) {
                pending++;
            }
        }

        int withCost = 0;
        Map<String, Integer> missingByCode = new LinkedHashMap<>();
        for (ImpIpgLoadMonfRow root : roots) {
            String code = trim(root.iilmrCode());
            if (code != null && costCodes.contains(code)) {
                withCost++;
            } else {
                String key = code == null ? "∅·r" + root.iilmrExcelRow() : code;
                missingByCode.merge(key, 1, Integer::sum);
            }
        }
        int withoutCost = roots.size() - withCost;

        List<String> lines = new ArrayList<>();
        lines.add("∪ пунктов = " + unionKeys.size()
                + " · имён для переноса = " + nameMapSize);
        lines.add("COST на стройках = " + cost
                + (unionKeys.isEmpty() ? "" : " · из ∪=" + unionKeys.size()));
        if (!costByStc.isEmpty()) {
            lines.add("по stc: " + formatStcCounts(costByStc, names, limit));
        }
        if (!costBySh.isEmpty()) {
            lines.add("по схемам staging: " + formatShCounts(costBySh, limit));
        }
        lines.add("строек (ROOT) = " + roots.size()
                + " · с COST из ∪ ≈ " + withCost
                + " · без COST ≈ " + withoutCost);
        if (!missingByCode.isEmpty()) {
            lines.add("без COST (top): " + formatTopCodes(missingByCode, limit));
        }
        lines.add("PENDING (не распознано) ≈ " + pending);

        return new Summary(
                cost,
                pending,
                roots.size(),
                withCost,
                withoutCost,
                List.copyOf(lines));
    }

    /**
     * Closing summary span B2.
     */
    public static String closing(Summary summary, int unionSize) {
        Objects.requireNonNull(summary, "summary");
        return "COST=" + summary.costCount()
                + " · ∪=" + unionSize
                + " · строек с COST≈" + summary.rootsWithCost()
                + " · PENDING≈" + summary.pendingCount();
    }

    private static String formatStcCounts(
            Map<Integer, Integer> counts, Map<Integer, String> names, int topN) {
        List<Map.Entry<Integer, Integer>> ranked = new ArrayList<>(counts.entrySet());
        ranked.sort(Comparator
                .<Map.Entry<Integer, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparingInt(Map.Entry::getKey));
        StringBuilder sb = new StringBuilder();
        int show = Math.min(topN, ranked.size());
        for (int i = 0; i < show; i++) {
            if (i > 0) {
                sb.append(" · ");
            }
            Map.Entry<Integer, Integer> e = ranked.get(i);
            String nm = names.get(e.getKey());
            if (nm == null || nm.isBlank()) {
                sb.append("stc=").append(e.getKey()).append('=').append(e.getValue());
            } else {
                sb.append('«').append(nm.trim()).append("» (")
                        .append(e.getKey()).append(")=").append(e.getValue());
            }
        }
        if (ranked.size() > show) {
            sb.append(" · … ещё ").append(ranked.size() - show);
        }
        return sb.toString();
    }

    private static String formatShCounts(Map<Integer, Integer> counts, int topN) {
        List<Map.Entry<Integer, Integer>> ranked = new ArrayList<>(counts.entrySet());
        ranked.sort(Comparator
                .<Map.Entry<Integer, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparingInt(Map.Entry::getKey));
        StringBuilder sb = new StringBuilder();
        int show = Math.min(topN, ranked.size());
        for (int i = 0; i < show; i++) {
            if (i > 0) {
                sb.append(" · ");
            }
            Map.Entry<Integer, Integer> e = ranked.get(i);
            sb.append("sh").append(e.getKey()).append('=').append(e.getValue());
        }
        if (ranked.size() > show) {
            sb.append(" · … ещё ").append(ranked.size() - show);
        }
        return sb.toString();
    }

    private static String formatTopCodes(Map<String, Integer> counts, int topN) {
        List<Map.Entry<String, Integer>> ranked = new ArrayList<>(counts.entrySet());
        ranked.sort(Comparator
                .<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparing(Map.Entry::getKey));
        StringBuilder sb = new StringBuilder();
        int show = Math.min(topN, ranked.size());
        for (int i = 0; i < show; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            Map.Entry<String, Integer> e = ranked.get(i);
            if (e.getValue() <= 1) {
                sb.append(e.getKey());
            } else {
                sb.append(e.getKey()).append('×').append(e.getValue());
            }
        }
        if (ranked.size() > show) {
            sb.append(" · … ещё ").append(ranked.size() - show);
        }
        return sb.toString();
    }

    private static String trim(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return code.trim();
    }
}
