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
 * L3 «Перенос статей структуры затрат на стройки» для «Ход» ProgPrep
 * (C2 §6.6.9.12.1 / читаемость §6.10.6.8).
 */
public final class MonfB2HodLog {

    /** L2-обёртка B→C. */
    public static final String PARENT_TITLE = "Статьи структуры затрат и коды строек";

    /** L3 перенос ∪ → строки статей. */
    public static final String TITLE = "Перенос статей структуры затрат на стройки";

    /** Top-N кодов / разрезов. */
    public static final int DEFAULT_TOP = 10;

    private MonfB2HodLog() {
    }

    /**
     * Счётчики и строки лога после переноса статей.
     *
     * @param costCount        строк статей (роль COST)
     * @param pendingCount     строк ещё без статьи
     * @param rootCount        строек с ролью ROOT (0 — если роли ещё не выставлены)
     * @param rootsWithCost    строек с ≥1 строкой статьи того же кода
     * @param rootsWithoutCost строек без статьи того же кода
     * @param lines            готовые листья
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
     * Строит сводку после {@link MonfAggCostWhitelistTransfer}.
     *
     * @param rows         строки после переноса
     * @param unionKeys    ∪ stamped stcKey
     * @param nameMapSize  размер карты имён для переноса
     * @param stcNames     stcKey → имя (DAG)
     * @param schemeNames  {@code iilmrSh} (iilmsKey) → отображаемое имя схемы
     * @param topN         лимит top-списков
     */
    public static Summary summarize(
            List<ImpIpgLoadMonfRow> rows,
            Set<Integer> unionKeys,
            int nameMapSize,
            Map<Integer, String> stcNames,
            Map<Integer, String> schemeNames,
            int topN) {
        Objects.requireNonNull(rows, "rows");
        Objects.requireNonNull(unionKeys, "unionKeys");
        int limit = Math.max(1, topN);
        Map<Integer, String> names = stcNames == null ? Map.of() : stcNames;
        Map<Integer, String> schemes = schemeNames == null ? Map.of() : schemeNames;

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
        lines.add("Статей из разбора агрегации: " + unionKeys.size()
                + " · имён для сопоставления: " + nameMapSize);
        lines.add("Проставлено строк статей: " + cost);
        if (!costByStc.isEmpty()) {
            lines.add("По статьям: " + formatStcCounts(costByStc, names, limit));
        }
        if (!costBySh.isEmpty()) {
            lines.add("По схемам: " + formatShCounts(costBySh, schemes, limit));
        }
        if (roots.isEmpty()) {
            // После свежего «Разобрать» роли строек ещё PENDING — не пугать ROOT=0.
            if (pending > 0) {
                lines.add("Строк ещё без статьи (ожидают следующих шагов): " + pending);
            }
        } else {
            lines.add("Строек: " + roots.size()
                    + " · со статьёй из переноса: " + withCost
                    + " · без статьи: " + withoutCost);
            if (!missingByCode.isEmpty()) {
                lines.add("Стройки без статьи (top): " + formatTopCodes(missingByCode, limit));
            }
            if (pending > 0) {
                lines.add("Строк ещё без статьи: " + pending);
            }
        }

        return new Summary(
                cost,
                pending,
                roots.size(),
                withCost,
                withoutCost,
                List.copyOf(lines));
    }

    /**
     * Совместимость: без имён схем.
     */
    public static Summary summarize(
            List<ImpIpgLoadMonfRow> rows,
            Set<Integer> unionKeys,
            int nameMapSize,
            Map<Integer, String> stcNames,
            int topN) {
        return summarize(rows, unionKeys, nameMapSize, stcNames, Map.of(), topN);
    }

    /** Closing L3 переноса. */
    public static String closing(Summary summary, int unionSize) {
        Objects.requireNonNull(summary, "summary");
        return "Готово · статей " + summary.costCount()
                + " · типов " + unionSize
                + " · без статьи " + summary.pendingCount();
    }

    /** Closing L2-обёртки. */
    public static String parentClosing(int articleRows, int uniqueCodes, int hitCodes) {
        return "Статьи и коды готовы · статей " + articleRows
                + " · кодов " + hitCodes + "/" + uniqueCodes;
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
                sb.append("статья ").append(e.getKey()).append(": ").append(e.getValue());
            } else {
                sb.append('«').append(nm.trim()).append("» (")
                        .append(e.getKey()).append("): ").append(e.getValue());
            }
        }
        if (ranked.size() > show) {
            sb.append(" · … ещё ").append(ranked.size() - show);
        }
        return sb.toString();
    }

    private static String formatShCounts(
            Map<Integer, Integer> counts, Map<Integer, String> schemeNames, int topN) {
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
            String nm = schemeNames.get(e.getKey());
            if (nm == null || nm.isBlank()) {
                sb.append("схема #").append(e.getKey()).append(": ").append(e.getValue());
            } else {
                sb.append(nm.trim()).append(": ").append(e.getValue());
            }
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
