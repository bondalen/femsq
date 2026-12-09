package com.femsq.database.model;

/**
 * Строка обзора распознавания cost ∈ AGG (C2 §6.6.9 UX C).
 *
 * @param excelRow    номер строки Excel ({@code null} — синтетика WARN filter∖AGG)
 * @param name        имя из staging / подпись ключа
 * @param stcKey      опознанный ключ или ключ WARN
 * @param role        роль staging после B1
 * @param nameStatus  {@code OK|NONE|AMBIGUOUS|FILTERED|WARN_FILTER}
 * @param gridStatus  {@code OK|PENDING|MISSING} (структура B1s — позже; OK≈имя OK)
 * @param aggNum      № AGG-окна (если применимо)
 * @param schemeKey   схема окна или {@code null}
 */
public record ImpIpgMonfAggCostReviewRow(
        Integer excelRow,
        String name,
        Integer stcKey,
        String role,
        String nameStatus,
        String gridStatus,
        Integer aggNum,
        Integer schemeKey
) {
}
