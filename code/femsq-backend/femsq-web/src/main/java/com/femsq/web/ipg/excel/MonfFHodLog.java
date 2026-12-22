package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * L2 «Строки вне сверки с ИП» для «Ход» (C2 §6.10.9.3.2b).
 *
 * <p>Считает COST_FILTERED / PENDING / SKIP / доноров слияния. Нулевые отказы
 * в листья не пишет. Букву F и «корзину 4» оператору не показывает.
 */
public final class MonfFHodLog {

    /** Заголовок L2 без внутренней буквы F. */
    public static final String TITLE = "Строки вне сверки с ИП";

    /** Top-N схем. */
    public static final int DEFAULT_TOP = 10;

    private MonfFHodLog() {
    }

    /**
     * Сводка строк вне сверки.
     *
     * @param basket4Count     размер внутреннего набора «вне сверки»
     * @param pendingCount     PENDING
     * @param filteredCount    COST_FILTERED с ключом статьи
     * @param ambiguousCount   COST_FILTERED без ключа (имя неоднозначно)
     * @param skipCount        SKIP
     * @param donorCount       merged_into ≠ null
     * @param orphanRootCount  ROOT без ipgPn (не донор)
     * @param lines            листья лога
     */
    public record Summary(
            int basket4Count,
            int pendingCount,
            int filteredCount,
            int ambiguousCount,
            int skipCount,
            int donorCount,
            int orphanRootCount,
            List<String> lines) {

        /**
         * Есть строки, которые оператор должен разобрать: имя, пропуск, неоднозначность.
         */
        public boolean needsAttention() {
            return pendingCount > 0 || skipCount > 0 || ambiguousCount > 0;
        }
    }

    /**
     * Строит сводку по staging после PART.
     *
     * @param rows            строки после PART
     * @param baskets         селектор корзин 2/4
     * @param monfShToScheme  monfSh → ipgSh (может быть пусто)
     * @param schemeNames     ipgSh → имя
     * @param topN            лимит top схем
     */
    public static Summary summarize(
            List<ImpIpgLoadMonfRow> rows,
            MonfPassportBaskets.Result baskets,
            Map<Integer, Integer> monfShToScheme,
            Map<Integer, String> schemeNames,
            int topN) {
        Objects.requireNonNull(rows, "rows");
        Objects.requireNonNull(baskets, "baskets");
        int limit = Math.max(1, topN);
        Map<Integer, Integer> shMap = monfShToScheme == null ? Map.of() : monfShToScheme;
        Map<Integer, String> names = schemeNames == null ? Map.of() : schemeNames;

        int pending = 0;
        int filtered = 0;
        int ambiguous = 0;
        int donors = 0;
        int skip = 0;
        int orphans = 0;
        Map<String, Integer> outsideByScheme = new LinkedHashMap<>();

        for (ImpIpgLoadMonfRow row : rows) {
            if (row.iilmrMergedInto() != null) {
                donors++;
            }
            String role = row.iilmrRole();
            if ("PENDING".equals(role)) {
                pending++;
                bumpScheme(outsideByScheme, row, shMap, names);
            } else if (MonfCostPartBinder.ROLE_COST_FILTERED.equals(role)) {
                if (row.iilmrStcKey() == null) {
                    ambiguous++;
                } else {
                    filtered++;
                }
                bumpScheme(outsideByScheme, row, shMap, names);
            } else if ("SKIP".equals(role)) {
                skip++;
                bumpScheme(outsideByScheme, row, shMap, names);
            }
            if ("ROOT".equals(role)
                    && row.iilmrIpgPn() == null
                    && row.iilmrMergedInto() == null) {
                orphans++;
            }
        }

        int outside = baskets.basket4Count();
        List<String> lines = new ArrayList<>();
        lines.add("Вне сверки: " + outside);
        if (filtered > 0) {
            lines.add("Статья есть, но не входит в фильтр загрузки: " + filtered);
        }
        if (ambiguous > 0) {
            lines.add("Имя статьи неоднозначно: " + ambiguous);
            lines.add("Смотреть: «Статьи cost» → «Обзор»; стройки — «Сверка с ИП» → «Вне сверки»");
        }
        if (pending > 0) {
            lines.add("Не распознано: " + pending);
        }
        if (skip > 0) {
            lines.add("Пропущено при разборе: " + skip);
        }
        if (donors > 0) {
            lines.add("Слито в одну стройку (двоящур): " + donors);
        }
        if (!outsideByScheme.isEmpty()) {
            lines.add("По схемам: " + formatSchemeCounts(outsideByScheme, limit));
        }
        if (outside > 0) {
            lines.add("Подробности — вкладка «Сверка с ИП», грид «Вне сверки»");
        }
        if (orphans > 0) {
            lines.add("Стройки без пункта в ИП: " + orphans
                    + " (очередь сверки, не эти строки)");
        }

        return new Summary(
                outside,
                pending,
                filtered,
                ambiguous,
                skip,
                donors,
                orphans,
                List.copyOf(lines));
    }

    /**
     * Closing span сводки вне сверки.
     */
    public static String closing(Summary summary) {
        Objects.requireNonNull(summary, "summary");
        if (summary.needsAttention()) {
            int n = summary.pendingCount() + summary.skipCount() + summary.ambiguousCount();
            return "Есть неразобранные строки: " + n;
        }
        return "Готово · вне сверки " + summary.basket4Count();
    }

    private static void bumpScheme(
            Map<String, Integer> target,
            ImpIpgLoadMonfRow row,
            Map<Integer, Integer> monfShToScheme,
            Map<Integer, String> schemeNames) {
        Integer schemeKey = monfShToScheme.get(row.iilmrSh());
        String label;
        if (schemeKey == null) {
            label = "sh" + row.iilmrSh();
        } else {
            String nm = schemeNames.get(schemeKey);
            label = (nm == null || nm.isBlank())
                    ? "схема " + schemeKey
                    : "«" + nm.trim() + "»";
        }
        target.merge(label, 1, Integer::sum);
    }

    private static String formatSchemeCounts(Map<String, Integer> counts, int topN) {
        List<Map.Entry<String, Integer>> ranked = new ArrayList<>(counts.entrySet());
        ranked.sort(Comparator
                .<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparing(Map.Entry::getKey));
        int show = Math.min(topN, ranked.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < show; i++) {
            if (i > 0) {
                sb.append(" · ");
            }
            Map.Entry<String, Integer> e = ranked.get(i);
            sb.append(e.getKey()).append(' ').append(e.getValue());
        }
        if (ranked.size() > show) {
            sb.append(" · … ещё ").append(ranked.size() - show);
        }
        return sb.toString();
    }
}
