package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты сводок привязки кодов / D для «Ход» (§6.6.9.12.2 / §6.10.6.8).
 */
class MonfCdHodLogTest {

    @Test
    void cSummaryUsesRussianLabels() {
        Map<String, Integer> missing = new LinkedHashMap<>();
        missing.put("051-2", 3);
        missing.put("051-1", 1);

        List<String> lines = MonfCdHodLog.cSummaryLines(10, 8, 100, 4, missing, 5);
        assertEquals("Уникальных кодов в таблице: 10", lines.get(0));
        assertEquals("Найдено в справочнике строек: 8", lines.get(1));
        assertEquals("Строк с проставленным кодом: 100", lines.get(2));
        assertTrue(lines.get(3).contains("Без кода среди строек/статей: 4"));
        assertTrue(lines.get(4).startsWith("Не найдено в справочнике (top):"));
        assertTrue(lines.get(4).contains("051-2×3"));
        assertEquals(
                "Готово · кодов 8/10 · строк 100 · без кода 4",
                MonfCdHodLog.cClosing(10, 8, 100, 4));
        assertTrue(MonfCdHodLog.cProblemLine(4).contains("нет в справочнике строек"));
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
