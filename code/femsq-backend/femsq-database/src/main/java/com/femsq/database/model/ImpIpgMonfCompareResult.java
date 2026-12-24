package com.femsq.database.model;

import java.util.List;

/**
 * Итог Sum compare / G-ip / PART Monf (C2 §6.7 · §6.9.1.8). Диагностика без silent fix.
 *
 * @param monfKey       ключ Monf
 * @param utPlKey       план агента
 * @param ipgKey        ИП
 * @param rowCount      строк UtPlP
 * @param axisTOkCount  Σ LmMn@212 ≈ UtPlLim
 * @param excelOkCount  staging lim ≈ UtPlLim
 * @param gipOkCount    Σ LmMn ≈ Sm (часто &lt; rowCount на частичном Excel)
 * @param partCount     PART writers из staging (после фильтра)
 * @param partOkCount   excel lim ≈ Σ LmMn@stc
 * @param axisCOkCount  212 ≟ 195+172+187 где есть части (иначе не считается)
 * @param axisCChecked  сколько UtPlP имели хотя бы одну часть тройки
 * @param monthAxisOkCount  UtPlP, где ∀m ΣPART(m)==@212(m) (§6.7.x)
 * @param monthAxisChecked  UtPlP с ненулевым 212 или PART хотя бы в одном месяце
 * @param rows          детализация ROOT
 * @param logHtml       HTML-отчёт
 * @param agentTotals   §6.11.9.4 Σ UtPl vs итоги агента; {@code null} только в старых вызовах
 */
public record ImpIpgMonfCompareResult(
        int monfKey,
        int utPlKey,
        int ipgKey,
        int rowCount,
        int axisTOkCount,
        int excelOkCount,
        int gipOkCount,
        int partCount,
        int partOkCount,
        int axisCOkCount,
        int axisCChecked,
        int monthAxisOkCount,
        int monthAxisChecked,
        List<ImpIpgMonfCompareRow> rows,
        String logHtml,
        ImpIpgMonfCoverageAgentTotals agentTotals) {
}
