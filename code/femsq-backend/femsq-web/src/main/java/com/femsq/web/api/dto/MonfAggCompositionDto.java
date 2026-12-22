package com.femsq.web.api.dto;

import java.util.List;

/**
 * Состав агрегации файла без фильтра: ключи после сопоставления имён (C2 §6.10.9.3.2.6).
 *
 * @param monfKey         сессия Monf
 * @param stcKeys         уникальные ключи каталога
 * @param unmatchedNames  имена окон без статьи
 * @param ambiguousNames  имена с несколькими ключами
 */
public record MonfAggCompositionDto(
        int monfKey,
        List<Integer> stcKeys,
        List<String> unmatchedNames,
        List<String> ambiguousNames) {
}
