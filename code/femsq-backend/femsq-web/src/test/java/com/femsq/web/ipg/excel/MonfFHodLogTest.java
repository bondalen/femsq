package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты сводки F для «Ход» (§6.6.9.12.3).
 */
class MonfFHodLogTest {

    @Test
    void classifiesPendingFilteredDonorsAndOrphans() {
        ImpIpgLoadMonfRow pending = withRole(1, 10, "PENDING", null, null, "x", 1);
        ImpIpgLoadMonfRow filtered = withRole(2, 20, "COST_FILTERED", 172, null, null, 1);
        ImpIpgLoadMonfRow donor = withRole(3, 30, "ROOT", null, 9, "051-1", 1);
        ImpIpgLoadMonfRow orphan = withRole(4, 40, "ROOT", null, null, "051-9", 2);
        ImpIpgLoadMonfRow bound = withRole(5, 50, "ROOT", null, null, "051-2", 1);
        // bound with ipg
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
        assertEquals(1, s.donorCount());
        assertEquals(1, s.orphanRootCount());
        assertTrue(s.basket4Count() >= 3);
        assertTrue(s.lines().get(0).contains("не очередь сверки с ИП"));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("PENDING (не распознано) ≈ 1")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("вне профиля stCost ≈ 1")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("«АД»") || l.contains("PENDING по схемам")));
        assertTrue(s.lines().stream().anyMatch(l -> l.contains("стройки без пункта в ИП: 1")));
        assertTrue(MonfFHodLog.closing(s).contains("корзина4="));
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
