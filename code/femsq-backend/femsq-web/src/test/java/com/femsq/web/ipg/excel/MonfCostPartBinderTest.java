package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.9.1.5 / §6.6.9.13.0.2 COST→ROOT + filter (ipgPn опционален).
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

    @Test
    void filterMarkWithoutRootIpgPn() {
        ImpIpgLoadMonfRow root = new ImpIpgLoadMonfRow(
                1, 1, 1, 10, "014-1", "st", BigDecimal.TEN,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                1, null, null, null, "ROOT", null, false, 10, 30, null, null);
        ImpIpgLoadMonfRow smr = cost(2, 12, 195);
        ImpIpgLoadMonfRow pod = cost(3, 15, 182);

        MonfCostPartBinder.Result result = MonfCostPartBinder.bind(
                List.of(root, smr, pod), MonfStcFilterProfile.triplet());

        assertEquals(1, result.boundCount());
        assertEquals(1, result.filteredCount());
        assertNull(result.rows().get(1).iilmrIpgPn());
        assertEquals(MonfCostPartBinder.ROLE_COST_FILTERED, result.rows().get(2).iilmrRole());
        assertNull(result.rows().get(2).iilmrIpgPn());
    }

    @Test
    void keepsAmbiguousCostFilteredWithoutStc() {
        ImpIpgLoadMonfRow root = new ImpIpgLoadMonfRow(
                1, 1, 1, 10, "014-1", "st", BigDecimal.TEN,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                1, null, 500, null, "ROOT", null, false, 10, 30, null, null);
        ImpIpgLoadMonfRow filteredNoStc = new ImpIpgLoadMonfRow(
                2, 1, 1, 12, null, "Оборудование поставки Подрядчика", BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, MonfCostPartBinder.ROLE_COST_FILTERED,
                null, false, null, null, null, null);

        MonfCostPartBinder.Result result = MonfCostPartBinder.bind(
                List.of(root, filteredNoStc), MonfStcFilterProfile.triplet());

        assertEquals(0, result.orphanCount());
        assertEquals(MonfCostPartBinder.ROLE_COST_FILTERED, result.rows().get(1).iilmrRole());
        assertNull(result.rows().get(1).iilmrStcKey());
    }

    @Test
    void propagateIpgFromRootsAfterD() {
        ImpIpgLoadMonfRow root = new ImpIpgLoadMonfRow(
                1, 1, 1, 10, "014-1", "st", BigDecimal.TEN,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                1, null, 500, null, "ROOT", null, false, 10, 30, null, null);
        ImpIpgLoadMonfRow costRow = new ImpIpgLoadMonfRow(
                2, 1, 1, 12, null, "c", BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, 195, null, null, "COST", null, false, null, null, null, null);

        MonfCostPartBinder.Result result =
                MonfCostPartBinder.propagateIpgFromRoots(List.of(root, costRow));
        assertEquals(1, result.boundCount());
        assertEquals(500, result.rows().get(1).iilmrIpgPn());
        assertEquals("COST", result.rows().get(1).iilmrRole());
    }

    private static ImpIpgLoadMonfRow cost(int key, int excelRow, int stc) {
        return new ImpIpgLoadMonfRow(
                key, 1, 1, excelRow, null, "c", BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, stc, null, null, "COST", null, false, null, null, null, null);
    }
}
