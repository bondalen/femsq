package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты сводки строк вне сверки для «Ход» (§6.10.9.3.2b).
 */
class MonfFHodLogTest {

    @Test
    void filteredRowsUseOperatorWordingWithoutLetterF() {
        ImpIpgLoadMonfRow pending = withRole(1, 10, "PENDING", null, null, "x", 1);
        ImpIpgLoadMonfRow filtered = withRole(2, 20, "COST_FILTERED", 172, null, null, 1);
        ImpIpgLoadMonfRow donor = withRole(3, 30, "ROOT", null, 9, "051-1", 1);
        ImpIpgLoadMonfRow orphan = withRole(4, 40, "ROOT", null, null, "051-9", 2);
        ImpIpgLoadMonfRow bound = withRole(5, 50, "ROOT", null, null, "051-2", 1);
        bound = withIpg(bound, 100);

        MonfPassportBaskets.Result baskets = MonfPassportBaskets.build(
                3, 30, List.of(pending, filtered, donor, orphan, bound), List.of());

        MonfFHodLog.Summary s = MonfFHodLog.summarize(
                List.of(pending, filtered, donor, orphan, bound),
                baskets,
                Map.of(1, 10, 2, 20),
                Map.of(10, "АД", 20, "ИД"),
                5);

        assertEquals(1, s.pendingCount());
        assertEquals(1, s.filteredCount());
        assertEquals(0, s.ambiguousCount());
        assertEquals(1, s.donorCount());
        assertEquals(1, s.orphanRootCount());
        assertTrue(s.needsAttention());
        assertTrue(s.lines().get(0).startsWith("Вне сверки: "));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("не входит в фильтр загрузки: 1")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("Не распознано: 1")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("Слито в одну стройку")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("«АД»") || l.contains("По схемам")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("Стройки без пункта в ИП: 1")));
        assertTrue(s.lines().stream().noneMatch(l -> l.contains("корзина 4") || l.contains("≈")));
        assertEquals("Есть неразобранные строки: 1", MonfFHodLog.closing(s));
        assertEquals("Строки вне сверки с ИП", MonfFHodLog.TITLE);
    }

    @Test
    void tripletOutsideFilterIsReadyWithoutZeroNoise() {
        ImpIpgLoadMonfRow filtered = withRole(2, 20, "COST_FILTERED", 227, null, "051-1", 1);
        ImpIpgLoadMonfRow bound = withIpg(withRole(5, 50, "ROOT", null, null, "051-2", 1), 100);
        MonfPassportBaskets.Result baskets = MonfPassportBaskets.build(
                3, 30, List.of(filtered, bound), List.of());

        MonfFHodLog.Summary s = MonfFHodLog.summarize(
                List.of(filtered, bound),
                baskets,
                Map.of(1, 10),
                Map.of(10, "Агентская"),
                5);

        assertEquals(1, s.filteredCount());
        assertFalse(s.needsAttention());
        assertTrue(s.lines().stream().noneMatch(l -> l.startsWith("Не распознано")));
        assertTrue(s.lines().stream().noneMatch(l -> l.startsWith("Имя статьи неоднозначно")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("грид «Вне сверки»")));
        assertEquals("Готово · вне сверки " + s.basket4Count(), MonfFHodLog.closing(s));
    }

    @Test
    void ambiguousNamePointsToReviewTabs() {
        ImpIpgLoadMonfRow ambiguous = withRole(2, 23, "COST_FILTERED", null, null, "051-1", 1);
        MonfPassportBaskets.Result baskets = MonfPassportBaskets.build(
                3, 30, List.of(ambiguous), List.of());

        MonfFHodLog.Summary s = MonfFHodLog.summarize(
                List.of(ambiguous),
                baskets,
                Map.of(1, 10),
                Map.of(10, "Инвестиционная"),
                5);

        assertEquals(1, s.ambiguousCount());
        assertEquals(0, s.filteredCount());
        assertTrue(s.needsAttention());
        assertTrue(s.lines().stream().anyMatch(l -> l.equals("Имя статьи неоднозначно: 1")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("«Статьи cost»")));
        assertEquals("Есть неразобранные строки: 1", MonfFHodLog.closing(s));
    }

    private static ImpIpgLoadMonfRow withRole(
            int key, int excel, String role, Integer stc, Integer merged, String code, int sh) {
        return new ImpIpgLoadMonfRow(
                key, 2, sh, excel, code, "n" + key, BigDecimal.ONE,
                null, null, null, null,
                BigDecimal.ONE, null, null, null, null, null,
                null, null, null, null, null, null,
                null, stc, null, null,
                role, merged, false, null, null, null,
                LocalDateTime.now());
    }

    private static ImpIpgLoadMonfRow withIpg(ImpIpgLoadMonfRow row, int ipg) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), row.iilmrStcKey(), ipg, row.iilmrOgKey(),
                row.iilmrRole(), row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }
}
