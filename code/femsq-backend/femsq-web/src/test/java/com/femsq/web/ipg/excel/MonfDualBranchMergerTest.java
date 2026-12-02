package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты ProgPrep G (двоящуры / ADR 013).
 */
class MonfDualBranchMergerTest {

    @Test
    void mergesTwoBranchesOntoLargerLimCarrier() {
        ImpIpgLoadMonfRow a = root(1, 10, "051-2001182", "10.0", 100, 501);
        ImpIpgLoadMonfRow b = root(2, 20, "051-2001182", "3.0", 100, 502);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(List.of(a, b));

        assertEquals(1, result.groupCount());
        assertEquals(1, result.mergedRowCount());
        Map<Integer, ImpIpgLoadMonfRow> byKey = index(result.rows());
        ImpIpgLoadMonfRow carrier = byKey.get(1);
        ImpIpgLoadMonfRow donor = byKey.get(2);
        assertEquals(0, new BigDecimal("13.0").compareTo(carrier.iilmrLimYear()));
        assertEquals(501, carrier.iilmrOgKey());
        assertNull(carrier.iilmrMergedInto());
        assertEquals(0, BigDecimal.ZERO.compareTo(donor.iilmrLimYear()));
        assertEquals(1, donor.iilmrMergedInto());
        assertTrue(result.logLines().get(0).contains("carrier=1"));
    }

    @Test
    void tieBreakKeepsEarlierExcelRow() {
        ImpIpgLoadMonfRow a = root(1, 30, "051-1", "5.0", 7, 1);
        ImpIpgLoadMonfRow b = root(2, 10, "051-1", "5.0", 7, 2);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(List.of(a, b));
        Map<Integer, ImpIpgLoadMonfRow> byKey = index(result.rows());
        assertEquals(2, byKey.get(2).iilmrKey());
        assertNull(byKey.get(2).iilmrMergedInto());
        assertEquals(2, byKey.get(1).iilmrMergedInto());
        assertTrue(result.logLines().get(0).contains("tie-break"));
    }

    @Test
    void skipsWhenSingleBranchOrMissingOg() {
        ImpIpgLoadMonfRow a = root(1, 1, "051-1", "5.0", 7, 10);
        ImpIpgLoadMonfRow b = root(2, 2, "051-1", "1.0", 7, 10);
        ImpIpgLoadMonfRow c = root(3, 3, "051-2", "1.0", 8, null);
        MonfDualBranchMerger.Result result = MonfDualBranchMerger.merge(List.of(a, b, c));
        assertEquals(0, result.groupCount());
        assertEquals(0, result.mergedRowCount());
    }

    private static Map<Integer, ImpIpgLoadMonfRow> index(List<ImpIpgLoadMonfRow> rows) {
        return rows.stream().collect(Collectors.toMap(ImpIpgLoadMonfRow::iilmrKey, Function.identity()));
    }

    private static ImpIpgLoadMonfRow root(
            int key, int excelRow, String code, String lim, int ipgPn, Integer og) {
        BigDecimal limBd = new BigDecimal(lim);
        return new ImpIpgLoadMonfRow(
                key, 2, 1, excelRow, code, "name", limBd,
                null, null, null, null,
                limBd, null, null, null, null, null,
                null, null, null, null, null, null,
                11, null, ipgPn, og,
                "ROOT", null, false, null, null, null,
                LocalDateTime.now());
    }
}
