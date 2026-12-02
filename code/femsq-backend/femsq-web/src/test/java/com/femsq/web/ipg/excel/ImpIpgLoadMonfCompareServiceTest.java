package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * Unit: ε-сверка §6.7.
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
}
