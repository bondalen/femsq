package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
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
        List<String> lines = MonfGhpHodLog.hSummaryLines(100, 99, 0, 0, 0, 0, 100);
        assertEquals("С пунктом ИП: 100 · к записи: 99", lines.get(0));
        assertTrue(lines.get(1).contains("Год совпал с суммой месяцев: 100"));
        assertTrue(lines.get(3).contains("сумма месяцев другая: 0"));
        assertEquals("Готово · согласовано 100 из 100", MonfGhpHodLog.hClosing(100, 100, 0, 0, 0, 0));
        assertTrue(MonfGhpHodLog.hClosing(10, 7, 0, 1, 2, 0).contains("год не равен сумме месяцев"));
        assertEquals(MonfGhpHodLog.YEAR_MONTHS_TITLE, "Согласование лимита года с месяцами");
        assertEquals(
                "Пункт ИП на статьи блока: все статьи уже имели пункт стройки",
                MonfGhpHodLog.partIpgBindLine(0));
        assertEquals(
                "Сопоставление с пунктами ИП: привязано 415 из 415 · статей с пунктом 4175 · очередь сверки 0",
                MonfGhpHodLog.afterIpgpClosing(415, 415, 4175, 0));
        assertEquals(
                "Подготовка не завершена · 051 закрытый 195=182+169 · сверка · рассогласованных блоков строек 1 · строек 415 · пунктов ИП 415 · сумм±0",
                MonfGhpHodLog.prepClosing("051 закрытый 195=182+169 · сверка", 415, 415, 0, 0, 1));
        assertEquals(
                "Подготовка завершена · строек 415 · пунктов ИП 415 · сумм±0",
                MonfGhpHodLog.prepClosing("051 закрытый 195=182+169 · сверка", 415, 415, 0, 0, 0));
        assertEquals(1, MonfGhpHodLog.writableRootCount(List.of(
                root(1, 10, false),
                root(2, 11, true))));
    }

    /**
     * Корень staging для счётчика «к записи».
     */
    private static ImpIpgLoadMonfRow root(int key, int ipgPn, boolean blockHard) {
        return new ImpIpgLoadMonfRow(
                key, 9, 1, key, "051-2000001", "name", BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null,
                null, null, null, null, null, null,
                1, null, ipgPn, null,
                "ROOT", null, blockHard, null, null, null,
                LocalDateTime.now());
    }

    @Test
    void blocksAndPartRu() {
        assertEquals("Границы блоков строек", MonfGhpHodLog.BLOCKS_TITLE);
        assertTrue(MonfGhpHodLog.blocksSummaryLines(10, 0).get(0).contains("Строек с границами блока: 10"));
        assertTrue(MonfGhpHodLog.blocksSummaryLines(10, 0).get(1).contains("уже были"));
        assertEquals("Готово · строек с границами 10", MonfGhpHodLog.blocksClosing(10));
        List<String> part = MonfGhpHodLog.partSummaryLines("051 закрытый 195=182+169 · сверка", 756, 0, 2);
        assertEquals("Статьи к записи по фильтру", MonfGhpHodLog.PART_TITLE);
        assertTrue(part.get(0).contains("051 закрытый 195=182+169 · сверка"));
        assertTrue(part.get(1).contains("К записи: 756"));
        assertTrue(part.get(2).contains("Без блока или статьи: 2"));
        assertTrue(part.stream().noneMatch(l -> l.contains("корзина 4") || l.contains("PART:")));
        assertEquals("Готово · к записи 756 · вне фильтра 0", MonfGhpHodLog.partClosing(756, 0));
        assertTrue(MonfGhpHodLog.partOrphanProblemLine(2).contains("без блока"));
        assertNull(MonfGhpHodLog.partOrphanProblemLine(0));
        assertEquals(
                "Подготовка не завершена · рассогласованных блоков строек 1 · строек 415 · кодов 413 · филиалов 4590 · проверка блоков 414/415 · слияний 0",
                MonfGhpHodLog.beforeIpgpClosing(415, 413, 4590, 414, 415, 0, 1));
    }

    @Test
    void takeDetailsCaps() {
        List<String> details = MonfGhpHodLog.takeDetails(List.of("a", "b", "c"), 2);
        assertEquals(3, details.size());
        assertTrue(details.get(2).contains("ещё 1"));
    }

    @Test
    void iBlockSiteTopIsTen() {
        assertEquals(10, MonfGhpHodLog.IBLOCK_SITE_TOP);
    }

    @Test
    void iBlockSummarySpeaksOfPassedCheck() {
        MonfBlockIdentityGate.Result gate = new MonfBlockIdentityGate.Result(
                List.of(), Set.of(), 415, 414,
                0, 0, 0, 0, 415,
                0, 0, 1, 0, 414,
                0, true, List.of(), List.of());
        List<String> lines = MonfGhpHodLog.iBlockSummaryLines(gate);
        assertEquals("Строек с границами блока: 415 · прошли проверку: 414", lines.get(0));
        assertTrue(lines.get(1).contains("сумма года оставлена как в файле, сумма месяцев другая 0"));
        assertTrue(lines.get(2).contains("Всего оставлено как в файле, сумма статей другая 0"));
        assertTrue(lines.get(2).contains("сумма статей не сошлась 1"));
        assertTrue(lines.stream().noneMatch(l -> l.contains("групповые операции")));
        assertTrue(lines.stream().noneMatch(l -> l.contains("год не менялся")));
        assertTrue(lines.stream().noneMatch(l -> l.contains("год не сошёлся")));
        assertEquals(
                "Подготовка не завершена · рассогласованных блоков строек 1 · Проверено 415 · прошли проверку 414 · год не равен сумме месяцев 0 · сумма статей не сошлась 1",
                MonfGhpHodLog.iBlockClosing(gate));
    }

    /**
     * Closing 2.1.7: отказ года у 7235 входит в «год не равен сумме месяцев», как в «Проблемах».
     */
    @Test
    void iBlockClosingCountsAuthorYearMismatch() {
        MonfBlockIdentityGate.Result gate = new MonfBlockIdentityGate.Result(
                List.of(), Set.of(), 418, 416,
                6, 1, 0, 0, 411,
                0, 0, 1, 0, 417,
                0, true, List.of(), List.of());
        assertEquals(1, MonfGhpHodLog.yearMismatchCount(gate));
        List<String> lines = MonfGhpHodLog.iBlockSummaryLines(gate);
        assertEquals(
                "Год и месяцы: совпало 411 · округление 6 · сумма года оставлена как в файле, сумма месяцев другая 1 · большое расхождение 0 · нет разбивки 0",
                lines.get(1));
        assertEquals(
                "Подготовка не завершена · рассогласованных блоков строек 2 · Проверено 418 · прошли проверку 416 · год не равен сумме месяцев 1 · сумма статей не сошлась 1",
                MonfGhpHodLog.iBlockClosing(gate));
    }

    /**
     * Округление копейки в 2.1.7: вводная и читаемая строка, без служебного счётчика persist.
     */
    @Test
    void iBlockOtherLinesSpeakQuantumWithoutPersistCounter() {
        String quantumLine = "051-2007229 · строка Excel 9460 · разница −0,000 000 01";
        MonfBlockIdentityGate.Result gate = new MonfBlockIdentityGate.Result(
                List.of(), Set.of(), 415, 413,
                6, 0, 0, 0, 409,
                0, 0, 1, 0, 414,
                0, true, List.of(quantumLine), List.of());
        List<String> lines = MonfGhpHodLog.iBlockOtherLines(gate);
        assertEquals(
                "Округление копейки: год и месяцы, 6 строек. Лимит года не менялся, разница ушла в декабрь.",
                lines.get(0));
        assertEquals(quantumLine, lines.get(1));
        assertTrue(lines.stream().noneMatch(l -> l.contains("изменено строк")));
        assertTrue(lines.stream().noneMatch(l -> l.contains("I-block row")));
        assertTrue(lines.stream().noneMatch(l -> l.contains("AGG_QUANTUM_FIX")));
        assertNull(MonfGhpHodLog.quantumYearMonthsIntro(0));
        assertEquals(
                List.of("год совпал с пунктом ИП, сумма месяцев другая"),
                MonfGhpHodLog.hDetailLines(0, List.of("год совпал с пунктом ИП, сумма месяцев другая")));
        assertEquals(
                "Округление копейки: год и месяцы, 1 стройка. Лимит года не менялся, разница ушла в декабрь.",
                MonfGhpHodLog.hDetailLines(1, List.of()).get(0));
        assertFalse(MonfGhpHodLog.hDetailLines(1, List.of("x")).get(0).contains("изменено строк"));
    }
}
