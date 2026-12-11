package com.femsq.web.api.dto;

/**
 * GraphQL DTO итога accept lim (§6.6.9.13.3).
 */
public record ImpIpgMonfPassportAcceptLimResultDto(
        int monfKey,
        int ipgpKey,
        int stagingRowKey,
        Double limBefore,
        Double limAfter,
        Double deltaApplied,
        Integer seMonthIndex,
        String seKind,
        int partBound,
        boolean blocked,
        String message,
        ImpIpgMonfPassportBasketsDto baskets) {
}
