package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.IpgPn;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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
        assertTrue(lines.get(0).contains("Без привязки: 7"));
        assertTrue(lines.get(1).contains("051-9×5"));
        assertTrue(MonfCdHodLog.bindClosing(3649, 3681, 32).contains("в очереди сверки 32"));
        assertTrue(MonfCdHodLog.dMissSummaryLines(Map.of(), 5).isEmpty());
    }

    @Test
    void bindBodyShowsMismatchReasonAndMlnMask() {
        ImpIpgLoadMonfRow carrier = new ImpIpgLoadMonfRow(
                1, 2, 1, 9580, "051-2007235", "name", new BigDecimal("1301.58500002"),
                null, null, null, null,
                new BigDecimal("1301.58500002"), null, null, null, null, null,
                null, null, null, null, null, null,
                11, null, null, 501,
                "ROOT", null, false, null, null, null,
                LocalDateTime.now());
        IpgPn pn = new IpgPn(
                15736, 33, 1, 11, "051-2007235", "cst", "ag",
                new BigDecimal("1301.585"), null, null, null, null, null, null, null, 2, "Агентская");
        MonfPassportBaskets.Result baskets = MonfPassportBaskets.build(
                9, 33, List.of(carrier), List.of(pn));
        MonfIpgPnMatcher.Miss miss = new MonfIpgPnMatcher.Miss(
                MonfIpgPnMatcher.MissKind.SM_MISMATCH, 1, pn);
        List<MonfCdHodLog.BindMiss> misses = List.of(new MonfCdHodLog.BindMiss(
                "051-2007235", "Агентская", 9580, new BigDecimal("1301.58500002"), miss));

        List<String> lines = MonfCdHodLog.bindBodyLines(415, 414, baskets, misses, 10);
        String joined = String.join("\n", lines);
        assertTrue(joined.contains("Строек к привязке: 415"));
        assertTrue(joined.contains("Привязано к пункту ИП: 414"));
        assertTrue(joined.contains("Очередь сверки с ИП: 1"));
        assertTrue(joined.contains("лимит Excel не равен сумме пункта ИП"));
        assertTrue(joined.contains("1 301,585 000 02"));
        assertTrue(joined.contains("1 301,585 000 00"));
        assertTrue(joined.contains("0,000 000 02"));
        assertTrue(joined.contains("вкладка «Сверка с ИП»"));
        assertEquals(
                "Привязка пунктов инвестиционной программы · 414 из 415 · в очереди 1",
                MonfCdHodLog.bindTitle(414, 415, 1));
        assertEquals("1 301,585 000 02", MonfCdHodLog.formatMlnLog(new BigDecimal("1301.58500002")));
    }
}
