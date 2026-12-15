package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Зерно покрытия LdM (§6.11 / §6.11.5): один {@code ipgPn} ИП vs UtPlP сессии Monf.
 *
 * @param ipgpKey     пункт ИП
 * @param code        код САК
 * @param name        наименование стройки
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
 */
public record ImpIpgMonfCoverageRow(
        int ipgpKey,
        String code,
        String name,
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
        boolean sitePass) {
}
