package com.femsq.database.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Строка-ревизия staging Monf ({@code ags.impIpgLoadMonfRowRev}): строка Excel, не попавшая в Row, с причиной.
 *
 * <p>Суммы — млн ₽ scale 8; {@code iilmrrReason} обязателен (nvarchar(32)).
 */
public record ImpIpgLoadMonfRowRev(
        int iilmrrKey,
        int iilmrrMonf,
        int iilmrrSh,
        int iilmrrExcelRow,
        String iilmrrCode,
        String iilmrrName,
        BigDecimal iilmrrLimYear,
        BigDecimal iilmrrQ1,
        BigDecimal iilmrrQ2,
        BigDecimal iilmrrQ3,
        BigDecimal iilmrrQ4,
        BigDecimal iilmrrM01,
        BigDecimal iilmrrM02,
        BigDecimal iilmrrM03,
        BigDecimal iilmrrM04,
        BigDecimal iilmrrM05,
        BigDecimal iilmrrM06,
        BigDecimal iilmrrM07,
        BigDecimal iilmrrM08,
        BigDecimal iilmrrM09,
        BigDecimal iilmrrM10,
        BigDecimal iilmrrM11,
        BigDecimal iilmrrM12,
        String iilmrrReason,
        String iilmrrNote,
        LocalDateTime iilmrrCreated
) {
}
