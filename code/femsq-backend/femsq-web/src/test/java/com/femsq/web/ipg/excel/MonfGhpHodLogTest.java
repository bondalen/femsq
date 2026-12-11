package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты сводок G/H/блоки/PART (§6.6.9.12.4).
 */
class MonfGhpHodLogTest {

    @Test
    void gSummaryExplainsZeroMulti() {
        List<String> lines = MonfGhpHodLog.gSummaryLines(0, 0, 0);
        assertTrue(lines.get(0).contains("группы multi"));
        assertTrue(lines.get(1).contains("multi не найдено"));
        assertEquals("G′ групп=0 · доноров=0", MonfGhpHodLog.gClosing(0, 0));
    }

    @Test
    void hSummaryAlwaysShowsDeltaClasses() {
        List<String> lines = MonfGhpHodLog.hSummaryLines(100, 0, 0, 0, 0, 100);
        assertTrue(lines.get(1).contains("Q(квант)=0"));
        assertTrue(lines.get(1).contains("A(исправлено)=0"));
        assertTrue(lines.get(1).contains("A-hard(блок)=0"));
        assertTrue(MonfGhpHodLog.hClosing(1, 2, 3).contains("блок=3"));
    }

    @Test
    void blocksAndPartRu() {
        assertTrue(MonfGhpHodLog.blocksSummaryLines(10, 0).get(1).contains("уже были"));
        List<String> part = MonfGhpHodLog.partSummaryLines("TRIPLET", 756, 0, 2);
        assertTrue(part.get(1).contains("COST в блоках ROOT (к записи) = 756"));
        assertTrue(part.get(2).contains("корзина 4"));
        assertTrue(MonfGhpHodLog.partOrphanProblemLine(2).contains("без блока"));
        assertNull(MonfGhpHodLog.partOrphanProblemLine(0));
    }

    @Test
    void takeDetailsCaps() {
        List<String> details = MonfGhpHodLog.takeDetails(List.of("a", "b", "c"), 2);
        assertEquals(3, details.size());
        assertTrue(details.get(2).contains("ещё 1"));
    }
}
