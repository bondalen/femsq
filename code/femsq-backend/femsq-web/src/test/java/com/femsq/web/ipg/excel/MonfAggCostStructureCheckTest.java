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
 * Unit §6.6.9.6 B1s структура AGG ↔ DAG + таксономия сетки.
 */
class MonfAggCostStructureCheckTest {

    private static final Map<Integer, Integer> PARENTS = Map.of(
            195, 212,
            172, 212,
            187, 212,
            100, 195,
            99, 100);

    @Test
    void tripletReportsMissingSiblingAsHoleAndSyntheticRow() {
        MonfAggCostStructureCheck.DagIndex dag = MonfAggCostStructureCheck.indexDag(PARENTS);
        MonfAggCostStructureCheck.Result result = MonfAggCostStructureCheck.check(
                List.of(ok(14, 172), ok(24, 187)),
                dag.parentByChild(),
                dag.childrenByParent(),
                MonfStcFilterProfile.triplet(),
                2,
                Map.of(195, "СМР"));

        assertFalse(result.compatible());
        assertTrue(result.holeKeys().contains(195));
        assertTrue(result.extraKeys().isEmpty());
        assertEquals(MonfAggCostStamp.GRID_MATCH, result.rows().get(0).gridStatus());
        assertTrue(result.rows().stream().anyMatch(r ->
                MonfAggCostStamp.GRID_HOLE.equals(r.gridStatus()) && Integer.valueOf(195).equals(r.stcKey())));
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
        assertEquals(MonfAggCostStamp.GRID_MATCH, result.rows().get(0).gridStatus());
        assertTrue(result.logLines().stream().anyMatch(l -> l.contains("структура совместима")));
        assertTrue(result.logLines().stream().noneMatch(l -> l.contains("B1s")));
    }

    @Test
    void childWithoutParentInScopeIsShallower() {
        MonfAggCostStructureCheck.DagIndex dag = MonfAggCostStructureCheck.indexDag(PARENTS);
        MonfAggCostStructureCheck.Result result = MonfAggCostStructureCheck.check(
                List.of(ok(11, 100)),
                dag.parentByChild(),
                dag.childrenByParent(),
                MonfStcFilterProfile.custom(Set.of(100, 195)));

        assertTrue(result.extraKeys().contains(100));
        assertEquals(MonfAggCostStamp.GRID_SHALLOWER, result.rows().get(0).gridStatus());
    }

    @Test
    void grandchildWithGrandparentOnlyIsDeeper() {
        MonfAggCostStructureCheck.DagIndex dag = MonfAggCostStructureCheck.indexDag(PARENTS);
        // 195 без родителя 212 → SHALLOWER; 99 при предке 195 → DEEPER
        MonfAggCostStructureCheck.Result result = MonfAggCostStructureCheck.check(
                List.of(ok(10, 195), ok(12, 99)),
                dag.parentByChild(),
                dag.childrenByParent(),
                MonfStcFilterProfile.all());

        assertEquals(MonfAggCostStamp.GRID_SHALLOWER, result.rows().get(0).gridStatus());
        assertEquals(MonfAggCostStamp.GRID_DEEPER, result.rows().get(1).gridStatus());
        assertFalse(result.compatible());
        assertTrue(result.extraKeys().contains(195));
        assertTrue(result.logLines().stream().anyMatch(l -> l.contains("лишнее")));
        assertTrue(result.logLines().stream().noneMatch(l -> l.contains("совместима")));
    }

    @Test
    void deeperWithoutHoleIsCompatibleSoftRemark() {
        MonfAggCostStructureCheck.DagIndex dag = MonfAggCostStructureCheck.indexDag(PARENTS);
        MonfAggCostStructureCheck.Result result = MonfAggCostStructureCheck.check(
                List.of(ok(10, 195), ok(12, 99)),
                dag.parentByChild(),
                dag.childrenByParent(),
                MonfStcFilterProfile.custom(Set.of(195, 99)));

        assertEquals(MonfAggCostStamp.GRID_MATCH, result.rows().get(0).gridStatus());
        assertEquals(MonfAggCostStamp.GRID_DEEPER, result.rows().get(1).gridStatus());
        assertTrue(result.compatible());
        assertTrue(result.extraKeys().isEmpty());
        assertTrue(result.logLines().stream().anyMatch(l -> l.contains("мягкие замечания")));
        assertTrue(result.logLines().stream().noneMatch(l -> l.contains("совместима") || l.contains("B1s")));
    }

    @Test
    void duplicateStcMarkedDupExceptFirst() {
        MonfAggCostStructureCheck.DagIndex dag = MonfAggCostStructureCheck.indexDag(PARENTS);
        MonfAggCostStructureCheck.Result result = MonfAggCostStructureCheck.check(
                List.of(ok(9, 172), ok(10, 172)),
                dag.parentByChild(),
                dag.childrenByParent(),
                MonfStcFilterProfile.all());

        assertEquals(MonfAggCostStamp.GRID_SHALLOWER, result.rows().get(0).gridStatus());
        assertEquals(MonfAggCostStamp.GRID_DUP, result.rows().get(1).gridStatus());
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

    @Test
    void domainPathAndDepth() {
        MonfAggCostStructureCheck.DagIndex dag = MonfAggCostStructureCheck.indexDag(PARENTS);
        String path = MonfAggCostStructureCheck.domainPath(
                100, dag.parentByChild(), Map.of(212, "Итого", 195, "СМР", 100, "Подряд"));
        assertEquals("Итого › СМР › Подряд", path);
        assertEquals(2, MonfAggCostStructureCheck.domainDepth(100, dag.parentByChild()));
    }

    private static ImpIpgLoadMonfAggRowInsert ok(int excelRow, int stc) {
        return ImpIpgLoadMonfAggRowInsert.auto(
                1, 2, excelRow, "n" + stc, null, BigDecimal.ONE, stc,
                MonfAggCostStamp.NAME_OK, MonfAggCostStamp.GRID_MATCH);
    }
}
