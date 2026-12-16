package com.femsq.web.api.dto;

import java.math.BigDecimal;

/**
 * DTO зерна покрытия §6.11 / §6.11.5 (+ taxonomy / N_excel).
 */
public record ImpIpgMonfCoverageRowDto(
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
}
