package com.femsq.web.ipg.excel;

/**
 * Статус ребра агрегации stCost→родитель внутри блока (C2 §6.6.9.13.0.2 / I-block).
 *
 * <p>Имя Excel не ключ. Полная проверка оси C — в {@code 6.6.9.13.0.3}; здесь — контракт
 * checkable / N/A / inclusive для filter и «в том числе».
 *
 */
public enum MonfBlockAggEdge {

    /**
     * В filter|ALL ∩ блок есть полный комплект детей-разбиения — parent ≟ Σ обязателен.
     */
    CHECKABLE,

    /**
     * Фильтр не закрывает разбиение — не ошибка I-block (skip-filter).
     */
    SKIP_FILTER,

    /**
     * Узел «в том числе» / non-partition — не требовать parent = Σ(видимых).
     */
    INCLUSIVE
}
