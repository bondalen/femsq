package com.femsq.web.api.dto;

/**
 * Боевая cost-net для экрана фильтра LdM (только чтение).
 *
 * @param stnKey  ключ {@code stNet}
 * @param stnName имя
 * @param stnRoot корень сети
 */
public record MonfCostNetDto(
        int stnKey,
        String stnName,
        int stnRoot) {
}
