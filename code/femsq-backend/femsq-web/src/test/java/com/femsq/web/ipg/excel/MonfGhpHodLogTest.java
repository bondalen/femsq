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
    void gSummaryExplainsZeroMerges() {
        List<String> lines = MonfGhpHodLog.gSummaryLines(0, 0, 0);
        assertTrue(lines.get(0).contains("Групп с ≥2 филиалами на один код: 0"));
        assertTrue(lines.get(1).contains("На текущем листе Excel таких сочетаний нет"));
        assertEquals("Готово · слияний 0 · слито строк 0", MonfGhpHodLog.gClosing(0, 0));
        assertEquals(MonfGhpHodLog.G_TITLE, "Слияние двоящур (код + несколько филиалов)");
    }

    @Test
    void gSummaryExplainsAlreadyMerged() {
        List<String> lines = MonfGhpHodLog.gSummaryLines(0, 0, 0, 81);
        assertTrue(lines.get(1).contains("Уже слито ранее"));
        assertTrue(lines.get(1).contains("81"));
        assertTrue(lines.get(2).contains("Разобрать"));
    }

    @Test
    void gSummaryWhenMergesFound() {
        List<String> lines = MonfGhpHodLog.gSummaryLines(3, 5, 8);
        assertTrue(lines.get(0).contains(": 3"));
        assertTrue(lines.stream().anyMatch(l -> l.contains("Слито excel-строк (не носитель)")));
        assertEquals("Готово · слияний 3 · слито строк 5", MonfGhpHodLog.gClosing(3, 5));
    }

    @Test
    void hSummaryAlwaysShowsDeltaClasses() {
        List<String> lines = MonfGhpHodLog.hSummaryLines(100, 0, 0, 0, 0, 100);
        assertTrue(lines.get(0).contains("Строек к записи"));
        assertTrue(lines.get(1).contains("Год совпал с суммой месяцев: 100"));
        assertTrue(lines.get(3).contains("сумма месяцев другая: 0"));
        assertEquals("Готово · согласовано 100 из 100", MonfGhpHodLog.hClosing(100, 100, 0, 0, 0, 0));
        assertTrue(MonfGhpHodLog.hClosing(10, 7, 0, 1, 2, 0).contains("год не менялся"));
        assertEquals(MonfGhpHodLog.YEAR_MONTHS_TITLE, "Согласование лимита года с месяцами");
        assertEquals(
                "Пункт ИП на статьи блока: все статьи уже имели пункт стройки",
                MonfGhpHodLog.partIpgBindLine(0));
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
