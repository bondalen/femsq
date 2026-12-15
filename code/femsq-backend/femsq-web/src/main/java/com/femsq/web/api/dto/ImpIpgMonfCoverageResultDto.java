package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO итога покрытия §6.11 / §6.11.5.
 */
public record ImpIpgMonfCoverageResultDto(
        int monfKey,
        int utPlKey,
        int ipgKey,
        int rowCount,
        int coveredCount,
        int missingCount,
        int okCount,
        int deltaCount,
        int sitePassCount,
        List<ImpIpgMonfCoverageRowDto> rows) {
}
