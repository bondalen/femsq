package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.9.1.2 block bounds.
 */
class MonfBlockBoundsAssignerTest {

    @Test
    void assignsIntervalsBetweenRoots() {
        ImpIpgLoadMonfRow r1 = root(1, 10, 100);
        ImpIpgLoadMonfRow c1 = cost(2, 12);
        ImpIpgLoadMonfRow r2 = root(3, 40, 200);
        ImpIpgLoadMonfRow c2 = cost(4, 45);

        MonfBlockBoundsAssigner.Result result =
                MonfBlockBoundsAssigner.assign(List.of(r1, c1, r2, c2));

        assertEquals(2, result.rootCount());
        ImpIpgLoadMonfRow b1 = result.rows().get(0);
        ImpIpgLoadMonfRow b2 = result.rows().get(2);
        assertEquals(10, b1.iilmrBlockStart());
        assertEquals(39, b1.iilmrBlockEnd());
        assertEquals(40, b2.iilmrBlockStart());
        assertEquals(45, b2.iilmrBlockEnd());
    }

    private static ImpIpgLoadMonfRow root(int key, int excelRow, int ipgPn) {
        return row(key, excelRow, "ROOT", null, ipgPn);
    }

    private static ImpIpgLoadMonfRow cost(int key, int excelRow) {
        return row(key, excelRow, "COST", 195, null);
    }

    private static ImpIpgLoadMonfRow row(
            int key, int excelRow, String role, Integer stc, Integer ipg) {
        return new ImpIpgLoadMonfRow(
                key, 1, 1, excelRow, "014-1", "n", BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                1, stc, ipg, null, role, null, false, null, null, null, null);
    }
}
