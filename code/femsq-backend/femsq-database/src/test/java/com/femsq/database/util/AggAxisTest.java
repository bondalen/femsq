package com.femsq.database.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
// AggYearMonthsResult in same package

class AggAxisTest {

    @Test
    void ok_whenExactAfterRound() {
        AggAxisResult r = AggAxis.reconcileMln(
                bd("100.00000000"),
                bd("50.00000000"),
                bd("30.00000000"),
                bd("20.00000000"));
        assertEquals(AggAxisKind.OK, r.kind());
        assertEquals(AggAxisResult.CODE_OK, r.logCode());
        assertTrue(r.writable());
    }

    @Test
    void quantumFix_site3555Pattern() {
        // Ttl на 1e-8 больше суммы частей
        AggAxisResult r = AggAxis.reconcileMln(
                bd("1634.23604378"),
                bd("1470.8124394"),
                bd("114.39652306"),
                bd("49.02708131"));
        assertEquals(AggAxisKind.QUANTUM_FIX, r.kind());
        assertEquals(bd("1634.23604378"), r.ttl());
        assertEquals(bd("49.02708132"), r.oth());
        assertEquals(0, r.ttl().subtract(r.wrk().add(r.equ()).add(r.oth())).compareTo(BigDecimal.ZERO));
    }

    @Test
    void block_whenDeltaAboveFloor() {
        // parts=90, δ=10 > ε_block=max(1, 1%·100)=1
        AggAxisResult r = AggAxis.reconcileMln(
                bd("100.00000000"),
                bd("40.00000000"),
                bd("30.00000000"),
                bd("20.00000000"));
        assertEquals(AggAxisKind.BLOCK, r.kind());
        assertFalse(r.writable());
    }

    @Test
    void authorFix_smallMismatch() {
        // δ = 0.0001 млн (= 100 ₽) — больше ε_q, меньше ε_block=1
        AggAxisResult r = AggAxis.reconcileMln(
                bd("100.00010000"),
                bd("50"),
                bd("30"),
                bd("20"));
        assertEquals(AggAxisKind.AUTHOR_FIX, r.kind());
        assertEquals(bd("100.00000000"), r.ttl());
        assertEquals(AggAxisResult.CODE_AUTHOR, r.logCode());
    }

    @Test
    void struct_ttlWithoutParts() {
        AggAxisResult r = AggAxis.reconcileMln(bd("10"), null, null, null);
        assertEquals(AggAxisKind.STRUCT, r.kind());
        assertEquals(bd("10.00000000"), r.ttl());
        assertTrue(r.writable());
    }

    @Test
    void struct_partsWithoutTtl() {
        AggAxisResult r = AggAxis.reconcileMln(null, bd("1"), bd("2"), bd("3"));
        assertEquals(AggAxisKind.STRUCT, r.kind());
        assertTrue(r.writable());
    }

    @Test
    void roundMln_fromDoubleNoise() {
        BigDecimal raw = BigDecimal.valueOf(1.234567891234);
        assertEquals(bd("1.23456789"), FemsqMoney.roundMln(raw));
    }

    @Test
    void yearMonths_quantumFix_toM12() {
        BigDecimal[] months = months(bd("1"), bd("1"), bd("1"), bd("1"), bd("1"), bd("1"),
                bd("1"), bd("1"), bd("1"), bd("1"), bd("1"), bd("1"));
        // ΣM=12, year = 12 + 1e-8
        AggYearMonthsResult r = AggAxis.reconcileYearMonthsMln(bd("12.00000001"), months);
        assertEquals(AggAxisKind.QUANTUM_FIX, r.kind());
        assertEquals(bd("12.00000001"), r.limYear());
        assertEquals(bd("1.00000001"), r.months()[11]);
        assertTrue(r.writable());
    }

    @Test
    void yearMonths_authorFix_setsYearFromSum() {
        BigDecimal[] months = months(bd("2"), null, null, null, null, null,
                null, null, null, null, null, null);
        AggYearMonthsResult r = AggAxis.reconcileYearMonthsMln(bd("2.00010000"), months);
        assertEquals(AggAxisKind.AUTHOR_FIX, r.kind());
        assertEquals(bd("2.00000000"), r.limYear());
    }

    @Test
    void yearMonths_block_whenDeltaHuge() {
        BigDecimal[] months = months(bd("1"), null, null, null, null, null,
                null, null, null, null, null, null);
        AggYearMonthsResult r = AggAxis.reconcileYearMonthsMln(bd("100"), months);
        assertEquals(AggAxisKind.BLOCK, r.kind());
        assertFalse(r.writable());
    }

    @Test
    void yearMonths_struct_yearWithoutMonths() {
        AggYearMonthsResult r = AggAxis.reconcileYearMonthsMln(bd("10"), new BigDecimal[12]);
        assertEquals(AggAxisKind.STRUCT, r.kind());
        assertTrue(r.writable());
    }

    private static BigDecimal[] months(BigDecimal... values) {
        BigDecimal[] m = new BigDecimal[12];
        System.arraycopy(values, 0, m, 0, values.length);
        return m;
    }

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }
}
