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
 * Unit §6.6.9.6 B2 whitelist → Row.
 */
class MonfAggCostWhitelistTransferTest {

    @Test
    void stampsOnlyWhitelistNamesAndSkipsRoot() {
        ImpIpgLoadMonfRow root = row(1, 40, "Стройка", "ROOT", null);
        ImpIpgLoadMonfRow cost = row(2, 41, "Оборудование", "PENDING", null);
        ImpIpgLoadMonfRow other = row(3, 42, "ПИР", "PENDING", null);

        Map<String, Integer> names = MonfAggCostWhitelistTransfer.buildNameMap(
                Map.of("Оборудование:", 172),
                Map.of("Оборудование", 172, "ПИР", 100),
                Set.of(172));

        MonfAggCostWhitelistTransfer.Result result = MonfAggCostWhitelistTransfer.transfer(
                List.of(root, cost, other),
                Set.of(172),
                names);

        assertEquals(1, result.stampedCount());
        assertNull(result.rows().get(0).iilmrStcKey());
        assertEquals(172, result.rows().get(1).iilmrStcKey());
        assertEquals(MonfAggCostStamp.ROLE_COST, result.rows().get(1).iilmrRole());
        assertNull(result.rows().get(2).iilmrStcKey());
    }

    private static ImpIpgLoadMonfRow row(int key, int excelRow, String name, String role, Integer stc) {
        return new ImpIpgLoadMonfRow(
                key, 1, 1, excelRow, null, name, BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, stc, null, null, role, null, false, null, null, null, null);
    }
}
