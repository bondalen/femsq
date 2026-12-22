package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.6.9.13.0.2 classify / рёбра filter.
 */
class MonfBlockClassifyTest {

    @Test
    void blockRootIgnoresIpgAndDonors() {
        ImpIpgLoadMonfRow root = row(1, "ROOT", null, null);
        ImpIpgLoadMonfRow pending = row(4, "PENDING", null, null);
        ImpIpgLoadMonfRow donor = row(2, "ROOT", null, 1);
        ImpIpgLoadMonfRow cost = row(3, "COST", 195, null);
        ImpIpgLoadMonfRow skip = row(5, "SKIP", null, null);
        assertTrue(MonfBlockClassify.isBlockRoot(root));
        assertTrue(MonfBlockClassify.isBlockRoot(pending), "до D стройка ещё PENDING");
        assertFalse(MonfBlockClassify.isBlockRoot(donor));
        assertFalse(MonfBlockClassify.isBlockRoot(cost));
        assertFalse(MonfBlockClassify.isBlockRoot(skip));
        assertTrue(MonfBlockClassify.isPartCandidate(cost));
    }

    @Test
    void edgeClosedFilterCheckableNakedAllSkip() {
        assertEquals(
                MonfBlockAggEdge.SKIP_FILTER,
                MonfBlockClassify.classifyEdge(
                        MonfStcFilterProfile.all(), null, List.of(195, 172)));
        assertEquals(
                MonfBlockAggEdge.CHECKABLE,
                MonfBlockClassify.classifyEdge(
                        MonfStcFilterProfile.triplet(), null, List.of(195)));
    }

    private static ImpIpgLoadMonfRow row(
            int key, String role, Integer stc, Integer mergedInto) {
        return new ImpIpgLoadMonfRow(
                key, 1, 1, key * 10, "014-1", "n", BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                1, stc, null, null, role, mergedInto, false, null, null, null, null);
    }
}
