package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.6.9.13.0.3 I-block C+T.
 */
class MonfBlockIdentityGateTest {

    @Test
    void identifiesRootWhenTOkAndNoCostParts() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root), MonfStcFilterProfile.all());
        assertEquals(1, result.rootsChecked());
        assertEquals(1, result.identified());
        assertTrue(result.identifiedRootKeys().contains(1));
        assertEquals(1, result.tOk() + result.tQuantum() + result.tAuthor());
        assertTrue(result.cSkipped() >= 1);
    }

    @Test
    void blocksWhenYearMonthsHardMismatch() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "100", "1");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root), MonfStcFilterProfile.all());
        assertEquals(1, result.rootsChecked());
        assertEquals(0, result.identified());
        assertTrue(result.tBlocked() >= 1 || result.tStruct() >= 1);
        assertTrue(result.rows().get(0).iilmrBlockHard() || result.tStruct() >= 1);
    }

    @Test
    void axisCCheckableWhenAllAndPartsSumOk() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10");
        ImpIpgLoadMonfRow c1 = cost(2, 12, 195, "6");
        ImpIpgLoadMonfRow c2 = cost(3, 13, 172, "4");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, c1, c2), MonfStcFilterProfile.all());
        assertTrue(result.identifiedRootKeys().contains(1));
        assertEquals(0, result.cBlocked());
    }

    @Test
    void customFilterSkipsAxisC() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10");
        ImpIpgLoadMonfRow c1 = cost(2, 12, 195, "3");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, c1), MonfStcFilterProfile.triplet());
        assertTrue(result.identifiedRootKeys().contains(1));
        assertTrue(result.cSkipped() >= 1);
        assertFalse(result.logLines().isEmpty());
    }

    @Test
    void clearsStickyBlockHardWhenAxesPassOnTriplet() {
        ImpIpgLoadMonfRow sticky = new ImpIpgLoadMonfRow(
                1, 1, 1, 10, "051-1", "root", new BigDecimal("10"),
                null, null, null, null,
                new BigDecimal("10"), null, null, null, null, null, null, null, null, null, null, null,
                1, null, null, 1, "ROOT", null, true, 10, 30, null, null);
        ImpIpgLoadMonfRow c1 = cost(2, 12, 195, "3");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(sticky, c1), MonfStcFilterProfile.triplet());
        assertTrue(result.identifiedRootKeys().contains(1));
        assertFalse(result.rows().get(0).iilmrBlockHard());
    }

    private static ImpIpgLoadMonfRow rootWithMonths(
            int key, int excelRow, String year, String m01) {
        BigDecimal y = new BigDecimal(year);
        BigDecimal m = new BigDecimal(m01);
        return new ImpIpgLoadMonfRow(
                key, 1, 1, excelRow, "051-1", "root", y,
                null, null, null, null,
                m, null, null, null, null, null, null, null, null, null, null, null,
                1, null, null, 1, "ROOT", null, false, excelRow, excelRow + 20, null, null);
    }

    private static ImpIpgLoadMonfRow cost(int key, int excelRow, int stc, String lim) {
        BigDecimal l = new BigDecimal(lim);
        return new ImpIpgLoadMonfRow(
                key, 1, 1, excelRow, null, "c", l,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, stc, null, null, "COST", null, false, null, null, null, null);
    }
}
