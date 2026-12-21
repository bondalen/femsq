package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.IpgPn;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты сводок корзин 2/4 для «Ход» (§6.6.9.13.4).
 */
class MonfPassportBasketLogTest {

    @Test
    void basket2SummaryIncludesAbCountsAndTopCodes() {
        ImpIpgLoadMonfRow aCarrier = root(1, 10, "051-1", "10.0", null);
        ImpIpgLoadMonfRow bCarrier = root(2, 20, "051-999", "1.0", null);
        IpgPn unboundPn = pn(101, "051-1", "12.0");

        MonfPassportBaskets.Result result = MonfPassportBaskets.build(
                3, 30, List.of(aCarrier, bCarrier), List.of(unboundPn));

        List<String> lines = MonfPassportBasketLog.basket2SummaryLines(result, 5);
        assertEquals(4, lines.size());
        assertEquals("Очередь сверки с ИП: 2", lines.get(0));
        assertEquals("· пункт ИП есть, стройка не привязана: 1", lines.get(1));
        assertEquals("· пункта в ИП нет: 1", lines.get(2));
        assertTrue(lines.get(3).startsWith("Коды очереди:"));
        assertTrue(lines.get(3).contains("051-1×1"));
        assertTrue(lines.get(3).contains("051-999×1"));
    }

    @Test
    void basket4SummaryGroupsByRole() {
        ImpIpgLoadMonfRow filtered = cost(10, 100, "COST_FILTERED", 172);
        ImpIpgLoadMonfRow skip = withRole(11, 110, "SKIP", null);
        ImpIpgLoadMonfRow pending = withRole(12, 120, "PENDING", null);

        MonfPassportBaskets.Result result = MonfPassportBaskets.build(
                3, 30, List.of(filtered, skip, pending), List.of());

        List<String> lines = MonfPassportBasketLog.basket4SummaryLines(result, 5);
        assertTrue(lines.get(0).contains("прочее / аудит ≈ 3"));
        assertTrue(lines.get(1).startsWith("по ролям:"));
        assertTrue(lines.get(1).contains("COST_FILTERED=1"));
        assertTrue(lines.get(1).contains("SKIP=1"));
        assertTrue(lines.get(1).contains("PENDING=1"));
    }

    @Test
    void basket2ProblemLineNullWhenEmpty() {
        assertNull(MonfPassportBasketLog.basket2ProblemLine(0));
        assertTrue(MonfPassportBasketLog.basket2ProblemLine(7)
                .contains("Очередь сверки с ИП: 7"));
        assertTrue(MonfPassportBasketLog.basket2ProblemLine(7)
                .contains("Сверка с ИП"));
    }

    private static ImpIpgLoadMonfRow root(
            int key, int excelRow, String code, String lim, Integer ipgPn) {
        BigDecimal limBd = new BigDecimal(lim);
        return new ImpIpgLoadMonfRow(
                key, 2, 1, excelRow, code, "name", limBd,
                null, null, null, null,
                limBd, null, null, null, null, null,
                null, null, null, null, null, null,
                11, null, ipgPn, 501,
                "ROOT", null, false, null, null, null,
                LocalDateTime.now());
    }

    private static ImpIpgLoadMonfRow cost(int key, int excelRow, String role, int stc) {
        return new ImpIpgLoadMonfRow(
                key, 2, 1, excelRow, null, "cost", BigDecimal.ONE,
                null, null, null, null,
                BigDecimal.ONE, null, null, null, null, null,
                null, null, null, null, null, null,
                null, stc, 50, null,
                role, null, false, null, null, null,
                LocalDateTime.now());
    }

    private static ImpIpgLoadMonfRow withRole(int key, int excelRow, String role, Integer stc) {
        return new ImpIpgLoadMonfRow(
                key, 2, 1, excelRow, "x", "skip", null,
                null, null, null, null,
                null, null, null, null, null, null,
                null, null, null, null, null, null,
                null, stc, null, null,
                role, null, false, null, null, null,
                LocalDateTime.now());
    }

    private static IpgPn pn(int key, String code, String sm) {
        return new IpgPn(
                key, 30, 1, 11, code, "cst", "og",
                new BigDecimal(sm), null, null, null, null, null, null, null, 1, "АД");
    }
}
