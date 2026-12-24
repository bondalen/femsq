package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Строка подвкладки «Покрытие → Итоги агента» (C2 §6.11.9.3): файл · UtPl · ipgPn.
 *
 * @param role           {@code TOTAL|COST}
 * @param excelRow       строка Excel; {@code null} если статьи нет в окне
 * @param stcKey         ключ stCost; {@code null} у «Всего»
 * @param name           имя из AggRow / фильтра
 * @param inFilter       статья фильтра записи (или «Всего»)
 * @param fileYear       год файла после {@code roundMln}
 * @param fileMonthSum   сумма месяцев файла
 * @param utPlYear       год UtPl (для «Всего» — Σ lim пунктов; для статьи — Σ месяцев)
 * @param utPlMonthSum   сумма месяцев UtPl
 * @param ipgPnYear      год ipgPn контура N_excel; {@code null} если нет оси ИП
 * @param diffFileUtPl   файл год − UtPl год
 * @param diffFileIpgp   файл год − ipgPn год
 * @param yearMonthsDelta файл год − сумма месяцев файла
 * @param klass          худший класс оси строки и структуры фильтра: {@code OK|Q|A|S}
 */
public record ImpIpgMonfCoverageAgentTotalsRow(
        String role,
        Integer excelRow,
        Integer stcKey,
        String name,
        boolean inFilter,
        BigDecimal fileYear,
        BigDecimal fileMonthSum,
        BigDecimal utPlYear,
        BigDecimal utPlMonthSum,
        BigDecimal ipgPnYear,
        BigDecimal diffFileUtPl,
        BigDecimal diffFileIpgp,
        BigDecimal yearMonthsDelta,
        String klass) {
}
