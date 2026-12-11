package com.femsq.web.ipg.excel;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * L1 G′ / H / блоки ROOT / PART для «Ход» (C2 §6.6.9.12.4 / inventory G8–G11).
 *
 * <p>RU-формулировки; для H — классы δ (Q / A / A-hard / struct), даже нулевые.
 */
public final class MonfGhpHodLog {

    /** Сколько детальных leaf оставлять под сводкой. */
    public static final int DEFAULT_DETAIL_TOP = 10;

    private MonfGhpHodLog() {
    }

    /**
     * Листья G′ (multi по коду до D).
     */
    public static List<String> gSummaryLines(int groups, int mergedRows, int persisted) {
        List<String> lines = new ArrayList<>(2);
        lines.add("группы multi (код+≥2 og) = " + groups
                + " · строк-доноров = " + mergedRows
                + " · записано = " + persisted);
        if (groups == 0) {
            lines.add("multi не найдено — нормально, если в файле нет ≥2 филиалов на один код");
        } else {
            lines.add("носитель = max lim (tie → меньший excelRow); доноры → merged_into");
        }
        return List.copyOf(lines);
    }

    /**
     * Closing G′.
     */
    public static String gClosing(int groups, int mergedRows) {
        return "G′ групп=" + groups + " · доноров=" + mergedRows;
    }

    /**
     * Листья H: ось T / классы δ (всегда, в т.ч. нули).
     *
     * @param processed  кандидаты write (ROOT с ipgPn)
     * @param quantum    Q (δ≤ε)
     * @param author     A (исправлено)
     * @param blocked    A-hard / BLOCK
     * @param struct     STRUCT
     * @param ok         без δ
     */
    public static List<String> hSummaryLines(
            int processed,
            int quantum,
            int author,
            int blocked,
            int struct,
            int ok) {
        List<String> lines = new ArrayList<>(3);
        lines.add("кандидатов ROOT@ipgPn = " + processed);
        lines.add("δ: Q(квант)=" + quantum
                + " · A(исправлено)=" + author
                + " · A-hard(блок)=" + blocked
                + " · struct=" + struct
                + " · ок=" + ok);
        lines.add("ось T: год ↔ Σ M01…M12 (ADR 012); PART C — отдельно");
        return List.copyOf(lines);
    }

    /**
     * Closing H.
     */
    public static String hClosing(int quantum, int author, int blocked) {
        return "H δ Q=" + quantum + " · A=" + author + " · блок=" + blocked;
    }

    /**
     * Листья «Блоки ROOT».
     *
     * @param rootsWithBounds ROOT с blockStart/End
     * @param rowsChanged     сколько строк реально обновлено
     */
    public static List<String> blocksSummaryLines(int rootsWithBounds, int rowsChanged) {
        List<String> lines = new ArrayList<>(2);
        lines.add("ROOT с границами блока = " + rootsWithBounds
                + " (excelRow start…end для PART)");
        lines.add("изменено строк = " + rowsChanged
                + (rowsChanged == 0
                ? " — границы уже были или совпали с расчётом"
                : " — записаны blockStart/blockEnd"));
        return List.copyOf(lines);
    }

    /**
     * Closing блоки.
     */
    public static String blocksClosing(int rootsWithBounds) {
        return "блоки ROOT=" + rootsWithBounds;
    }

    /**
     * Листья PART.
     *
     * @param filterLabel  сериализованный фильтр
     * @param bound        COST привязан к ROOT (∪∩filter)
     * @param filtered     COST_FILTERED вне профиля
     * @param orphan       COST без блока/stc
     */
    public static List<String> partSummaryLines(
            String filterLabel,
            int bound,
            int filtered,
            int orphan) {
        Objects.requireNonNull(filterLabel, "filterLabel");
        List<String> lines = new ArrayList<>(3);
        lines.add("фильтр stCost = " + filterLabel);
        lines.add("COST в блоках ROOT (к записи) = " + bound
                + " · вне профиля = " + filtered
                + " · без блока/stc ≈ " + orphan);
        lines.add("bound ≈ COST из ∪ на стройках после фильтра; filtered → корзина 4");
        return List.copyOf(lines);
    }

    /**
     * Closing PART.
     */
    public static String partClosing(int bound, int filtered) {
        return "PART к записи=" + bound + " · вне профиля=" + filtered;
    }

    /**
     * Агрегат orphan PART в «Проблемы».
     */
    public static String partOrphanProblemLine(int orphanCount) {
        if (orphanCount <= 0) {
            return null;
        }
        return "PART · COST без блока/stc ≈ " + orphanCount
                + " (детали — L1 PART)";
    }

    /**
     * Обрезает детальный список leaf до topN.
     */
    public static List<String> takeDetails(List<String> detailLines, int topN) {
        if (detailLines == null || detailLines.isEmpty()) {
            return List.of();
        }
        int limit = Math.max(0, topN);
        if (detailLines.size() <= limit) {
            return List.copyOf(detailLines);
        }
        List<String> out = new ArrayList<>(limit + 1);
        out.addAll(detailLines.subList(0, limit));
        out.add("… ещё " + (detailLines.size() - limit) + " строк");
        return List.copyOf(out);
    }
}
