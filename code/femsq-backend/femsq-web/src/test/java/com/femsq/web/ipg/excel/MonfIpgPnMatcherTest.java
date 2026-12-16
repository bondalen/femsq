package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.IpgPn;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты матча ipgPn с учётом схемы (§6.11.7).
 */
class MonfIpgPnMatcherTest {

    @Test
    void legacyUniqueCollapsesDualSchemes() {
        IpgPn ad = pn(14380, 2, "0.281");
        Map<String, List<IpgPn>> byCode = MonfIpgPnMatcher.indexByCode(List.of(ad));
        List<String> problems = new ArrayList<>();
        MonfIpgPnMatcher.Match m = MonfIpgPnMatcher.match(
                "051-2002384", bd("0.280583"), byCode, "row", problems);
        assertNotNull(m);
        assertEquals(14380, m.pn().ipgpKey());
        assertEquals("код(unique)", m.mode());
    }

    @Test
    void schemeAwareDoesNotCrossMatch() {
        IpgPn ad = pn(14380, 2, "0.281");
        Map<String, List<IpgPn>> byCode = MonfIpgPnMatcher.indexByCode(List.of(ad));
        List<String> problems = new ArrayList<>();
        MonfIpgPnMatcher.Match m = MonfIpgPnMatcher.match(
                "051-2002384", 1, bd("0.280583"), byCode, "row", problems);
        assertNull(m);
        assertTrue(problems.get(0).contains("нет ipgPn схемы"));
    }

    @Test
    void schemeAwareUniqueWithinScheme() {
        IpgPn id = pn(100, 1, "0.280583");
        IpgPn ad = pn(14380, 2, "0.000417");
        Map<String, List<IpgPn>> byCode = MonfIpgPnMatcher.indexByCode(List.of(id, ad));
        List<String> problems = new ArrayList<>();
        MonfIpgPnMatcher.Match mId = MonfIpgPnMatcher.match(
                "051-2002384", 1, bd("0.280583"), byCode, "id", problems);
        MonfIpgPnMatcher.Match mAd = MonfIpgPnMatcher.match(
                "051-2002384", 2, bd("0.000417"), byCode, "ad", problems);
        assertNotNull(mId);
        assertNotNull(mAd);
        assertEquals(100, mId.pn().ipgpKey());
        assertEquals(14380, mAd.pn().ipgpKey());
        assertTrue(problems.isEmpty());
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
