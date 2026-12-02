package com.femsq.database.model;

import java.util.List;

/**
 * Итог ProgPrep A–H Monf (C2 §6.6.4–6.6.6): persist + stamps + двоящуры + копейки/ось T.
 */
public record ImpIpgMonfProgPrepResult(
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
