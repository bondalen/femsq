package com.femsq.web.api.dto;

import java.util.List;

/**
 * Узел loadable stCost для UI-фильтра Monf и модалки выбора домена (§6.9.1.3 · §6.6.9.7).
 */
public record MonfLoadableStcNodeDto(
        int stcKey,
        Integer parentKey,
        String name,
        Integer level,
        boolean triplet,
        /** Все имена узла ({@code stCostNm}), включая основное. */
        List<String> names) {
}
