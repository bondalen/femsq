package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Читаемость L2 «Филиалы → организации» (§6.10.6.9 E1).
 */
class MonfEHodLogTest {

    @Test
    void summaryUsesRussianWithoutOgJargon() {
        List<String> lines = MonfEHodLog.summaryLines(10, 4590, 4590, 0, 1);
        assertTrue(lines.get(0).contains("Зона агента: #1"));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Алиасов в зоне агента: 10")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Проставлено организаций: 4590")));
        String joined = String.join("\n", lines);
        assertFalse(joined.contains("ogKey"));
        assertFalse(joined.contains("pool="));
        assertEquals("Готово · организаций 4590 · без алиаса 0", MonfEHodLog.closing(4590, 0));
    }
}
