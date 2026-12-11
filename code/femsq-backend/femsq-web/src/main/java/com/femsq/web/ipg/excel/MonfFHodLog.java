package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * L1 F «Прочее / нераспознанное» для «Ход» (C2 §6.6.9.12.3 / inventory G7).
 *
 * <p>Классификация PENDING / COST_FILTERED / доноры / сироты ROOT; не путать с очередью
 * паспортов (корзина 2 / D).
 */
public final class MonfFHodLog {

    /** Top-N кодов / схем. */
    public static final int DEFAULT_TOP = 10;

    private MonfFHodLog() {
    }

    /**
     * Сводка F.
     *
     * @param basket4Count    размер корзины 4
     * @param pendingCount    PENDING
     * @param filteredCount   COST_FILTERED
     * @param donorCount      merged_into ≠ null
     * @param orphanRootCount ROOT без ipgPn (не донор)
     * @param lines           листья лога
     */
    public record Summary(
            int basket4Count,
            int pendingCount,
            int filteredCount,
            int donorCount,
            int orphanRootCount,
            List<String> lines) {
    }

    /**
     * Строит сводку по staging после PART.
     *
     * @param rows            строки после PART
     * @param baskets         селектор корзин 2/4
     * @param monfShToScheme  monfSh → ipgSh (может быть пусто)
     * @param schemeNames     ipgSh → имя
     * @param topN            лимит top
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
        int donors = 0;
        int skip = 0;
        int orphans = 0;
        Map<String, Integer> pendingByScheme = new LinkedHashMap<>();
        Map<String, Integer> filteredByScheme = new LinkedHashMap<>();
        Map<String, Integer> codeTop = new LinkedHashMap<>();

        for (ImpIpgLoadMonfRow row : rows) {
            if (row.iilmrMergedInto() != null) {
                donors++;
            }
            String role = row.iilmrRole();
            if ("PENDING".equals(role)) {
                pending++;
                bumpScheme(pendingByScheme, row, shMap, names);
            } else if (MonfCostPartBinder.ROLE_COST_FILTERED.equals(role)) {
                filtered++;
                bumpScheme(filteredByScheme, row, shMap, names);
            } else if ("SKIP".equals(role)) {
                skip++;
            }
            if ("ROOT".equals(role)
                    && row.iilmrIpgPn() == null
                    && row.iilmrMergedInto() == null) {
                orphans++;
            }
        }
        for (MonfPassportBaskets.Basket4Row b4 : baskets.basket4()) {
            if (b4.code() != null && !b4.code().isBlank()) {
                codeTop.merge(b4.code().trim(), 1, Integer::sum);
            }
        }

        List<String> lines = new ArrayList<>();
        lines.add("корзина 4 · прочее / аудит ≈ " + baskets.basket4Count()
                + " (не очередь паспортов / не промахи D)");
        lines.add("PENDING (не распознано) ≈ " + pending
                + " · вне профиля stCost ≈ " + filtered
                + " · SKIP ≈ " + skip
                + " · доноры G′ ≈ " + donors);
        if (!pendingByScheme.isEmpty()) {
            lines.add("PENDING по схемам fSh: " + formatTopCounts(pendingByScheme, limit));
        }
        if (!filteredByScheme.isEmpty()) {
            lines.add("вне профиля по схемам fSh: " + formatTopCounts(filteredByScheme, limit));
        }
        if (!codeTop.isEmpty()) {
            lines.add("top коды корзины 4: " + formatTopCounts(codeTop, limit));
        }
        lines.add("сироты ROOT без ipgPn ≈ " + orphans
                + " (вид B очереди / не корзина 4)");

        return new Summary(
                baskets.basket4Count(),
                pending,
                filtered,
                donors,
                orphans,
                List.copyOf(lines));
    }

    /**
     * Closing span F.
     */
    public static String closing(Summary summary) {
        Objects.requireNonNull(summary, "summary");
        return "F корзина4=" + summary.basket4Count()
                + " · PENDING≈" + summary.pendingCount()
                + " · фильтр≈" + summary.filteredCount()
                + " · сироты≈" + summary.orphanRootCount();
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
