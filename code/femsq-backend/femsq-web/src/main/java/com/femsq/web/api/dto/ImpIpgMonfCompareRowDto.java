package com.femsq.web.api.dto;

import java.math.BigDecimal;

/**
 * DTO строки §6.7 compare.
 */
public record ImpIpgMonfCompareRowDto(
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
