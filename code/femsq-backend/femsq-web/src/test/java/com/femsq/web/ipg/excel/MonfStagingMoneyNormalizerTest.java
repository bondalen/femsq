package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты ProgPrep H (ось T на staging).
 */
class MonfStagingMoneyNormalizerTest {

    @Test
    void quantumFixAdjustsM12AndKeepsWritable() {
        ImpIpgLoadMonfRow row = root(
                bd("12.00000001"),
                monthsFilled(bd("1")));
        MonfStagingMoneyNormalizer.Result result = MonfStagingMoneyNormalizer.normalize(List.of(row));
        assertEquals(1, result.processed());
        assertEquals(1, result.fixed());
        assertEquals(0, result.blocked());
        ImpIpgLoadMonfRow out = result.rows().get(0);
        assertEquals(bd("1.00000001"), out.iilmrM12());
        assertEquals(0, bd("12.00000001").compareTo(out.iilmrLimYear()));
        assertFalse(out.iilmrBlockHard());
    }

    @Test
    void authorFixKeepsYearAndBlocksWrite() {
        ImpIpgLoadMonfRow row = root(bd("10"), monthsFilled(bd("0.83416667")));
        // 12 * 0.83416667 = 10.01000004 → |δ|≈0.01, класс A, не block floor 1
        MonfStagingMoneyNormalizer.Result result = MonfStagingMoneyNormalizer.normalize(List.of(row));
        assertEquals(1, result.processed());
        assertEquals(1, result.author());
        assertEquals(0, result.fixed());
        ImpIpgLoadMonfRow out = result.rows().get(0);
        assertEquals(0, bd("10").compareTo(out.iilmrLimYear()));
        assertEquals(0, bd("0.83416667").compareTo(out.iilmrM01()));
        assertTrue(out.iilmrBlockHard());
        assertTrue(result.logLines().get(0).contains("сумма года оставлена как в файле"));
    }

    @Test
    void blockSetsBlockHard() {
        ImpIpgLoadMonfRow row = root(bd("100"), monthsFilled(bd("1")));
        MonfStagingMoneyNormalizer.Result result = MonfStagingMoneyNormalizer.normalize(List.of(row));
        assertEquals(1, result.blocked());
        assertTrue(result.rows().get(0).iilmrBlockHard());
    }

    @Test
    void skipsMergedAndNonRoot() {
        ImpIpgLoadMonfRow merged = root(bd("10"), monthsFilled(bd("1")));
        merged = withMerged(merged, 99);
        ImpIpgLoadMonfRow cost = withRole(root(bd("10"), monthsFilled(bd("1"))), "COST");
        MonfStagingMoneyNormalizer.Result result =
                MonfStagingMoneyNormalizer.normalize(List.of(merged, cost));
        assertEquals(0, result.processed());
    }

    private static ImpIpgLoadMonfRow root(BigDecimal lim, BigDecimal[] months) {
        return new ImpIpgLoadMonfRow(
                1, 2, 1, 10, "014-2000001", "name", lim,
                null, null, null, null,
                months[0], months[1], months[2], months[3],
                months[4], months[5], months[6], months[7],
                months[8], months[9], months[10], months[11],
                1, null, 50, null,
                "ROOT", null, false, null, null, null,
                LocalDateTime.now());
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

    private static BigDecimal[] monthsFilled(BigDecimal each) {
        BigDecimal[] m = new BigDecimal[12];
        for (int i = 0; i < 12; i++) {
            m[i] = each;
        }
        return m;
    }

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }
}
