package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.9.1.5 COST→ROOT + filter.
 */
class MonfCostPartBinderTest {

    @Test
    void bindsAndFiltersTriplet() {
        ImpIpgLoadMonfRow root = new ImpIpgLoadMonfRow(
                1, 1, 1, 10, "014-1", "st", BigDecimal.TEN,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                1, null, 500, null, "ROOT", null, false, 10, 30, null, null);
        ImpIpgLoadMonfRow smr = cost(2, 12, 195);
        ImpIpgLoadMonfRow pod = cost(3, 15, 182);

        MonfCostPartBinder.Result result = MonfCostPartBinder.bind(
                List.of(root, smr, pod), MonfStcFilterProfile.triplet());

        assertEquals(1, result.boundCount());
        assertEquals(1, result.filteredCount());
        ImpIpgLoadMonfRow bound = result.rows().get(1);
        assertEquals("COST", bound.iilmrRole());
        assertEquals(500, bound.iilmrIpgPn());
        ImpIpgLoadMonfRow filtered = result.rows().get(2);
        assertEquals(MonfCostPartBinder.ROLE_COST_FILTERED, filtered.iilmrRole());
        assertEquals(500, filtered.iilmrIpgPn());
    }

    private static ImpIpgLoadMonfRow cost(int key, int excelRow, int stc) {
        return new ImpIpgLoadMonfRow(
                key, 1, 1, excelRow, null, "c", BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, stc, null, null, "COST", null, false, null, null, null, null);
    }
}
