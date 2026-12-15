package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Unit: demote cost-named ROOT + COST_FILTERED вне whitelist.
 */
class MonfCostNamedRoleFixTest {

    @Test
    void demotesCostNamedRootAndClearsIpg() {
        ImpIpgLoadMonfRow rootCost = row(1, 10, "ПИР", "ROOT", null, 55);
        ImpIpgLoadMonfRow rootSite = row(2, 11, "Стройка А", "ROOT", null, 56);

        MonfCostNamedRoleFix.Result result = MonfCostNamedRoleFix.demoteCostNamedRoots(
                List.of(rootCost, rootSite),
                Set.of(MonfCostNamedRoleFix.normalizeName("ПИР")));

        assertEquals(1, result.demotedRoots());
        assertEquals("PENDING", result.rows().get(0).iilmrRole());
        assertNull(result.rows().get(0).iilmrIpgPn());
        assertEquals("ROOT", result.rows().get(1).iilmrRole());
        assertEquals(56, result.rows().get(1).iilmrIpgPn());
    }

    @Test
    void marksPoolOutsideWhitelistAsCostFiltered() {
        ImpIpgLoadMonfRow pending = row(1, 20, "Услуги Заказчика", "PENDING", null, null);
        ImpIpgLoadMonfRow alreadyCost = row(2, 21, "СМР", "COST", 195, null);

        MonfCostNamedRoleFix.Result result = MonfCostNamedRoleFix.markFilteredOutsideWhitelist(
                List.of(pending, alreadyCost),
                Map.of(
                        MonfCostNamedRoleFix.normalizeName("Услуги Заказчика"), 999,
                        MonfCostNamedRoleFix.normalizeName("СМР"), 195),
                Set.of(172, 187, 195),
                Set.of());

        assertEquals(1, result.markedFiltered());
        assertEquals(MonfCostPartBinder.ROLE_COST_FILTERED, result.rows().get(0).iilmrRole());
        assertEquals(999, result.rows().get(0).iilmrStcKey());
        assertEquals(MonfAggCostStamp.ROLE_COST, result.rows().get(1).iilmrRole());
    }

    @Test
    void marksAmbiguousPoolNameAsCostFilteredWithoutStc() {
        ImpIpgLoadMonfRow pending = row(1, 30, "Оборудование поставки Подрядчика", "PENDING", null, null);

        MonfCostNamedRoleFix.Result result = MonfCostNamedRoleFix.markFilteredOutsideWhitelist(
                List.of(pending),
                Map.of(),
                Set.of(172, 187, 195),
                Set.of(MonfCostNamedRoleFix.normalizeName("Оборудование поставки Подрядчика")));

        assertEquals(1, result.markedFiltered());
        assertEquals(MonfCostPartBinder.ROLE_COST_FILTERED, result.rows().get(0).iilmrRole());
        assertNull(result.rows().get(0).iilmrStcKey());
    }

    @Test
    void caseInsensitiveNormalize() {
        assertEquals(
                MonfCostNamedRoleFix.normalizeName("ПИР"),
                MonfCostNamedRoleFix.normalizeName(" пир "));
    }

    private static ImpIpgLoadMonfRow row(
            int key, int excelRow, String name, String role, Integer stc, Integer ipg) {
        return new ImpIpgLoadMonfRow(
                key, 1, 1, excelRow, "C-1", name, BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                1, stc, ipg, null, role, null, false, null, null, null, null);
    }
}
