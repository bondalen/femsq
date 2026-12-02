package com.femsq.web.api.dto;

/**
 * Узел loadable stCost для UI-фильтра Monf (§6.9.1.3).
 */
public record MonfLoadableStcNodeDto(
        int stcKey,
        Integer parentKey,
        String name,
        Integer level,
        boolean triplet) {
}
