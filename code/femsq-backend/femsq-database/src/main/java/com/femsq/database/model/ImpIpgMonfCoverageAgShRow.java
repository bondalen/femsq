package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Сводка покрытия §6.11.6 (Access {@code ipgLdMnRsltGrAgSh}): агент × схема.
 *
 * @param agentName           {@code cstapOgName} / Access {@code ogaNm}
 * @param schemeKey           {@code ipgpSh}
 * @param schemeName          имя схемы
 * @param pointCount          пунктов ИП в группе
 * @param coveredCount        есть UtPlP
 * @param missingCount        нет UtPlP
 * @param sitePassCount       зачёт
 * @param sumSmTtl            Σ SmTtl
 * @param sumUtPlLim          Σ UtPlLim (null→0, как Access)
 * @param diffSm              ΣSm − ΣLim
 * @param stubScheme          {@code schemeKey == 4} («Не определена»)
 * @param stubAfterPlan       stub и есть хотя бы один UtPlP — контроль после LdM
 */
public record ImpIpgMonfCoverageAgShRow(
        String agentName,
        int schemeKey,
        String schemeName,
        int pointCount,
        int coveredCount,
        int missingCount,
        int sitePassCount,
        BigDecimal sumSmTtl,
        BigDecimal sumUtPlLim,
        BigDecimal diffSm,
        boolean stubScheme,
        boolean stubAfterPlan) {
}
