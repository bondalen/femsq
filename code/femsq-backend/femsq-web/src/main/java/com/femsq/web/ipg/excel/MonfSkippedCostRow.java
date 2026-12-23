package com.femsq.web.ipg.excel;

/**
 * Строка cost блока с пустым или нулевым годом: Parse её в staging не пишет
 * (C2 §6.10.9.3.2.8). Нужна карточке отказа I-block (строка Excel родителя).
 *
 * @param excelRow строка Excel
 * @param stcKey   статья справочника
 * @param name     имя в файле
 */
public record MonfSkippedCostRow(int excelRow, int stcKey, String name) {
}
