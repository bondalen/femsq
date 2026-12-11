package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты сводки B2 для «Ход» (§6.6.9.12.1).
 */
class MonfB2HodLogTest {

    @Test
    void summarizesCostPendingAndMissingRoots() {
        ImpIpgLoadMonfRow rootOk = root(1, 10, "051-1", 1);
        ImpIpgLoadMonfRow cost = cost(2, 11, "051-1", 172, 1);
        ImpIpgLoadMonfRow rootMiss = root(3, 20, "051-2", 1);
        ImpIpgLoadMonfRow pending = pending(4, 21, "Чужое", 1);

        MonfB2HodLog.Summary s = MonfB2HodLog.summarize(
                List.of(rootOk, cost, rootMiss, pending),
                Set.of(172, 187),
                5,
                Map.of(172, "Оборудование"),
                10);

        assertEquals(1, s.costCount());
        assertEquals(1, s.pendingCount());
        assertEquals(2, s.rootCount());
        assertEquals(1, s.rootsWithCost());
        assertEquals(1, s.rootsWithoutCost());
        assertTrue(s.lines().get(0).contains("∪ пунктов = 2"));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("COST на стройках = 1")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("«Оборудование»")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("без COST (top):") && l.contains("051-2")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("PENDING (не распознано) ≈ 1")));
        assertTrue(MonfB2HodLog.closing(s, 2).contains("COST=1"));
    }

    @Test
    void noWhitelistJargonInLines() {
        MonfB2HodLog.Summary s = MonfB2HodLog.summarize(
                List.of(root(1, 1, "A", 1)),
                Set.of(1),
                0,
                Map.of(),
                5);
        String joined = String.join("\n", s.lines());
        assertTrue(!joined.toLowerCase().contains("whitelist"));
        assertTrue(!joined.toLowerCase().contains("namemap"));
    }

    private static ImpIpgLoadMonfRow root(int key, int excel, String code, int sh) {
        return new ImpIpgLoadMonfRow(
                key, 1, sh, excel, code, "root", BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, "ROOT", null, false, null, null, null, null);
    }

    private static ImpIpgLoadMonfRow cost(int key, int excel, String code, int stc, int sh) {
        return new ImpIpgLoadMonfRow(
                key, 1, sh, excel, code, "cost", BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, stc, null, null, "COST", null, false, null, null, null, null);
    }

    private static ImpIpgLoadMonfRow pending(int key, int excel, String name, int sh) {
        return new ImpIpgLoadMonfRow(
                key, 1, sh, excel, null, name, BigDecimal.ONE,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, "PENDING", null, false, null, null, null, null);
    }
}
