package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.util.AggAxisKind;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты SE accept lim (§6.6.9.13.3).
 */
class MonfAcceptLimSeTest {

    @Test
    void putsPositiveDeltaIntoLastNonZeroMonth() {
        // M06=5, M12=0; lim 5→5.01 → SE → M06
        ImpIpgLoadMonfRow row = root(1, "5.0", m(6, "5.0"));
        MonfAcceptLimSe.Result result = MonfAcceptLimSe.apply(row, new BigDecimal("5.01"), 77);

        assertEquals(AggAxisKind.AUTHOR_FIX, result.kind());
        assertEquals(6, result.seMonthIndex());
        assertEquals(77, result.row().iilmrIpgPn());
        assertEquals(0, new BigDecimal("5.01").compareTo(result.row().iilmrLimYear()));
        assertEquals(0, new BigDecimal("5.01").compareTo(result.row().iilmrM06()));
        assertNull(result.row().iilmrM12());
    }

    @Test
    void quantumFixUsesSeMonth() {
        ImpIpgLoadMonfRow row = root(2, "1.0", m(12, "1.0"));
        BigDecimal target = new BigDecimal("1.00000001");
        MonfAcceptLimSe.Result result = MonfAcceptLimSe.apply(row, target, 9);

        assertEquals(AggAxisKind.QUANTUM_FIX, result.kind());
        assertEquals(12, result.seMonthIndex());
        assertEquals(0, target.compareTo(result.row().iilmrM12()));
    }

    @Test
    void cascadesNegativeDeltaLeftWithoutGoingBelowZero() {
        // M11=1, M12=1; lim 2→0.5 → снять M12, остаток −0.5 с M11 → 0.5
        ImpIpgLoadMonfRow row = root(3, "2.0", m(11, "1.0"), m(12, "1.0"));
        MonfAcceptLimSe.Result result = MonfAcceptLimSe.apply(row, new BigDecimal("0.5"), 5);

        assertEquals(AggAxisKind.AUTHOR_FIX, result.kind());
        assertNull(result.row().iilmrM12());
        assertEquals(0, new BigDecimal("0.5").compareTo(result.row().iilmrM11()));
        assertEquals(11, result.seMonthIndex());
    }

    @Test
    void largePositiveDeltaStillAppliesToSeMonth() {
        // accept lim: большой δ всё равно в SE (оператор явно принял SmTtl)
        ImpIpgLoadMonfRow row = root(4, "1.0", m(12, "1.0"));
        MonfAcceptLimSe.Result result = MonfAcceptLimSe.apply(row, new BigDecimal("10.0"), 1);

        assertEquals(AggAxisKind.AUTHOR_FIX, result.kind());
        assertEquals(12, result.seMonthIndex());
        assertEquals(1, result.row().iilmrIpgPn());
        assertEquals(0, new BigDecimal("10.0").compareTo(result.row().iilmrLimYear()));
        assertEquals(0, new BigDecimal("10.0").compareTo(result.row().iilmrM12()));
    }

    @Test
    void blocksWhenNegativeDeltaCannotFitWithoutGoingBelowZero() {
        ImpIpgLoadMonfRow row = root(6, "1.0", m(12, "1.0"));
        MonfAcceptLimSe.Result result = MonfAcceptLimSe.apply(row, new BigDecimal("-5.0"), 3);

        assertEquals(AggAxisKind.BLOCK, result.kind());
        assertTrue(result.row().iilmrBlockHard());
        assertEquals(3, result.row().iilmrIpgPn());
        assertEquals(0, new BigDecimal("-5.0").compareTo(result.row().iilmrLimYear()));
        assertEquals(0, new BigDecimal("1.0").compareTo(result.row().iilmrM12()));
    }

    @Test
    void structWhenYearWithoutMonths() {
        ImpIpgLoadMonfRow row = root(5, "3.0");
        MonfAcceptLimSe.Result result = MonfAcceptLimSe.apply(row, new BigDecimal("3.5"), 2);

        assertEquals(AggAxisKind.STRUCT, result.kind());
        assertNull(result.seMonthIndex());
        assertEquals(0, new BigDecimal("3.5").compareTo(result.row().iilmrLimYear()));
    }

    private static ImpIpgLoadMonfRow root(int key, String lim, MonthSpec... months) {
        BigDecimal limBd = new BigDecimal(lim);
        BigDecimal[] m = new BigDecimal[12];
        for (MonthSpec spec : months) {
            m[spec.index()] = new BigDecimal(spec.value());
        }
        return new ImpIpgLoadMonfRow(
                key, 2, 1, 10, "051-1", "name", limBd,
                null, null, null, null,
                m[0], m[1], m[2], m[3], m[4], m[5],
                m[6], m[7], m[8], m[9], m[10], m[11],
                11, null, null, 501,
                "ROOT", null, false, null, null, null,
                LocalDateTime.now());
    }

    private static MonthSpec m(int month1to12, String value) {
        return new MonthSpec(month1to12 - 1, value);
    }

    private record MonthSpec(int index, String value) {
    }
}
