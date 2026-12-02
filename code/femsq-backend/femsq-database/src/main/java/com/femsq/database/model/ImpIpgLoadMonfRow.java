package com.femsq.database.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Строка staging Monf ({@code ags.impIpgLoadMonfRow}), C2 §6.6.3.
 *
 * <p>Суммы — млн ₽ scale 8 (корень @212 MVP). Stamps ProgPrep без обязательных FK.
 */
public record ImpIpgLoadMonfRow(
        int iilmrKey,
        int iilmrMonf,
        int iilmrSh,
        int iilmrExcelRow,
        String iilmrCode,
        String iilmrName,
        BigDecimal iilmrLimYear,
        BigDecimal iilmrQ1,
        BigDecimal iilmrQ2,
        BigDecimal iilmrQ3,
        BigDecimal iilmrQ4,
        BigDecimal iilmrM01,
        BigDecimal iilmrM02,
        BigDecimal iilmrM03,
        BigDecimal iilmrM04,
        BigDecimal iilmrM05,
        BigDecimal iilmrM06,
        BigDecimal iilmrM07,
        BigDecimal iilmrM08,
        BigDecimal iilmrM09,
        BigDecimal iilmrM10,
        BigDecimal iilmrM11,
        BigDecimal iilmrM12,
        Integer iilmrCstAgPn,
        Integer iilmrStcKey,
        Integer iilmrIpgPn,
        Integer iilmrOgKey,
        String iilmrRole,
        Integer iilmrMergedInto,
        boolean iilmrBlockHard,
        Integer iilmrBlockStart,
        Integer iilmrBlockEnd,
        String iilmrNote,
        LocalDateTime iilmrCreated
) {
}
