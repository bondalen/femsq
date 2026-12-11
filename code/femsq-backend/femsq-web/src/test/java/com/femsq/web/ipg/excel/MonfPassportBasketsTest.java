package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.IpgPn;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты селекторов корзин 2/4 (§6.6.9.13.1).
 */
class MonfPassportBasketsTest {

    @Test
    void viewASuggestsSingleUnboundCarrierAndComputesDelta() {
        ImpIpgLoadMonfRow carrier = root(1, 10, "051-1", "10.0", null);
        ImpIpgLoadMonfRow bound = root(2, 20, "051-2", "1.0", 200);
        IpgPn unboundPn = pn(101, "051-1", "12.0");
        IpgPn alreadyBound = pn(200, "051-2", "1.0");

        MonfPassportBaskets.Result result = MonfPassportBaskets.build(
                3, 30, List.of(carrier, bound), List.of(unboundPn, alreadyBound));

        assertEquals(1, result.basket2Count());
        MonfPassportBaskets.Basket2Row row = result.basket2().get(0);
        assertEquals(MonfPassportBaskets.VIEW_A, row.view());
        assertEquals(101, row.ipgpKey());
        assertEquals(1, row.stagingRowKey());
        assertEquals(0, new BigDecimal("-2.0").compareTo(row.delta()));
        assertEquals(MonfPassportBaskets.STATUS_DELTA, row.status());
        assertEquals(1, row.candidatesCount());
        assertEquals(0, result.basket4Count());
    }

    @Test
    void viewALeavesBindEmptyWhenMultipleCandidates() {
        ImpIpgLoadMonfRow a = root(1, 10, "051-1", "10.0", null);
        ImpIpgLoadMonfRow b = root(2, 20, "051-1", "3.0", null);
        IpgPn pn = pn(101, "051-1", "13.0");

        MonfPassportBaskets.Result result = MonfPassportBaskets.build(
                3, 30, List.of(a, b), List.of(pn));

        MonfPassportBaskets.Basket2Row row = result.basket2().get(0);
        assertNull(row.stagingRowKey());
        assertEquals(2, row.candidatesCount());
        assertEquals(MonfPassportBaskets.STATUS_NO_BIND, row.status());
    }

    @Test
    void viewBListsCarrierWithoutIpgCode() {
        ImpIpgLoadMonfRow orphan = root(5, 50, "051-999", "1.0", null);
        MonfPassportBaskets.Result result = MonfPassportBaskets.build(
                3, 30, List.of(orphan), List.of(pn(1, "051-1", "1.0")));

        assertEquals(1, result.basket2Count());
        MonfPassportBaskets.Basket2Row row = result.basket2().get(0);
        assertEquals(MonfPassportBaskets.VIEW_B, row.view());
        assertEquals(MonfPassportBaskets.STATUS_NO_IPG, row.status());
        assertNull(row.ipgpKey());
    }

    @Test
    void basket4CollectsFilteredSkipAndDonors() {
        ImpIpgLoadMonfRow filtered = cost(10, 100, "COST_FILTERED", 172);
        ImpIpgLoadMonfRow skip = withRole(11, 110, "SKIP", null);
        ImpIpgLoadMonfRow donor = donor(12, 120, "051-1", 1);
        ImpIpgLoadMonfRow costOk = cost(13, 130, "COST", 187);
        ImpIpgLoadMonfRow rootOk = root(1, 10, "051-1", "1.0", 50);

        MonfPassportBaskets.Result result = MonfPassportBaskets.build(
                3, 30, List.of(filtered, skip, donor, costOk, rootOk), List.of());

        assertEquals(3, result.basket4Count());
        assertTrue(result.basket4().stream().anyMatch(r -> "COST_FILTERED".equals(r.role())));
        assertTrue(result.basket4().stream().anyMatch(r -> r.hint().startsWith("G′ donor")));
        assertTrue(result.basket4().stream().noneMatch(r -> "COST".equals(r.role())));
    }

    private static ImpIpgLoadMonfRow root(
            int key, int excelRow, String code, String lim, Integer ipgPn) {
        BigDecimal limBd = new BigDecimal(lim);
        return new ImpIpgLoadMonfRow(
                key, 2, 1, excelRow, code, "name", limBd,
                null, null, null, null,
                limBd, null, null, null, null, null,
                null, null, null, null, null, null,
                11, null, ipgPn, 501,
                "ROOT", null, false, null, null, null,
                LocalDateTime.now());
    }

    private static ImpIpgLoadMonfRow donor(int key, int excelRow, String code, int mergedInto) {
        return new ImpIpgLoadMonfRow(
                key, 2, 1, excelRow, code, "donor", BigDecimal.ZERO,
                null, null, null, null,
                BigDecimal.ZERO, null, null, null, null, null,
                null, null, null, null, null, null,
                11, null, null, 502,
                "ROOT", mergedInto, false, null, null, null,
                LocalDateTime.now());
    }

    private static ImpIpgLoadMonfRow cost(int key, int excelRow, String role, int stc) {
        return new ImpIpgLoadMonfRow(
                key, 2, 1, excelRow, null, "cost", BigDecimal.ONE,
                null, null, null, null,
                BigDecimal.ONE, null, null, null, null, null,
                null, null, null, null, null, null,
                null, stc, 50, null,
                role, null, false, null, null, null,
                LocalDateTime.now());
    }

    private static ImpIpgLoadMonfRow withRole(int key, int excelRow, String role, Integer stc) {
        return new ImpIpgLoadMonfRow(
                key, 2, 1, excelRow, "x", "skip", null,
                null, null, null, null,
                null, null, null, null, null, null,
                null, null, null, null, null, null,
                null, stc, null, null,
                role, null, false, null, null, null,
                LocalDateTime.now());
    }

    private static IpgPn pn(int key, String code, String sm) {
        return new IpgPn(
                key, 30, 1, 11, code, "cst", "og",
                new BigDecimal(sm), null, null, null, null, null, null, null, 1, "АД");
    }
}
