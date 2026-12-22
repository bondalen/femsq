package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.IpgLdMStcPartMember;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Схлопывание cost-net до фильтра: 051 и DAG 215.
 */
class MonfStcFilterCollapseTest {

    private static final MonfStcFilterCollapse.Grid GRID = MonfStcFilterCollapse.gridFromEdges(
            List.of(
                    new int[] {214, 212},
                    new int[] {212, 215},
                    new int[] {212, 195},
                    new int[] {212, 172},
                    new int[] {212, 187},
                    new int[] {215, 195},
                    new int[] {215, 201},
                    new int[] {195, 182},
                    new int[] {195, 169},
                    new int[] {182, 226},
                    new int[] {182, 244},
                    new int[] {172, 224},
                    new int[] {224, 233},
                    new int[] {224, 227},
                    new int[] {187, 201}),
            212);

    @Test
    void closed182CollapsesToRoot() {
        MonfStcFilterCollapse.Outcome out = MonfStcFilterCollapse.collapse(
                List.of(sum(182), sum(172), sum(187)), GRID);
        assertTrue(out.ok(), out.errors().toString());
        assertEquals(212, parentOf(out, 182));
        assertEquals(212, parentOf(out, 172));
        assertEquals(212, parentOf(out, 187));
    }

    @Test
    void equipmentGrandchildrenCollapseTo172() {
        MonfStcFilterCollapse.Outcome out = MonfStcFilterCollapse.collapse(
                List.of(sum(172), sum(233), sum(227), sum(182), sum(187)), GRID);
        assertTrue(out.ok(), out.errors().toString());
        assertEquals(172, parentOf(out, 233));
        assertEquals(172, parentOf(out, 227));
        assertEquals(212, parentOf(out, 172));
    }

    @Test
    void inclusive201Without215GoesTo187() {
        MonfStcFilterCollapse.Outcome out = MonfStcFilterCollapse.collapse(
                List.of(sum(187), inclusive(201), sum(182), sum(172)), GRID);
        assertTrue(out.ok(), out.errors().toString());
        assertEquals(187, parentOf(out, 201));
    }

    @Test
    void work195Without215CollapsesToRoot() {
        MonfStcFilterCollapse.Outcome out = MonfStcFilterCollapse.collapse(
                List.of(sum(195), sum(172), sum(187)), GRID);
        assertTrue(out.ok(), out.errors().toString());
        assertEquals(212, parentOf(out, 195));
    }

    @Test
    void twoAncestorsWhen215And187Present() {
        MonfStcFilterCollapse.Outcome out = MonfStcFilterCollapse.collapse(
                List.of(sum(187), load(215), inclusive(201)), GRID);
        assertFalse(out.ok());
        assertTrue(out.errors().stream().anyMatch(s -> s.contains("несколько предков")));
    }

    @Test
    void work195And182CollapseAsSummands() {
        MonfStcFilterCollapse.Outcome out = MonfStcFilterCollapse.collapse(
                List.of(sum(195), sum(182), sum(169), sum(172), sum(187)), GRID);
        assertTrue(out.ok(), out.errors().toString());
        assertEquals(212, parentOf(out, 195));
        assertEquals(195, parentOf(out, 182));
        assertEquals(195, parentOf(out, 169));
    }

    @Test
    void closed182CollapsesChildrenTo182() {
        MonfStcFilterCollapse.Outcome out = MonfStcFilterCollapse.collapse(
                List.of(sum(195), sum(182), sum(169), sum(226), sum(244), sum(172), sum(187)), GRID);
        assertTrue(out.ok(), out.errors().toString());
        assertEquals(182, parentOf(out, 226));
        assertEquals(182, parentOf(out, 244));
    }

    @Test
    void smrUzCannotSumIntoTotal() {
        MonfStcFilterCollapse.Outcome out = MonfStcFilterCollapse.collapse(
                List.of(sum(215), sum(172), sum(187)), GRID);
        assertFalse(out.ok());
        assertTrue(out.errors().stream().anyMatch(s -> s.contains("215")));
    }

    private static IpgLdMStcPartMember sum(int stc) {
        return new IpgLdMStcPartMember(stc, "SUM", null);
    }

    private static IpgLdMStcPartMember inclusive(int stc) {
        return new IpgLdMStcPartMember(stc, "INCLUSIVE", null);
    }

    private static IpgLdMStcPartMember load(int stc) {
        return new IpgLdMStcPartMember(stc, null, null);
    }

    private static int parentOf(MonfStcFilterCollapse.Outcome out, int stc) {
        return out.members().stream()
                .filter(m -> m.stcKey() == stc)
                .findFirst()
                .orElseThrow()
                .parentStc();
    }
}
