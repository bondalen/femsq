package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты ProgPrep G′ (двоящуры до D / ADR 013 · §6.6.9.13.0.1).
 */
class MonfDualBranchMergerTest {

    @Test
    void mergesSplitLimOntoLargerCarrierWhenIpgPnNull() {
        ImpIpgLoadMonfRow a = root(1, 10, "051-2001182", "10.0", null, 501);
        ImpIpgLoadMonfRow b = root(2, 20, "051-2001182", "3.0", null, 502);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(
                List.of(a, b), Map.of(10, "Филиал А", 20, "Филиал Б"));

        assertEquals(1, result.groupCount());
        assertEquals(1, result.mergedRowCount());
        assertEquals(1, result.groups().size());
        assertEquals("051-2001182", result.groups().get(0).code());
        assertEquals(2, result.groups().get(0).branches().size());
        Map<Integer, ImpIpgLoadMonfRow> byKey = index(result.rows());
        ImpIpgLoadMonfRow carrier = byKey.get(1);
        ImpIpgLoadMonfRow donor = byKey.get(2);
        assertEquals(0, new BigDecimal("13.0").compareTo(carrier.iilmrLimYear()));
        assertEquals(501, carrier.iilmrOgKey());
        assertNull(carrier.iilmrIpgPn());
        assertNull(carrier.iilmrMergedInto());
        assertEquals(0, BigDecimal.ZERO.compareTo(donor.iilmrLimYear()));
        assertEquals(1, donor.iilmrMergedInto());
    }

    @Test
    void mergesEvenWhenIpgPnAlreadyDiffer() {
        ImpIpgLoadMonfRow a = root(1, 10, "051-2001182", "10.0", 100, 501);
        ImpIpgLoadMonfRow b = root(2, 20, "051-2001182", "3.0", 200, 502);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(List.of(a, b));
        assertEquals(1, result.groupCount());
        Map<Integer, ImpIpgLoadMonfRow> byKey = index(result.rows());
        assertEquals(0, new BigDecimal("13.0").compareTo(byKey.get(1).iilmrLimYear()));
        assertEquals(1, byKey.get(2).iilmrMergedInto());
    }

    @Test
    void tieBreakKeepsEarlierExcelRow() {
        ImpIpgLoadMonfRow a = root(1, 30, "051-1", "5.0", null, 1);
        ImpIpgLoadMonfRow b = root(2, 10, "051-1", "5.0", null, 2);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(List.of(a, b));
        Map<Integer, ImpIpgLoadMonfRow> byKey = index(result.rows());
        assertEquals(2, byKey.get(2).iilmrKey());
        assertNull(byKey.get(2).iilmrMergedInto());
        assertEquals(2, byKey.get(1).iilmrMergedInto());
        assertTrue(result.groups().get(0).tieBreak());
    }

    @Test
    void skipsWhenSingleBranchOrMissingOg() {
        ImpIpgLoadMonfRow a = root(1, 1, "051-1", "5.0", null, 10);
        ImpIpgLoadMonfRow b = root(2, 2, "051-1", "1.0", null, 10);
        ImpIpgLoadMonfRow c = root(3, 3, "051-2", "1.0", null, null);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(List.of(a, b, c));
        assertEquals(0, result.groupCount());
        assertEquals(0, result.mergedRowCount());
        assertTrue(result.groups().isEmpty());
    }

    @Test
    void doesNotGroupDifferentCodes() {
        ImpIpgLoadMonfRow a = root(1, 1, "051-1", "5.0", null, 10);
        ImpIpgLoadMonfRow b = root(2, 2, "051-2", "1.0", null, 20);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(List.of(a, b));
        assertEquals(0, result.groupCount());
    }

    @Test
    void mergesPendingRoleBeforeDUnderGPrime2a() {
        // До D роль ещё PENDING; isBlockRoot принимает PENDING+ROOT (§6.6.9.13.0.3 smoke)
        ImpIpgLoadMonfRow a = pending(1, 10, "051-2000618", "55.0", 556);
        ImpIpgLoadMonfRow b = pending(2, 20, "051-2000618", "23.0", 181);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(
                List.of(a, b), Map.of(), Set.of(1, 2));
        assertEquals(1, result.groupCount());
        assertEquals(1, result.mergedRowCount());
    }

    @Test
    void skipsWhenNotInIdentifiedSet() {
        ImpIpgLoadMonfRow a = root(1, 10, "051-2001182", "10.0", null, 501);
        ImpIpgLoadMonfRow b = root(2, 20, "051-2001182", "3.0", null, 502);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(
                List.of(a, b), Map.of(), Set.of(1));
        assertEquals(0, result.groupCount());
    }

    @Test
    void hodGroupSpansReadableWithoutMergedDump() {
        ImpIpgLoadMonfRow a = root(1, 10, "051-2000618", "55.0", null, 556);
        ImpIpgLoadMonfRow b = root(2, 20, "051-2000618", "23.0", null, 181);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(
                List.of(a, b), Map.of(10, "Надым-Пур-Таз", 20, "Другой"));
        ImpIpgLoadLogContext ctx = new ImpIpgLoadLogContext(3);
        String root = ctx.beginSpan(
                com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO,
                com.femsq.database.ipglog.ImpIpgLoadLogScope.PROGPREP,
                com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_START,
                MonfGhpHodLog.G_TITLE);
        MonfGhpHodLog.appendGroupSpans(ctx, result.groups());
        ctx.endSpan(
                root,
                com.femsq.database.ipglog.ImpIpgLoadLogLevel.SUCCESS,
                com.femsq.database.ipglog.ImpIpgLoadLogScope.PROGPREP,
                com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_END,
                MonfGhpHodLog.gClosing(1, 1));
        String html = ctx.buildHtmlLog();
        assertTrue(html.contains("Двоящур 1 · код 051-2000618"));
        assertTrue(html.contains("Надым-Пур-Таз"));
        assertTrue(html.contains("Носитель: excelRow 10"));
        assertTrue(html.contains("Слито excel-строк (не носитель): 1"));
        assertFalse(html.contains("merged="));
        assertFalse(html.contains("G′ group"));
        assertFalse(html.contains("carrier="));
    }

    private static Map<Integer, ImpIpgLoadMonfRow> index(List<ImpIpgLoadMonfRow> rows) {
        return rows.stream().collect(Collectors.toMap(ImpIpgLoadMonfRow::iilmrKey, Function.identity()));
    }

    private static ImpIpgLoadMonfRow root(
            int key, int excelRow, String code, String lim, Integer ipgPn, Integer og) {
        return row(key, excelRow, code, lim, ipgPn, og, "ROOT");
    }

    private static ImpIpgLoadMonfRow pending(
            int key, int excelRow, String code, String lim, Integer og) {
        return row(key, excelRow, code, lim, null, og, "PENDING");
    }

    private static ImpIpgLoadMonfRow row(
            int key, int excelRow, String code, String lim, Integer ipgPn, Integer og, String role) {
        BigDecimal limBd = new BigDecimal(lim);
        return new ImpIpgLoadMonfRow(
                key, 2, 1, excelRow, code, "name", limBd,
                null, null, null, null,
                limBd, null, null, null, null, null,
                null, null, null, null, null, null,
                11, null, ipgPn, og,
                role, null, false, null, null, null,
                LocalDateTime.now());
    }
}
