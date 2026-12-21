package com.femsq.web.ipg.excel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Компактные сводки очереди сверки / вне сверки для «Ход» ProgPrep
 * (C2 §6.6.9.13.4 / four-baskets §4.5).
 *
 * <p>Привязка пунктов — очередь сверки с ИП; F — строки вне сверки; детали — вкладка
 * «Сверка с ИП».
 */
public final class MonfPassportBasketLog {

    /** Сколько кодов показывать в top-N по умолчанию. */
    public static final int DEFAULT_TOP_CODES = 10;

    private MonfPassportBasketLog() {
    }

    /**
     * Строки сводки очереди сверки с ИП.
     *
     * @param result результат {@link MonfPassportBaskets#build}
     * @param topN   лимит top-кодов (≥1)
     * @return строки лога (без HTML-экранирования)
     */
    public static List<String> basket2SummaryLines(MonfPassportBaskets.Result result, int topN) {
        Objects.requireNonNull(result, "result");
        int limit = Math.max(1, topN);
        List<MonfPassportBaskets.Basket2Row> rows = result.basket2();
        int a = 0;
        int b = 0;
        Map<String, Integer> byCode = new LinkedHashMap<>();
        for (MonfPassportBaskets.Basket2Row row : rows) {
            if (MonfPassportBaskets.VIEW_A.equals(row.view())) {
                a++;
            } else if (MonfPassportBaskets.VIEW_B.equals(row.view())) {
                b++;
            }
            String code = row.code() == null || row.code().isBlank() ? "∅" : row.code().trim();
            byCode.merge(code, 1, Integer::sum);
        }
        List<String> lines = new ArrayList<>(5);
        if (rows.isEmpty()) {
            lines.add("Очередь сверки с ИП: пуста");
            return List.copyOf(lines);
        }
        lines.add("Очередь сверки с ИП: " + rows.size());
        lines.add("· пункт ИП есть, стройка не привязана: " + a);
        lines.add("· пункта в ИП нет: " + b);
        if (!byCode.isEmpty()) {
            lines.add("Коды очереди: " + formatTopCounts(byCode, limit));
        }
        return List.copyOf(lines);
    }

    /**
     * Строки сводки корзины 4 для span F.
     *
     * @param result результат {@link MonfPassportBaskets#build}
     * @param topN   лимит top-кодов (≥1)
     * @return строки лога (без HTML-экранирования)
     */
    public static List<String> basket4SummaryLines(MonfPassportBaskets.Result result, int topN) {
        Objects.requireNonNull(result, "result");
        int limit = Math.max(1, topN);
        List<MonfPassportBaskets.Basket4Row> rows = result.basket4();
        Map<String, Integer> byRole = new LinkedHashMap<>();
        Map<String, Integer> byCode = new LinkedHashMap<>();
        for (MonfPassportBaskets.Basket4Row row : rows) {
            String role = row.role() == null || row.role().isBlank() ? "∅" : row.role().trim();
            byRole.merge(role, 1, Integer::sum);
            if (row.code() != null && !row.code().isBlank()) {
                byCode.merge(row.code().trim(), 1, Integer::sum);
            }
        }
        List<String> lines = new ArrayList<>(3);
        lines.add("корзина 4 · прочее / аудит ≈ " + rows.size());
        if (!byRole.isEmpty()) {
            lines.add("по ролям: " + formatOrderedCounts(byRole));
        }
        if (!byCode.isEmpty()) {
            lines.add("top коды: " + formatTopCounts(byCode, limit));
        }
        return List.copyOf(lines);
    }

    /**
     * Одна строка-проблема вместо простыни {@code D row …}.
     *
     * @param basket2Count размер корзины 2
     * @return сообщение или {@code null}, если очередь пуста
     */
    public static String basket2ProblemLine(int basket2Count) {
        if (basket2Count <= 0) {
            return null;
        }
        return "Очередь сверки с ИП: " + basket2Count
                + " · открыть вкладку «Сверка с ИП»";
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

    private static String formatOrderedCounts(Map<String, Integer> counts) {
        List<Map.Entry<String, Integer>> ranked = new ArrayList<>(counts.entrySet());
        ranked.sort(Comparator
                .<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparing(Map.Entry::getKey));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ranked.size(); i++) {
            if (i > 0) {
                sb.append(" · ");
            }
            Map.Entry<String, Integer> e = ranked.get(i);
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }
}
