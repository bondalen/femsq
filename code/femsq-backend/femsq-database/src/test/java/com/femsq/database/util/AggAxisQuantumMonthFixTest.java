package com.femsq.database.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * Q-fix оси C по месяцу: ulp 1e−8 (как 051-2007229 m.12) → δ→187.
 */
class AggAxisQuantumMonthFixTest {

    @Test
    void quantumFixAbsorbsOneUlpIntoOth() {
        BigDecimal t = new BigDecimal("2680.73899999");
        BigDecimal w = new BigDecimal("1769.646");
        BigDecimal e = new BigDecimal("566.56");
        BigDecimal o = new BigDecimal("344.533");
        AggAxisResult before = AggAxis.reconcileMln(t, w, e, o);
        assertEquals(AggAxisKind.QUANTUM_FIX, before.kind());

        AggAxisResult after = AggAxis.reconcileMln(t, w, e, before.oth());
        assertEquals(AggAxisKind.OK, after.kind());
        assertEquals(0, FemsqMoney.nz(after.deltaBefore()).compareTo(BigDecimal.ZERO));
    }

    @Test
    void structuralGapIsNotQuantum() {
        AggAxisResult r = AggAxis.reconcileMln(
                new BigDecimal("61.82"),
                new BigDecimal("100"),
                new BigDecimal("200"),
                new BigDecimal("4932.31"));
        assertNotEquals(AggAxisKind.QUANTUM_FIX, r.kind());
        assertEquals(AggAxisKind.BLOCK, r.kind());
    }
}
