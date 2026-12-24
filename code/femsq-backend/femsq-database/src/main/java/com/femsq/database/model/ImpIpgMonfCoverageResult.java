package com.femsq.database.model;

import java.util.List;

/**
 * Итог покрытия LdM Rslt (§6.11 вариант A / §6.11.5–.6): зерно + сводка агент×схема.
 *
 * @param monfKey                 ключ Monf
 * @param utPlKey                 план агента
 * @param ipgKey                  ИП
 * @param rowCount                строк зерна (= пунктов ИП) — N_A
 * @param coveredCount            есть UtPlP (main, subAg IS NULL)
 * @param missingCount            нет UtPlP
 * @param okCount                 Sm == UtPlLim (после roundMln / ε_q)
 * @param deltaCount              есть UtPlP и Sm ≠ lim
 * @param sitePassCount           {@code sitePass=true} на N_A
 * @param stubSchemePointCount    пунктов с {@code ipgpSh=4}
 * @param stubAfterPlanCount      пунктов stub с UtPlP (нарушение контроля после LdM)
 * @param excelRowCount           строк с {@code inExcel} — N_excel
 * @param excelSitePassCount      {@code sitePass ∧ inExcel}
 * @param excelPassportCount      {@code failClass=PASSPORT ∧ inExcel} (Sm null, очередь паспортов)
 * @param rows                    полное зерно (фильтр — на клиенте)
 * @param agShRows                сводка агент×схема (Access GrAgSh)
 * @param agentTotals             блок итогов агента (§6.11.9.3)
 */
public record ImpIpgMonfCoverageResult(
        int monfKey,
        int utPlKey,
        int ipgKey,
        int rowCount,
        int coveredCount,
        int missingCount,
        int okCount,
        int deltaCount,
        int sitePassCount,
        int stubSchemePointCount,
        int stubAfterPlanCount,
        int excelRowCount,
        int excelSitePassCount,
        int excelPassportCount,
        List<ImpIpgMonfCoverageRow> rows,
        List<ImpIpgMonfCoverageAgShRow> agShRows,
        ImpIpgMonfCoverageAgentTotals agentTotals) {
}
