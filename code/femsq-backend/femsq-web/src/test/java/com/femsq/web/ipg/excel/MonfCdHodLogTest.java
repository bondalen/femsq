package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты сводок C/D для «Ход» (§6.6.9.12.2).
 */
class MonfCdHodLogTest {

    @Test
    void cSummaryIncludesMissingTopCodes() {
        Map<String, Integer> missing = new LinkedHashMap<>();
        missing.put("051-2", 3);
        missing.put("051-1", 1);

        List<String> lines = MonfCdHodLog.cSummaryLines(10, 8, 100, 4, missing, 5);
        assertTrue(lines.get(0).contains("кодов в staging = 10"));
        assertTrue(lines.get(0).contains("найдено в cstAgPn = 8"));
        assertTrue(lines.get(1).contains("без cstAgPn (ROOT/COST) ≈ 4"));
        assertTrue(lines.get(2).startsWith("не найдено (top):"));
        assertTrue(lines.get(2).contains("051-2×3"));
        assertEquals("C cstAgPn · штамп=100 · без кода≈4", MonfCdHodLog.cClosing(100, 4));
        assertTrue(MonfCdHodLog.cProblemLine(4).contains("нет cstAgPn"));
        assertNull(MonfCdHodLog.cProblemLine(0));
    }

    @Test
    void dMissSummaryGroupsByCode() {
        Map<String, Integer> miss = new LinkedHashMap<>();
        miss.put("051-9", 5);
        miss.put("051-3", 2);

        List<String> lines = MonfCdHodLog.dMissSummaryLines(miss, 5);
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).contains("промахи матча D ≈ 7"));
        assertTrue(lines.get(1).contains("051-9×5"));
        assertTrue(MonfCdHodLog.dClosing(3649, 32, 7).contains("промахи≈7"));
        assertTrue(MonfCdHodLog.dMissSummaryLines(Map.of(), 5).isEmpty());
    }
}
