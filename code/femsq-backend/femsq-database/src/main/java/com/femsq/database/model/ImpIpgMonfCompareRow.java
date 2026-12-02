package com.femsq.database.model;

import java.math.BigDecimal;

/**
 * Строка отчёта §6.7: UtPlP vs Sm / Σ LmMn / Excel staging.
 *
 * @param code       код САК
 * @param ipgpKey    пункт ИП
 * @param excelLim   limYear из staging (носитель), nullable
 * @param utPlLim    {@code iuplpLim}
 * @param sumLm212   Σ LmMn@212
 * @param smTtl      {@code ipgpSmTtl}
 * @param diffSm     Sm − UtPlLim (Access {@code ipgLdM_rslt})
 * @param axisTOk    |ΣM − UtPlLim| ≤ ε
 * @param excelOk    Excel≈UtPl (если excelLim есть)
 * @param gipOk      |ΣM − Sm| ≤ ε (диагностика; для частичного Excel часто false)
 */
public record ImpIpgMonfCompareRow(
        String code,
        int ipgpKey,
        BigDecimal excelLim,
        BigDecimal utPlLim,
        BigDecimal sumLm212,
        BigDecimal smTtl,
        BigDecimal diffSm,
        boolean axisTOk,
        boolean excelOk,
        boolean gipOk) {
}
