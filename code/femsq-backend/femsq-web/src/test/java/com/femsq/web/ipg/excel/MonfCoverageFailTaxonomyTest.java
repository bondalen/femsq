package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.femsq.database.model.ImpIpgMonfCoverageRow;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit taxonomy failClass (§6.11).
 */
class MonfCoverageFailTaxonomyTest {

    @Test
    void classifiesMissSiblingAlonePassportGip() {
        ImpIpgMonfCoverageRow pass = row(
                "A", true, "OK", new BigDecimal("1"), new BigDecimal("1"), false);
        ImpIpgMonfCoverageRow missSib = row(
                "A", false, "MISSING", new BigDecimal("0"), null, false);
        ImpIpgMonfCoverageRow missAlone = row(
                "B", false, "MISSING", null, null, false);
        ImpIpgMonfCoverageRow passport = row(
                "C", false, "DELTA", null, new BigDecimal("10"), true);
        ImpIpgMonfCoverageRow gip = row(
                "D", false, "DELTA", new BigDecimal("1"), new BigDecimal("100"), true);

        List<ImpIpgMonfCoverageRow> out = MonfCoverageFailTaxonomy.annotate(
                List.of(pass, missSib, missAlone, passport, gip));
        assertNull(out.get(0).failClass());
        assertEquals(MonfCoverageFailTaxonomy.MISS_SIBLING_PASS, out.get(1).failClass());
        assertEquals(MonfCoverageFailTaxonomy.MISS_ALONE, out.get(2).failClass());
        assertEquals(MonfCoverageFailTaxonomy.PASSPORT, out.get(3).failClass());
        assertEquals(MonfCoverageFailTaxonomy.GIP, out.get(4).failClass());
        assertEquals(true, out.get(3).inExcel());
    }

    private static ImpIpgMonfCoverageRow row(
            String code,
            boolean pass,
            String status,
            BigDecimal sm,
            BigDecimal lim,
            boolean inExcel) {
        return new ImpIpgMonfCoverageRow(
                1, code, "n", "ag", 2, "АД",
                sm, lim == null ? null : 1, lim, sm,
                status, lim, null, true, null, pass, null, inExcel);
    }
}
