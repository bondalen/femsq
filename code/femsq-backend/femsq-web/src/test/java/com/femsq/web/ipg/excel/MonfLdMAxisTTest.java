package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.util.AggAxis;
import com.femsq.database.util.AggAxisKind;
import com.femsq.database.util.AggYearMonthsResult;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * LdM ось T: класс A не подменяет год суммой месяцев.
 */
class MonfLdMAxisTTest {

    @Test
    void authorFixKeepsOriginalYearUnlikeGenericAxis() {
        BigDecimal year = new BigDecimal("10");
        BigDecimal[] months = new BigDecimal[12];
        months[0] = new BigDecimal("10.01");
        AggYearMonthsResult generic = AggAxis.reconcileYearMonthsMln(year, months);
        assertEquals(AggAxisKind.AUTHOR_FIX, generic.kind());
        assertEquals(0, new BigDecimal("10.01").compareTo(generic.limYear()));

        AggYearMonthsResult ldm = MonfLdMAxisT.reconcileKeepYear(year, months);
        assertEquals(AggAxisKind.AUTHOR_FIX, ldm.kind());
        assertEquals(0, year.compareTo(ldm.limYear()));
        assertFalse(MonfLdMAxisT.yearMonthsSettled(ldm.kind()));
    }

    @Test
    void quantumFixStillAdjustsDecemberAndKeepsYear() {
        BigDecimal year = new BigDecimal("12.00000001");
        BigDecimal[] months = new BigDecimal[12];
        for (int i = 0; i < 12; i++) {
            months[i] = BigDecimal.ONE;
        }
        AggYearMonthsResult ldm = MonfLdMAxisT.reconcileKeepYear(year, months);
        assertEquals(AggAxisKind.QUANTUM_FIX, ldm.kind());
        assertEquals(0, year.compareTo(ldm.limYear()));
        assertTrue(MonfLdMAxisT.yearMonthsSettled(ldm.kind()));
    }
}
