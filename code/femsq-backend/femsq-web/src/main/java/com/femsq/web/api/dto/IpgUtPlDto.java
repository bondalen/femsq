package com.femsq.web.api.dto;

import java.time.LocalDate;

/**
 * DTO плана агента ({@code ipgUtPl}), enriched lookup (§6.13.1).
 */
public record IpgUtPlDto(
        Integer iuplKey,
        String iuplNm,
        LocalDate iuplDate,
        Integer iuplAg,
        Integer iuplIpg,
        String ogaCode,
        String agNm
) {
}
