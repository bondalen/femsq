package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.6.9.6 B1s структура AGG ↔ DAG.
 */
class MonfAggCostStructureCheckTest {

    private static final Map<Integer, Integer> PARENTS = Map.of(
            195, 212,
            172, 212,
            187, 212,
            100, 195);

    @Test
    void tripletReportsMissingSiblingAsHole() {
        MonfAggCostStructureCheck.DagIndex dag = MonfAggCostStructureCheck.indexDag(PARENTS);
        MonfAggCostStructureCheck.Result result = MonfAggCostStructureCheck.check(
                List.of(ok(14, 172), ok(24, 187)),
                dag.parentByChild(),
                dag.childrenByParent(),
                MonfStcFilterProfile.triplet());

        assertFalse(result.compatible());
        assertTrue(result.holeKeys().contains(195));
        assertTrue(result.extraKeys().isEmpty());
        assertEquals(MonfAggCostStamp.GRID_OK, result.rows().get(0).gridStatus());
    }

    @Test
    void tripletCompatibleWhenAllThreePresent() {
        MonfAggCostStructureCheck.DagIndex dag = MonfAggCostStructureCheck.indexDag(PARENTS);
        MonfAggCostStructureCheck.Result result = MonfAggCostStructureCheck.check(
                List.of(ok(10, 195), ok(14, 172), ok(24, 187)),
                dag.parentByChild(),
                dag.childrenByParent(),
                MonfStcFilterProfile.triplet());

        assertTrue(result.compatible());
        assertTrue(result.holeKeys().isEmpty());
    }

    @Test
    void childWithoutParentInScopeIsExtra() {
        MonfAggCostStructureCheck.DagIndex dag = MonfAggCostStructureCheck.indexDag(PARENTS);
        MonfAggCostStructureCheck.Result result = MonfAggCostStructureCheck.check(
                List.of(ok(11, 100)),
                dag.parentByChild(),
                dag.childrenByParent(),
                MonfStcFilterProfile.custom(Set.of(100, 195)));

        assertTrue(result.extraKeys().contains(100));
        assertEquals(MonfAggCostStamp.GRID_PENDING, result.rows().get(0).gridStatus());
    }

    @Test
    void indexDagAllowsNullRootParents() {
        Map<Integer, Integer> withRoot = new HashMap<>();
        withRoot.put(212, null);
        withRoot.put(195, 212);
        withRoot.put(172, 212);
        MonfAggCostStructureCheck.DagIndex dag = MonfAggCostStructureCheck.indexDag(withRoot);
        assertEquals(null, dag.parentByChild().get(212));
        assertEquals(Set.of(195, 172), Set.copyOf(dag.childrenByParent().get(212)));
    }

    private static ImpIpgLoadMonfAggRowInsert ok(int excelRow, int stc) {
        return new ImpIpgLoadMonfAggRowInsert(
                1, 2, excelRow, "n" + stc, null, BigDecimal.ONE, stc,
                MonfAggCostStamp.NAME_OK, MonfAggCostStamp.GRID_OK);
    }
}
