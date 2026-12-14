package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты сводки переноса статей для «Ход» (§6.6.9.12.1 / §6.10.6.8).
 */
class MonfB2HodLogTest {

    @Test
    void summarizesArticlesAndSkipsRootJargonWhenNoRoots() {
        ImpIpgLoadMonfRow cost = cost(2, 11, "051-1", 172, 11);
        ImpIpgLoadMonfRow pending = pending(4, 21, "Чужое", 11);

        MonfB2HodLog.Summary s = MonfB2HodLog.summarize(
                List.of(cost, pending),
                Set.of(172, 187),
                5,
                Map.of(172, "Оборудование"),
                Map.of(11, "Агентская"),
                10);

        assertEquals(1, s.costCount());
        assertEquals(1, s.pendingCount());
        assertEquals(0, s.rootCount());
        assertTrue(s.lines().get(0).contains("Статей из разбора агрегации: 2"));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("Проставлено строк статей: 1")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("«Оборудование» (172): 1")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("Агентская: 1")));
        assertTrue(s.lines().stream().anyMatch(l ->
                l.contains("Строк ещё без статьи (ожидают следующих шагов): 1")));
        String joined = String.join("\n", s.lines());
        assertFalse(joined.contains("ROOT"));
        assertFalse(joined.contains("COST="));
        assertFalse(joined.contains("sh11"));
        assertTrue(MonfB2HodLog.closing(s, 2).contains("Готово · статей 1 · типов 2 · без статьи 1"));
        assertEquals(
                "Статьи и коды готовы · статей 1 · кодов 413/413",
                MonfB2HodLog.parentClosing(1, 413, 413));
    }

    @Test
    void summarizesRootsWhenPresent() {
        ImpIpgLoadMonfRow rootOk = root(1, 10, "051-1", 1);
        ImpIpgLoadMonfRow cost = cost(2, 11, "051-1", 172, 1);
        ImpIpgLoadMonfRow rootMiss = root(3, 20, "051-2", 1);

        MonfB2HodLog.Summary s = MonfB2HodLog.summarize(
                List.of(rootOk, cost, rootMiss),
                Set.of(172),
                3,
                Map.of(172, "Оборудование"),
                Map.of(),
                10);

        assertEquals(2, s.rootCount());
        assertEquals(1, s.rootsWithCost());
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("Строек: 2")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("Стройки без статьи (top):")
                && l.contains("051-2")));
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
        assertFalse(joined.toLowerCase().contains("whitelist"));
        assertFalse(joined.toLowerCase().contains("namemap"));
        assertFalse(joined.contains("∪"));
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
