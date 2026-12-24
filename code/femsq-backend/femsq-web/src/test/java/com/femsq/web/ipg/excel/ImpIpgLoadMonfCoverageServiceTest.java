package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.femsq.database.model.ImpIpgLoad;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgMonfCoverageAgShRow;
import com.femsq.database.model.ImpIpgMonfCoverageResult;
import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgUtPlP;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.IpgLeavesService;
import com.femsq.database.service.IpgLdMStcPartService;
import com.femsq.database.service.IpgUtPlService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.11 / §6.11.5–.6 покрытие: MISSING / OK / DELTA + оси T/C / sitePass + GrAgSh.
 */
class ImpIpgLoadMonfCoverageServiceTest {

    @Test
    void exactEqualAllowsQuantumEps() {
        // |δ| = ε_q → OK; 2·ε_q → DELTA (ulp-хвост правят на write / UPDATE lim)
        assertTrue(ImpIpgLoadMonfCoverageService.exactEqual(
                new BigDecimal("1301.585"),
                new BigDecimal("1301.58500001")));
        assertFalse(ImpIpgLoadMonfCoverageService.exactEqual(
                new BigDecimal("1301.585"),
                new BigDecimal("1301.58500002")));
    }

    @Test
    void classifiesMissingOkAndDeltaWithAxes() {
        ImpIpgLoadMonfService monfService = mock(ImpIpgLoadMonfService.class);
        ImpIpgLoadService loadService = mock(ImpIpgLoadService.class);
        IpgUtPlService utPlService = mock(IpgUtPlService.class);
        IpgLeavesService leavesService = mock(IpgLeavesService.class);
        ImpIpgLoadMonfStagingService stagingService = emptyStaging();

        ImpIpgLoadMonf monf = new ImpIpgLoadMonf(
                3, 11, 206, "t", null, "Свод", "Лимит", false, 1, null,
                LocalDateTime.now(), null, "TRIPLET", "Филиал", null, null);
        when(monfService.get(3)).thenReturn(Optional.of(monf));
        when(loadService.getLoad(11)).thenReturn(Optional.of(
                new ImpIpgLoad(11, 30, "sql_iii", null, null, LocalDateTime.now())));
        when(leavesService.listPns(30)).thenReturn(List.of(
                pn(10, "051-1", "A", "AgA", 2, "Агентская", BigDecimal.TEN),
                pn(20, "051-2", "B", "AgA", 2, "Агентская", new BigDecimal("5.0")),
                pn(30, "051-3", "C", "AgA", 2, "Агентская", new BigDecimal("1.0"))));
        when(utPlService.listUtPlPByPlan(206)).thenReturn(List.of(
                new IpgUtPlP(100, 206, 20, new BigDecimal("5.0"), null),
                new IpgUtPlP(101, 206, 30, new BigDecimal("2.0"), null),
                new IpgUtPlP(102, 206, 30, new BigDecimal("9.0"), 99)));
        when(utPlService.sumLmMnByPlan(206)).thenReturn(Map.of(
                100, Map.of(
                        212, new BigDecimal("5.0"),
                        195, new BigDecimal("3.0"),
                        172, new BigDecimal("2.0")),
                101, Map.of(
                        212, new BigDecimal("2.0"),
                        195, new BigDecimal("1.0"),
                        187, new BigDecimal("0.5"))));

        ImpIpgLoadMonfCoverageService svc = new ImpIpgLoadMonfCoverageService(
                monfService, loadService, utPlService, leavesService, stagingService, testResolver());
        ImpIpgMonfCoverageResult result = svc.coverage(3);

        assertEquals(3, result.rowCount());
        assertEquals(1, result.missingCount());
        assertEquals(2, result.coveredCount());
        assertEquals(1, result.okCount());
        assertEquals(1, result.deltaCount());
        assertEquals(ImpIpgLoadMonfCoverageService.STATUS_MISSING, result.rows().get(0).status());
        assertFalse(result.rows().get(0).sitePass());
        assertNull(result.rows().get(0).axisTOk());
        assertEquals("AgA", result.rows().get(0).agentName());

        assertEquals(ImpIpgLoadMonfCoverageService.STATUS_OK, result.rows().get(1).status());
        assertTrue(result.rows().get(1).axisTOk());
        assertTrue(result.rows().get(1).axisCOk());
        assertTrue(result.rows().get(1).sitePass());

        assertEquals(ImpIpgLoadMonfCoverageService.STATUS_DELTA, result.rows().get(2).status());
        // TRIPLET включает сверку суммы; здесь ещё и DELTA по Sm
        assertEquals(101, result.rows().get(2).iuplpKey());
        assertTrue(result.rows().get(2).axisTOk());
        assertFalse(result.rows().get(2).axisCOk());
        assertFalse(result.rows().get(2).sitePass());
        assertEquals(1, result.sitePassCount());
        assertEquals(0, result.stubSchemePointCount());
        assertEquals(0, result.stubAfterPlanCount());
        assertEquals(1, result.agShRows().size());
        ImpIpgMonfCoverageAgShRow ag = result.agShRows().get(0);
        assertEquals("AgA", ag.agentName());
        assertEquals(2, ag.schemeKey());
        assertEquals(3, ag.pointCount());
        assertEquals(2, ag.coveredCount());
        assertEquals(1, ag.missingCount());
        assertFalse(ag.stubScheme());
        assertFalse(ag.stubAfterPlan());
    }

    @Test
    void agShFlagsStubAfterPlanWhenScheme4HasUtPl() {
        ImpIpgLoadMonfService monfService = mock(ImpIpgLoadMonfService.class);
        ImpIpgLoadService loadService = mock(ImpIpgLoadService.class);
        IpgUtPlService utPlService = mock(IpgUtPlService.class);
        IpgLeavesService leavesService = mock(IpgLeavesService.class);
        ImpIpgLoadMonfStagingService stagingService = emptyStaging();

        ImpIpgLoadMonf monf = new ImpIpgLoadMonf(
                3, 11, 206, "t", null, "Свод", "Лимит", false, 1, null,
                LocalDateTime.now(), null, "TRIPLET", "Филиал", null, null);
        when(monfService.get(3)).thenReturn(Optional.of(monf));
        when(loadService.getLoad(11)).thenReturn(Optional.of(
                new ImpIpgLoad(11, 30, "sql_iii", null, null, LocalDateTime.now())));
        when(leavesService.listPns(30)).thenReturn(List.of(
                pn(10, "051-1", "A", "AgA", 4, "Не определена", new BigDecimal("3")),
                pn(20, "051-2", "B", "AgA", 2, "Агентская", new BigDecimal("5")),
                pn(30, "014-1", "C", "AgB", 4, "Не определена", new BigDecimal("1"))));
        when(utPlService.listUtPlPByPlan(206)).thenReturn(List.of(
                new IpgUtPlP(100, 206, 10, new BigDecimal("3"), null),
                new IpgUtPlP(101, 206, 20, new BigDecimal("5"), null)));
        when(utPlService.sumLmMnByPlan(206)).thenReturn(Map.of(
                100, Map.of(212, new BigDecimal("3"), 195, new BigDecimal("3")),
                101, Map.of(212, new BigDecimal("5"), 195, new BigDecimal("5"))));

        ImpIpgMonfCoverageResult result = new ImpIpgLoadMonfCoverageService(
                monfService, loadService, utPlService, leavesService, stagingService, testResolver()).coverage(3);

        assertEquals(2, result.stubSchemePointCount());
        assertEquals(1, result.stubAfterPlanCount());
        assertEquals(3, result.agShRows().size());

        ImpIpgMonfCoverageAgShRow stubA = result.agShRows().stream()
                .filter(r -> r.agentName().equals("AgA") && r.schemeKey() == 4)
                .findFirst()
                .orElseThrow();
        assertTrue(stubA.stubScheme());
        assertTrue(stubA.stubAfterPlan());
        assertEquals(1, stubA.coveredCount());

        ImpIpgMonfCoverageAgShRow stubB = result.agShRows().stream()
                .filter(r -> r.agentName().equals("AgB") && r.schemeKey() == 4)
                .findFirst()
                .orElseThrow();
        assertTrue(stubB.stubScheme());
        assertFalse(stubB.stubAfterPlan());
        assertEquals(0, stubB.coveredCount());
        assertEquals(1, stubB.missingCount());
    }

    @Test
    void exactEqualUsesDomainQuantum() {
        assertTrue(ImpIpgLoadMonfCoverageService.exactEqual(
                new BigDecimal("1.00000000"), new BigDecimal("1")));
        // |δ| = ε_q → OK; больше ε_q → DELTA
        assertTrue(ImpIpgLoadMonfCoverageService.exactEqual(
                new BigDecimal("1.00000001"), new BigDecimal("1")));
        assertFalse(ImpIpgLoadMonfCoverageService.exactEqual(
                new BigDecimal("1.00000002"), new BigDecimal("1")));
    }

    @Test
    void nakedAllDoesNotBlockSitePassOnAxisC() {
        ImpIpgMonfCoverageResult triplet = coverageWithFilter(
                "TRIPLET",
                Map.of(212, new BigDecimal("10"), 195, new BigDecimal("3")));
        assertFalse(triplet.rows().get(0).sitePass());
        assertFalse(triplet.rows().get(0).axisCOk());

        ImpIpgMonfCoverageResult all = coverageWithFilter(
                "ALL",
                Map.of(212, new BigDecimal("10"), 195, new BigDecimal("3")));
        assertTrue(all.rows().get(0).sitePass());
        assertFalse(all.rows().get(0).axisCOk());
    }

    @Test
    void customWhitelistSumsOnlyListedParts() {
        Map<Integer, BigDecimal> stc = Map.of(
                212, new BigDecimal("10"),
                195, new BigDecimal("4"),
                201, new BigDecimal("99"));
        BigDecimal parts = ImpIpgLoadMonfCoverageService.sumFilteredParts(
                stc, java.util.Set.of(195, 172, 187));
        assertEquals(0, new BigDecimal("4").compareTo(parts));
    }

    private static ImpIpgMonfCoverageResult coverageWithFilter(
            String filter, Map<Integer, BigDecimal> lm) {
        ImpIpgLoadMonfService monfService = mock(ImpIpgLoadMonfService.class);
        ImpIpgLoadService loadService = mock(ImpIpgLoadService.class);
        IpgUtPlService utPlService = mock(IpgUtPlService.class);
        IpgLeavesService leavesService = mock(IpgLeavesService.class);
        ImpIpgLoadMonfStagingService stagingService = emptyStaging();

        ImpIpgLoadMonf monf = new ImpIpgLoadMonf(
                3, 11, 206, "t", null, "Свод", "Лимит", false, 1, null,
                LocalDateTime.now(), null, filter, "Филиал", null, null);
        when(monfService.get(3)).thenReturn(Optional.of(monf));
        when(loadService.getLoad(11)).thenReturn(Optional.of(
                new ImpIpgLoad(11, 30, "sql_iii", null, null, LocalDateTime.now())));
        when(leavesService.listPns(30)).thenReturn(List.of(
                pn(20, "051-2", "B", "AgA", 2, "Агентская", new BigDecimal("10"))));
        when(utPlService.listUtPlPByPlan(206)).thenReturn(List.of(
                new IpgUtPlP(100, 206, 20, new BigDecimal("10"), null)));
        when(utPlService.sumLmMnByPlan(206)).thenReturn(Map.of(100, lm));

        return new ImpIpgLoadMonfCoverageService(
                monfService, loadService, utPlService, leavesService, stagingService, testResolver()).coverage(3);
    }

    private static MonfStcFilterResolver testResolver() {
        return new MonfStcFilterResolver(
                mock(IpgLdMStcPartService.class),
                mock(MonfStcFilterValidator.class));
    }

    private static ImpIpgLoadMonfStagingService emptyStaging() {
        ImpIpgLoadMonfStagingService staging = mock(ImpIpgLoadMonfStagingService.class);
        when(staging.listShByMonf(3)).thenReturn(List.of());
        when(staging.listRowsByMonf(3)).thenReturn(List.of());
        when(staging.listAggRowsByMonf(3)).thenReturn(List.of());
        return staging;
    }

    private static IpgPn pn(
            int key,
            String code,
            String name,
            String agent,
            int schemeKey,
            String schemeName,
            BigDecimal sm) {
        return new IpgPn(
                key, 30, key, 1, code, name, agent,
                sm, null, null, null, null, null, null, null, schemeKey, schemeName);
    }
}
