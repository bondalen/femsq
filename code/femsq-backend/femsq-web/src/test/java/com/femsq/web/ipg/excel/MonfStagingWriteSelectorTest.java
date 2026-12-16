package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты отбора MERGE (§6.6.7) — dual → Σ.
 */
class MonfStagingWriteSelectorTest {

    @Test
    void sumsDualRootSameIpgPn() {
        ImpIpgLoadMonfRow a = root(10, 50, "0.280583", 5);
        ImpIpgLoadMonfRow b = root(20, 50, "0.000417", 25);
        MonfStagingWriteSelector.Result result =
                MonfStagingWriteSelector.select(List.of(a, b));
        assertEquals(2, result.candidateCount());
        assertEquals(1, result.writers().size());
        assertEquals(1, result.duplicateSkipCount());
        assertEquals(10, result.writers().get(0).iilmrExcelRow());
        assertEquals(0, new BigDecimal("0.281")
                .compareTo(result.writers().get(0).iilmrLimYear()));
    }

    /**
     * После §6.11.7 split у ИД/АД разные {@code ipgPn} — Σ dual не срабатывает.
     */
    @Test
    void keepsSeparateWritersWhenDifferentIpgPn() {
        ImpIpgLoadMonfRow id = root(10, 100, "0.280583", 5);
        ImpIpgLoadMonfRow ad = root(20, 200, "0.000417", 25);
        MonfStagingWriteSelector.Result result =
                MonfStagingWriteSelector.select(List.of(id, ad));
        assertEquals(2, result.candidateCount());
        assertEquals(2, result.writers().size());
        assertEquals(0, result.duplicateSkipCount());
    }

    @Test
    void skipsBlockHardAndMerged() {
        ImpIpgLoadMonfRow ok = root(1, 10, "1", 1);
        ImpIpgLoadMonfRow blocked = withBlock(root(2, 11, "1", 2), true);
        ImpIpgLoadMonfRow merged = withMerged(root(3, 12, "1", 3), 99);
        MonfStagingWriteSelector.Result result =
                MonfStagingWriteSelector.select(List.of(ok, blocked, merged));
        assertEquals(1, result.writers().size());
        assertEquals(1, result.blockedCount());
        assertEquals(1, result.mergedSkipCount());
        assertEquals(10, result.writers().get(0).iilmrIpgPn());
    }

    @Test
    void skipsCostAndUnstamped() {
        ImpIpgLoadMonfRow cost = withRole(root(1, 10, "1", 1), "COST");
        ImpIpgLoadMonfRow noPn = withPn(root(2, 11, "1", 2), null);
        MonfStagingWriteSelector.Result result =
                MonfStagingWriteSelector.select(List.of(cost, noPn));
        assertTrue(result.writers().isEmpty());
        assertEquals(0, result.candidateCount());
    }

    private static ImpIpgLoadMonfRow root(int excelRow, int ipgPn, String lim, int key) {
        return new ImpIpgLoadMonfRow(
                key, 2, 1, excelRow, "014-2000001", "name", new BigDecimal(lim),
                null, null, null, null,
                null, null, null, null, null, null,
                null, null, null, null, null, null,
                1, null, ipgPn, null,
                "ROOT", null, false, null, null, null,
                LocalDateTime.now());
    }

    private static ImpIpgLoadMonfRow withBlock(ImpIpgLoadMonfRow row, boolean hard) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), row.iilmrStcKey(), row.iilmrIpgPn(), row.iilmrOgKey(),
                row.iilmrRole(), row.iilmrMergedInto(), hard,
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }

    private static ImpIpgLoadMonfRow withMerged(ImpIpgLoadMonfRow row, int into) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), row.iilmrStcKey(), row.iilmrIpgPn(), row.iilmrOgKey(),
                row.iilmrRole(), into, row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }

    private static ImpIpgLoadMonfRow withRole(ImpIpgLoadMonfRow row, String role) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), row.iilmrStcKey(), row.iilmrIpgPn(), row.iilmrOgKey(),
                role, row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }

    private static ImpIpgLoadMonfRow withPn(ImpIpgLoadMonfRow row, Integer pn) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), row.iilmrStcKey(), pn, row.iilmrOgKey(),
                row.iilmrRole(), row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }
}
