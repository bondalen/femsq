package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.6.9.5e B1 stamp AggRow ∈ filter.
 */
class MonfAggCostStampTest {

    private static final Map<String, Integer> POOL = Map.of(
            "СМР", 195,
            "Оборудование", 172,
            "Прочие", 187,
            "ПИР", 100);

    @Test
    void stampsMatchedNames() {
        MonfAggCostStamp.AggResult result = MonfAggCostStamp.stampAggRows(
                List.of(draft(12, "СМР"), draft(13, "неизвестно")),
                POOL,
                Set.of(),
                MonfStcFilterProfile.all());

        assertEquals(1, result.stampedCount());
        assertEquals(195, result.rows().get(0).stcKey());
        assertEquals(MonfAggCostStamp.NAME_OK, result.rows().get(0).nameStatus());
        assertNull(result.rows().get(1).stcKey());
        assertEquals(MonfAggCostStamp.NAME_NONE, result.rows().get(1).nameStatus());
    }

    @Test
    void tripletSkipsNonWhitelistAndWarnsMissing() {
        MonfAggCostStamp.AggResult result = MonfAggCostStamp.stampAggRows(
                List.of(draft(12, "СМР"), draft(13, "ПИР")),
                POOL,
                Set.of(),
                MonfStcFilterProfile.triplet());

        assertEquals(1, result.stampedCount());
        assertEquals(1, result.skippedFilter());
        assertEquals(195, result.rows().get(0).stcKey());
        assertEquals(MonfAggCostStamp.NAME_FILTERED, result.rows().get(1).nameStatus());
        assertEquals(2, result.warnLines().size());
        assertTrue(result.warnLines().stream().anyMatch(w -> w.contains("stcKey=172")));
        assertTrue(result.warnLines().stream().anyMatch(w -> w.contains("stcKey=187")));
    }

    @Test
    void allModeNoFilterWarn() {
        MonfAggCostStamp.AggResult result = MonfAggCostStamp.stampAggRows(
                List.of(draft(12, "СМР"), draft(13, "ПИР")),
                POOL,
                Set.of(),
                MonfStcFilterProfile.all());

        assertEquals(2, result.stampedCount());
        assertEquals(0, result.skippedFilter());
        assertTrue(result.warnLines().isEmpty());
    }

    @Test
    void agentTotalIsNotStampedAsCost() {
        MonfAggCostStamp.AggResult result = MonfAggCostStamp.stampAggRows(
                List.of(new MonfAggCostStamp.AggDraft(
                        1, 2, 8, "ВСЕГО по ООО\"Газпром инвест\"", null, BigDecimal.TEN,
                        List.of(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE,
                                BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE,
                                BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO),
                        ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL)),
                POOL,
                Set.of(),
                MonfStcFilterProfile.all());

        ImpIpgLoadMonfAggRowInsert row = result.rows().get(0);
        assertEquals(0, result.stampedCount());
        assertEquals(ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL, row.role());
        assertNull(row.stcKey());
        assertEquals(MonfAggCostStamp.NAME_OK, row.nameStatus());
        assertEquals(MonfAggCostStamp.GRID_MATCH, row.gridStatus());
        assertEquals(0, row.months().get(0).compareTo(BigDecimal.ONE));
    }

    @Test
    void ambiguousNameIsProblemNotStamp() {
        MonfAggCostStamp.AggResult result = MonfAggCostStamp.stampAggRows(
                List.of(draft(12, "СМР")),
                POOL,
                Set.of("СМР"),
                MonfStcFilterProfile.triplet());

        assertEquals(0, result.stampedCount());
        assertEquals(1, result.ambiguousCount());
        assertEquals(1, result.problemLines().size());
        ImpIpgLoadMonfAggRowInsert row = result.rows().get(0);
        assertNull(row.stcKey());
        assertEquals(MonfAggCostStamp.NAME_AMBIGUOUS, row.nameStatus());
    }

    private static MonfAggCostStamp.AggDraft draft(int excelRow, String name) {
        return new MonfAggCostStamp.AggDraft(1, 2, excelRow, name, null, BigDecimal.ONE);
    }
}
