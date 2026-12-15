package com.femsq.database.model;

import java.util.List;

/**
 * Итог покрытия LdM Rslt (§6.11 вариант A / §6.11.5): все {@code ipgPn} ИП vs UtPlP Monf.
 *
 * @param monfKey        ключ Monf
 * @param utPlKey        план агента
 * @param ipgKey         ИП
 * @param rowCount       строк зерна (= пунктов ИП)
 * @param coveredCount   есть UtPlP (main, subAg IS NULL)
 * @param missingCount   нет UtPlP
 * @param okCount        Sm == UtPlLim (после roundMln)
 * @param deltaCount     есть UtPlP и Sm ≠ lim
 * @param sitePassCount  {@code sitePass=true}
 * @param rows           полное зерно (фильтр — на клиенте)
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
        List<ImpIpgMonfCoverageRow> rows) {
}
