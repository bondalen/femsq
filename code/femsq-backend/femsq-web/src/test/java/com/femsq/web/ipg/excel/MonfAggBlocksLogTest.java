package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.model.ImpIpgLoadMonfAgg;
import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Разбор блоков AGG + ∪ (§6.6.9.11): пример агент 7 ∪ АД 6 → 9.
 */
class MonfAggBlocksLogTest {

    @Test
    void unionAgentSevenAndSchemeSixYieldsNine() {
        ImpIpgLoadMonfAgg agent = win(1, null, 1, 9, 20);
        ImpIpgLoadMonfAgg ad = win(2, 12, 2, 21, 30);
        // агент: 1..7; АД: 1,2,3,4 + 8,9 (нет 5,6,7 из агента; +2 новых)
        List<ImpIpgLoadMonfAggRowInsert> rows = List.of(
                row(1, 1), row(1, 2), row(1, 3), row(1, 4), row(1, 5), row(1, 6), row(1, 7),
                row(2, 1), row(2, 2), row(2, 3), row(2, 4), row(2, 8), row(2, 9));

        ImpIpgLoadLogContext logCtx = new ImpIpgLoadLogContext(3);
        MonfAggBlocksLog.UnionStats stats = MonfAggBlocksLog.append(
                logCtx,
                new MonfAggBlocksLog.Input(
                        List.of(agent, ad),
                        rows,
                        Map.of(
                                1, "a", 2, "b", 3, "c", 4, "d", 5, "e", 6, "f", 7, "g", 8, "h", 9, "i"),
                        Map.of(12, "АД"),
                        "Все статьи (без ограничения ключей)",
                        Set.of(),
                        true,
                        0,
                        0,
                        List.of(),
                        List.of(),
                        true));

        assertEquals(9, stats.unionKeys().size());
        assertEquals(3, stats.onlyAgent());
        assertEquals(4, stats.both());
        assertEquals(2, stats.onlySchemes());
        assertTrue(stats.hasAgent());
        String html = logCtx.buildHtmlLog();
        assertTrue(html.contains("Разбор блоков строк агрегации по агенту и по схемам"));
        assertTrue(html.contains("в целом по агенту"));
        assertTrue(html.contains("по схеме «АД»"));
        assertTrue(html.contains("Итог объединения блоков"));
        assertTrue(html.contains("Статей для разбора строк: 9"));
        assertTrue(html.contains("только в «агент»: 3"));
        assertTrue(html.contains("только в схемах: 2"));
        assertTrue(html.contains("В объединении статей: 9"));
        assertTrue(html.contains("Фильтр статей:"));
        assertTrue(html.contains("окно №"));
        assertFalse(html.contains("∪"));
        assertFalse(html.contains("stamped="));
        assertFalse(html.contains("AggRow"));
        assertFalse(html.contains("stc="));
    }

    @Test
    void formatTopNamesTruncates() {
        Set<Integer> keys = Set.of(1, 2, 3, 4, 5);
        String s = MonfAggBlocksLog.formatTopNames(keys, Map.of(1, "один", 2, "два"), 2);
        assertTrue(s.contains("один"));
        assertTrue(s.contains("и ещё 3"));
        assertFalse(s.contains("ключ"));
        assertEquals("«один» (1) · «два» (2) · и ещё 3", s);
        assertEquals("статья 9", MonfAggBlocksLog.formatTopNames(Set.of(9), Map.of(), 2));
    }

    @Test
    void partFilterLabelMatchesParametersTab() {
        MonfStcFilterProfile closed = MonfStcFilterProfile.fromPart(
                new com.femsq.database.model.IpgLdMStcPart(
                        6, "051 закрытый 195=182+169", null, null, false,
                        java.util.List.of(195, 172, 187),
                        java.util.List.of(
                                new com.femsq.database.model.IpgLdMStcPartMember(195, "SUM", 212),
                                new com.femsq.database.model.IpgLdMStcPartMember(172, "SUM", 212),
                                new com.femsq.database.model.IpgLdMStcPartMember(187, "SUM", 212))));
        assertEquals("051 закрытый 195=182+169 · сверка", MonfAggBlocksLog.formatFilterLabel(closed));
        assertEquals(
                "051 закрытый 195=182+169 · сверка",
                MonfGateHodLog.filterLabelRu(closed));

        MonfStcFilterProfile flat = MonfStcFilterProfile.fromPart(
                new com.femsq.database.model.IpgLdMStcPart(
                        2, "111", null, null, false,
                        java.util.List.of(195),
                        java.util.List.of(
                                new com.femsq.database.model.IpgLdMStcPartMember(195, null, null))));
        assertEquals("111 · без ролей", MonfAggBlocksLog.formatFilterLabel(flat));
        assertEquals("Фильтр #6 · без ролей", MonfAggBlocksLog.formatFilterLabel(MonfStcFilterProfile.partRef(6)));
    }

    @Test
    void technicalAggNoteIsHidden() {
        ImpIpgLoadMonfAgg smoke = new ImpIpgLoadMonfAgg(
                1, 3, null, 1, 9, 37, "051 общий cost r9–37", LocalDateTime.now());
        ImpIpgLoadMonfAgg operator = new ImpIpgLoadMonfAgg(
                1, 3, null, 1, 9, 37, "пилот общего блока", LocalDateTime.now());
        assertEquals(null, MonfAggBlocksLog.aggNoteForHod(smoke));
        assertEquals("пилот общего блока", MonfAggBlocksLog.aggNoteForHod(operator));
    }

    private static ImpIpgLoadMonfAgg win(
            int key, Integer scheme, int num, int start, int end) {
        return new ImpIpgLoadMonfAgg(
                key, 3, scheme, num, start, end, null, LocalDateTime.now());
    }

    private static ImpIpgLoadMonfAggRowInsert row(int aggKey, int stcKey) {
        return ImpIpgLoadMonfAggRowInsert.auto(
                3,
                aggKey,
                10 + stcKey,
                "n" + stcKey,
                null,
                BigDecimal.ONE,
                stcKey,
                MonfAggCostStamp.NAME_OK,
                MonfAggCostStamp.GRID_MATCH);
    }
}
