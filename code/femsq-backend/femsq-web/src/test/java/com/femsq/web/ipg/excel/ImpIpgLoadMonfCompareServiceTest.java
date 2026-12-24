package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgMonfCoverageAgentTotals;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit: ε-сверка §6.7 и вердикт итогов агента §6.11.9.4.
 */
class ImpIpgLoadMonfCompareServiceTest {

    @Test
    void withinEpsAcceptsQuantum() {
        assertTrue(ImpIpgLoadMonfCompareService.withinEps(
                new BigDecimal("1.00000000"),
                new BigDecimal("1.00000001")));
    }

    @Test
    void withinEpsRejectsHardDelta() {
        assertFalse(ImpIpgLoadMonfCompareService.withinEps(
                new BigDecimal("1"),
                new BigDecimal("2")));
    }

    @Test
    void withinEpsTreatsNullAsZero() {
        assertTrue(ImpIpgLoadMonfCompareService.withinEps(null, BigDecimal.ZERO));
    }

    @Test
    void contradictionIsNotMatched() {
        ImpIpgMonfCoverageAgentTotals totals = totals(
                MonfAgentTotalsCoverage.VERDICT_CONTRADICTION,
                MonfAgentTotalsCoverage.LABEL_CONTRADICTION,
                true);
        assertFalse(ImpIpgLoadMonfCompareService.totalsMatched(totals));
        assertEquals(
                MonfAgentTotalsCoverage.LABEL_CONTRADICTION,
                ImpIpgLoadMonfCompareService.totalsLabel(totals));
    }

    @Test
    void planMismatchIsNotMatched() {
        ImpIpgMonfCoverageAgentTotals totals = totals(
                MonfAgentTotalsCoverage.VERDICT_PLAN_MISMATCH,
                MonfAgentTotalsCoverage.LABEL_PLAN_MISMATCH,
                false);
        assertFalse(ImpIpgLoadMonfCompareService.totalsMatched(totals));
    }

    @Test
    void matchedTotalsPassCompareGate() {
        ImpIpgMonfCoverageAgentTotals totals = totals(
                MonfAgentTotalsCoverage.VERDICT_MATCHED,
                MonfAgentTotalsCoverage.LABEL_MATCHED,
                false);
        assertTrue(ImpIpgLoadMonfCompareService.totalsMatched(totals));
    }

    @Test
    void missingTotalsAreNoFile() {
        assertFalse(ImpIpgLoadMonfCompareService.totalsMatched(null));
        assertEquals(
                MonfAgentTotalsCoverage.LABEL_NO_FILE,
                ImpIpgLoadMonfCompareService.totalsLabel(null));
    }

    @Test
    void closingCompareLineUsesOperatorLabels() {
        String line = ImpIpgLoadMonfCompareService.closingCompareLine(
                415, 415, 414, 414, 415, 737, 4170, 178, 415, 415, 415, 0,
                MonfAgentTotalsCoverage.LABEL_CONTRADICTION);
        assertEquals(
                "Сверка · лимит плана 415/415 · лимит файла 414/414 · сумма пункта 415/415"
                        + " · статьи фильтра 737/4170 · структура 178/415 · месяцы статей 415/415"
                        + " · итоги " + MonfAgentTotalsCoverage.LABEL_CONTRADICTION,
                line);
        assertFalse(line.contains("PART"));
        assertFalse(line.contains("C-m"));
        assertFalse(line.contains("G-ip"));
    }

    private static ImpIpgMonfCoverageAgentTotals totals(
            String verdict, String label, boolean refused) {
        return new ImpIpgMonfCoverageAgentTotals(
                verdict, label, refused, 0, refused ? 1 : 0, 0,
                "PART:7", 8, List.of(), List.of(), List.of());
    }
}
