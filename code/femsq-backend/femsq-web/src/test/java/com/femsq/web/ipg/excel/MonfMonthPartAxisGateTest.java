package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.IpgUtPlPnLmMnCell;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.7.x: ∀m ΣPART(m) == @212(m).
 */
class MonfMonthPartAxisGateTest {

    @Test
    void okWhenPartsMatchTotalEachMonth() {
        List<IpgUtPlPnLmMnCell> cells = List.of(
                cell(1, 212, 1, "10"),
                cell(1, 195, 1, "6"),
                cell(1, 172, 1, "4"),
                cell(1, 212, 2, "5"),
                cell(1, 187, 2, "5"));
        MonfMonthPartAxisGate.Result result = MonfMonthPartAxisGate.evaluate(
                cells, Set.of(195, 172, 187));
        assertEquals(1, result.checkedPlPn());
        assertEquals(1, result.okPlPn());
        assertEquals(0, result.mismatchMonths());
    }

    @Test
    void reportsMismatchMonth() {
        List<IpgUtPlPnLmMnCell> cells = List.of(
                cell(9, 212, 3, "10"),
                cell(9, 195, 3, "7"),
                cell(9, 172, 3, "2"));
        MonfMonthPartAxisGate.Result result = MonfMonthPartAxisGate.evaluate(
                cells, Set.of(195, 172, 187));
        assertEquals(1, result.checkedPlPn());
        assertEquals(0, result.okPlPn());
        assertEquals(1, result.mismatchMonths());
        assertEquals(3, result.mismatches().get(0).month());
        assertTrue(MonfMonthPartAxisGate.formatMismatch(result.mismatches().get(0))
                .contains("plPn=9"));
    }

    @Test
    void ignoresStcOutsideWhitelist() {
        List<IpgUtPlPnLmMnCell> cells = List.of(
                cell(1, 212, 1, "10"),
                cell(1, 195, 1, "10"),
                cell(1, 201, 1, "99"));
        MonfMonthPartAxisGate.Result result = MonfMonthPartAxisGate.evaluate(
                cells, Set.of(195, 172, 187));
        assertEquals(1, result.okPlPn());
        assertEquals(0, result.mismatchMonths());
    }

    private static IpgUtPlPnLmMnCell cell(int plPn, int stc, int month, String lim) {
        return new IpgUtPlPnLmMnCell(1, plPn, stc, month, new BigDecimal(lim));
    }
}
