package com.femsq.web.api.dto;

/**
 * DTO строки {@code ags.impIpgLoadMonf} (C2 §6 · §6.9.1 · §6.9.3).
 */
public record ImpIpgLoadMonfDto(
        int id,
        int loadKey,
        Integer utPlKey,
        String name,
        String filePath,
        String sheet,
        String limColumn,
        boolean quarter,
        Integer sumFirst,
        String note,
        /** ISO-8601 local datetime или null. */
        String created,
        /** HTML-лог разбора/применения. */
        String logHtml,
        /** Профиль PART: ALL|TRIPLET|CUSTOM:… (null=ALL). */
        String stcFilter,
        /** Якорь колонки филиала; null/blank = не читать (§6.9.3). */
        String branchColumn,
        /** Колонка кода стройки (§6.6.9.9); null = автопоиск. */
        String codeColumn,
        /** Колонка имени/stCost (§6.6.9.9); null = code+1. */
        String nameColumn) {
}
