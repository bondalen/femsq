package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.femsq.database.model.IpgPn;
import com.femsq.database.service.IpgLeavesService;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Ensure create sh=1 при доноре АД — эталон 2384 (§6.11.7 spike).
 */
class MonfSchemeSplitEnsureTest {

    @Test
    void createsMissingIdSchemeFor2384() {
        IpgPn donor = new IpgPn(
                14380, 30, 1, 1813, "051-2002384", "cst", "ag",
                bd("0.281"), bd("0"), bd("0.28"), bd("0.001"),
                bd("0"), bd("0"), bd("0"), null, 2, "АД");
        IpgPn created = new IpgPn(
                99999, 30, null, 1813, "051-2002384", "cst", "ag",
                bd("0.280583"), bd("0"), bd("0.28"), bd("0.000583"),
                bd("0"), bd("0"), bd("0"), null, 1, "ИД");

        IpgLeavesService leaves = mock(IpgLeavesService.class);
        when(leaves.listStPn(14380)).thenReturn(List.of());
        when(leaves.createPn(
                eq(30), eq(1), eq(1813), eq(1),
                any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(created);
        when(leaves.updatePn(
                eq(14380), any(), anyInt(), eq(2),
                any(), any(), any(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> new IpgPn(
                        14380, 30, 1, 1813, "051-2002384", "cst", "ag",
                        inv.getArgument(4), inv.getArgument(5), inv.getArgument(6),
                        inv.getArgument(7), inv.getArgument(8), inv.getArgument(9),
                        inv.getArgument(10), null, 2, "АД"));

        Map<String, List<IpgPn>> byCode = new HashMap<>();
        byCode.put("051-2002384", new ArrayList<>(List.of(donor)));
        Map<Integer, Integer> monfSh = Map.of(10, 1, 11, 2);

        List<MonfSchemeSplitEnsure.RootWindow> windows = List.of(
                new MonfSchemeSplitEnsure.RootWindow(
                        "051-2002384", 1813, 1, bd("0.280583")),
                new MonfSchemeSplitEnsure.RootWindow(
                        "051-2002384", 1813, 2, bd("0.000417")));

        MonfSchemeSplitEnsure.Result result = MonfSchemeSplitEnsure.ensure(
                30, windows, monfSh, byCode, leaves);

        assertEquals(1, result.created());
        assertEquals(1, result.updated());
        assertEquals(1, result.codesTouched());
        assertEquals(2, byCode.get("051-2002384").size());

        ArgumentCaptor<BigDecimal> ttlCap = ArgumentCaptor.forClass(BigDecimal.class);
        verify(leaves).createPn(
                eq(30), eq(1), eq(1813), eq(1),
                ttlCap.capture(), any(), any(), any(), any(), any(), any(), any());
        assertEquals(0, FemsqMoney.roundMln(bd("0.280583"))
                .compareTo(FemsqMoney.roundMln(ttlCap.getValue())));

        ArgumentCaptor<BigDecimal> adTtl = ArgumentCaptor.forClass(BigDecimal.class);
        verify(leaves).updatePn(
                eq(14380), any(), anyInt(), eq(2),
                adTtl.capture(), any(), any(), any(), any(), any(), any(), any());
        assertEquals(0, FemsqMoney.roundMln(bd("0.000417"))
                .compareTo(FemsqMoney.roundMln(adTtl.getValue())));
        assertTrue(result.logLines().stream().anyMatch(l -> l.contains("split create")));
    }

    @Test
    void pickDonorPrefersStub() {
        IpgPn stub = pn(1, 4, "1");
        IpgPn ad = pn(2, 2, "1");
        assertEquals(1, MonfSchemeSplitEnsure.pickDonor(List.of(ad, stub), java.util.Set.of(1, 2))
                .ipgpKey());
    }

    private static IpgPn pn(int key, int sh, String sm) {
        return new IpgPn(
                key, 30, 1, 1813, "051-2002384", "cst", "ag",
                bd(sm), bd("0"), bd("0"), bd("0"),
                bd("0"), bd("0"), bd("0"), null, sh, "sh");
    }

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }
}
