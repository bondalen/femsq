package com.femsq.web.ipg.excel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * L2 C/D и агрегаты «Проблемы» для «Ход» ProgPrep (C2 §6.6.9.12.2 / inventory G4–G5/G12).
 *
 * <p>RU-сводки без построчной простыни; top-N кодов для «не найдено» / промахов D.
 */
public final class MonfCdHodLog {

    /** Top-N кодов по умолчанию. */
    public static final int DEFAULT_TOP = 10;

    private MonfCdHodLog() {
    }

    /**
     * Листья L2 C: коды → cstAgPn.
     *
     * @param uniqueCodes  уникальных кодов в staging
     * @param hitCodes     кодов с найденным cstAgPn
     * @param stampedRows  строк со штампом cstAgPn
     * @param missingRows  ROOT/COST без cstAgPn
     * @param missingByCode код → число строк без cstAgPn
     * @param topN         лимит top
     */
    public static List<String> cSummaryLines(
            int uniqueCodes,
            int hitCodes,
            int stampedRows,
            int missingRows,
            Map<String, Integer> missingByCode,
            int topN) {
        Objects.requireNonNull(missingByCode, "missingByCode");
        int limit = Math.max(1, topN);
        List<String> lines = new ArrayList<>(4);
        lines.add("кодов в staging = " + uniqueCodes
                + " · найдено в cstAgPn = " + hitCodes
                + " · строк со штампом = " + stampedRows);
        if (missingRows <= 0) {
            lines.add("без cstAgPn (ROOT/COST) ≈ 0");
        } else {
            lines.add("без cstAgPn (ROOT/COST) ≈ " + missingRows);
            if (!missingByCode.isEmpty()) {
                lines.add("не найдено (top): " + formatTopCounts(missingByCode, limit));
            }
        }
        return List.copyOf(lines);
    }

    /**
     * Closing span C.
     */
    public static String cClosing(int stampedRows, int missingRows) {
        return "C cstAgPn · штамп=" + stampedRows
                + (missingRows > 0 ? " · без кода≈" + missingRows : "");
    }

    /**
     * Одна строка-проблема вместо N× {@code C row …}.
     *
     * @return сообщение или {@code null}
     */
    public static String cProblemLine(int missingRows) {
        if (missingRows <= 0) {
            return null;
        }
        return "C · нет cstAgPn у ROOT/COST ≈ " + missingRows
                + " (детали — L2 C / top кодов)";
    }

    /**
     * Листья L2 D: промахи матча, сгруппированные по коду (дополняет сводку корзины 2).
     *
     * @param missByCode код → число промахов D
     * @param topN       лимит
     */
    public static List<String> dMissSummaryLines(Map<String, Integer> missByCode, int topN) {
        Objects.requireNonNull(missByCode, "missByCode");
        if (missByCode.isEmpty()) {
            return List.of();
        }
        int limit = Math.max(1, topN);
        int total = missByCode.values().stream().mapToInt(Integer::intValue).sum();
        List<String> lines = new ArrayList<>(2);
        lines.add("промахи матча D ≈ " + total + " (по кодам — не в «Проблемы» построчно)");
        lines.add("промахи (top): " + formatTopCounts(missByCode, limit));
        return List.copyOf(lines);
    }

    /**
     * Closing span D.
     */
    public static String dClosing(int stampedIpg, int basket2Count, int missTotal) {
        StringBuilder sb = new StringBuilder();
        sb.append("D ipgPn=").append(stampedIpg)
                .append(" · корзина2=").append(basket2Count);
        if (missTotal > 0) {
            sb.append(" · промахи≈").append(missTotal);
        }
        return sb.toString();
    }

    private static String formatTopCounts(Map<String, Integer> counts, int topN) {
        List<Map.Entry<String, Integer>> ranked = new ArrayList<>(counts.entrySet());
        ranked.sort(Comparator
                .<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparing(Map.Entry::getKey));
        int show = Math.min(topN, ranked.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < show; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            Map.Entry<String, Integer> e = ranked.get(i);
            sb.append(e.getKey()).append('×').append(e.getValue());
        }
        if (ranked.size() > show) {
            sb.append(" · … ещё ").append(ranked.size() - show);
        }
        return sb.toString();
    }
}
