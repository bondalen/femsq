package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Зерно покрытия LdM (§6.11 / §6.11.5): один {@code ipgPn} ИП vs UtPlP сессии Monf.
 *
 * @param ipgpKey     пункт ИП
 * @param code        код САК
 * @param name        наименование стройки
 * @param agentName   агент ({@code cstapOgName}; Access {@code ogaNm})
 * @param schemeKey   схема
 * @param schemeName  имя схемы
 * @param smTtl       SmTtl пункта (млн)
 * @param iuplpKey    заголовок UtPlP (null = нет покрытия)
 * @param utPlLim     iuplpLim (млн; null если нет строки)
 * @param diffSm      SmTtl − UtPlLim (Access {@code diff})
 * @param status      {@code MISSING} | {@code OK} | {@code DELTA} (Sm vs lim, после roundMln ==0)
 * @param sumLm212    Σ LmMn @212 (null если MISSING)
 * @param sumParts    Σ LmMn @195+172+187 (null если MISSING)
 * @param axisTOk     ΣM@212 == lim (null если MISSING)
 * @param axisCOk     212 == Σ PART при ненулевых частях; null если MISSING или частей нет
 * @param sitePass    зачёт стройки: есть UtPlP ∧ Sm==lim ∧ T ∧ (C или N/A)
 * @param failClass   класс taxonomy при {@code !sitePass}; null при зачёте
 * @param inExcel     пара (code, scheme) есть в ROOT staging Monf (контур N_excel)
 */
public record ImpIpgMonfCoverageRow(
        int ipgpKey,
        String code,
        String name,
        String agentName,
        int schemeKey,
        String schemeName,
        BigDecimal smTtl,
        Integer iuplpKey,
        BigDecimal utPlLim,
        BigDecimal diffSm,
        String status,
        BigDecimal sumLm212,
        BigDecimal sumParts,
        Boolean axisTOk,
        Boolean axisCOk,
        boolean sitePass,
        String failClass,
        boolean inExcel) {

    /**
     * Копия с метаданными fail / Excel.
     */
    public ImpIpgMonfCoverageRow withFailMeta(String failClass, boolean inExcel) {
        return new ImpIpgMonfCoverageRow(
                ipgpKey, code, name, agentName, schemeKey, schemeName,
                smTtl, iuplpKey, utPlLim, diffSm, status,
                sumLm212, sumParts, axisTOk, axisCOk, sitePass,
                failClass, inExcel);
    }
}
