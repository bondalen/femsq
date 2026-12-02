package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO итога ProgPrep A–H Monf (C2 §6.6.4–6.6.6).
 */
public record ImpIpgMonfProgPrepResultDto(
        int monfKey,
        int ipgKey,
        int shCount,
        int persistedCount,
        int rootCount,
        int costCount,
        int skipCount,
        int stcStamped,
        int cstStamped,
        int ipgStamped,
        int ogStamped,
        int ogUnresolved,
        int gGroupCount,
        int gMergedCount,
        int hProcessed,
        int hFixed,
        int hBlocked,
        int orphanCount,
        List<String> problems,
        String logHtml) {
}
