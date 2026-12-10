package com.femsq.database.model;

import java.util.List;

/**
 * Итог «Распознать cost» (B0+B1, без C…H), C2 §6.6.9 UX C / .10 лог.
 *
 * @param monfKey          сессия Monf
 * @param filter           сериализованный {@code iilmStcFilter}
 * @param aggWindowCount   число AGG-окон
 * @param inAggCount       строк staging ∈ union(AGG)
 * @param stampedCount     штампов stcKey
 * @param skippedFilter    опознаны в пуле, но ∉ filter
 * @param ambiguousCount   неоднозначные имена
 * @param problems         WARN/проблемы
 * @param rows             обзор для UI (дерево/таблица)
 * @param logHtml          краткий L0=2 в {@code iilmResults} («Ход»)
 */
public record ImpIpgMonfAggCostRecognizeResult(
        int monfKey,
        String filter,
        int aggWindowCount,
        int inAggCount,
        int stampedCount,
        int skippedFilter,
        int ambiguousCount,
        List<String> problems,
        List<ImpIpgMonfAggCostReviewRow> rows,
        String logHtml
) {
}
