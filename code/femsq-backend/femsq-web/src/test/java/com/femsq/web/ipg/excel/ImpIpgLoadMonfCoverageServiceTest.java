package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.femsq.database.model.ImpIpgLoad;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgMonfCoverageResult;
import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgUtPlP;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.IpgLeavesService;
import com.femsq.database.service.IpgUtPlService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.11 / §6.11.5 покрытие: MISSING / OK / DELTA + оси T/C / sitePass.
 */
class ImpIpgLoadMonfCoverageServiceTest {

    @Test
    void classifiesMissingOkAndDeltaWithAxes() {
        ImpIpgLoadMonfService monfService = mock(ImpIpgLoadMonfService.class);
        ImpIpgLoadService loadService = mock(ImpIpgLoadService.class);
        IpgUtPlService utPlService = mock(IpgUtPlService.class);
        IpgLeavesService leavesService = mock(IpgLeavesService.class);

        ImpIpgLoadMonf monf = new ImpIpgLoadMonf(
                3, 11, 206, "t", null, "Свод", "Лимит", false, 1, null,
                LocalDateTime.now(), null, "TRIPLET", "Филиал");
        when(monfService.get(3)).thenReturn(Optional.of(monf));
        when(loadService.getLoad(11)).thenReturn(Optional.of(
                new ImpIpgLoad(11, 30, "sql_iii", null, null, LocalDateTime.now())));
        when(leavesService.listPns(30)).thenReturn(List.of(
                pn(10, "051-1", "A", BigDecimal.TEN),
                pn(20, "051-2", "B", new BigDecimal("5.0")),
                pn(30, "051-3", "C", new BigDecimal("1.0"))));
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
                monfService, loadService, utPlService, leavesService);
        ImpIpgMonfCoverageResult result = svc.coverage(3);

        assertEquals(3, result.rowCount());
        assertEquals(1, result.missingCount());
        assertEquals(2, result.coveredCount());
        assertEquals(1, result.okCount());
        assertEquals(1, result.deltaCount());
        assertEquals(ImpIpgLoadMonfCoverageService.STATUS_MISSING, result.rows().get(0).status());
        assertFalse(result.rows().get(0).sitePass());
        assertNull(result.rows().get(0).axisTOk());

        assertEquals(ImpIpgLoadMonfCoverageService.STATUS_OK, result.rows().get(1).status());
        assertTrue(result.rows().get(1).axisTOk());
        assertTrue(result.rows().get(1).axisCOk());
        assertTrue(result.rows().get(1).sitePass());

        assertEquals(ImpIpgLoadMonfCoverageService.STATUS_DELTA, result.rows().get(2).status());
        assertEquals(101, result.rows().get(2).iuplpKey());
        assertTrue(result.rows().get(2).axisTOk());
        assertFalse(result.rows().get(2).axisCOk());
        assertFalse(result.rows().get(2).sitePass());
        assertEquals(1, result.sitePassCount());
    }

    @Test
    void exactEqualUsesDomainQuantum() {
        assertTrue(ImpIpgLoadMonfCoverageService.exactEqual(
                new BigDecimal("1.00000000"), new BigDecimal("1")));
        assertFalse(ImpIpgLoadMonfCoverageService.exactEqual(
                new BigDecimal("1.00000001"), new BigDecimal("1")));
    }

    private static IpgPn pn(int key, String code, String name, BigDecimal sm) {
        return new IpgPn(
                key, 30, key, 1, code, name, "ag",
                sm, null, null, null, null, null, null, null, 4, "Агентская");
    }
}
