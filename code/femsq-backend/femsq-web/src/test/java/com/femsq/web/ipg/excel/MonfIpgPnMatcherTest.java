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
 * Unit-тесты матча ipgPn: δ=0 only (§6.6.9.13.6 / §6.11.7).
 */
class MonfIpgPnMatcherTest {

    @Test
    void uniqueWithDeltaDoesNotStamp() {
        IpgPn ad = pn(14380, 2, "0.281");
        Map<String, List<IpgPn>> byCode = MonfIpgPnMatcher.indexByCode(List.of(ad));
        List<String> problems = new ArrayList<>();
        MonfIpgPnMatcher.Match m = MonfIpgPnMatcher.match(
                "051-2002384", bd("0.280583"), byCode, "row", problems);
        assertNull(m);
        assertTrue(problems.get(0).contains("сумма не совпала"));
    }

    @Test
    void exactLimMatchesUniqueCandidate() {
        IpgPn ad = pn(14380, 2, "0.281");
        Map<String, List<IpgPn>> byCode = MonfIpgPnMatcher.indexByCode(List.of(ad));
        List<String> problems = new ArrayList<>();
        MonfIpgPnMatcher.Match m = MonfIpgPnMatcher.match(
                "051-2002384", bd("0.281"), byCode, "row", problems);
        assertNotNull(m);
        assertEquals(14380, m.pn().ipgpKey());
        assertEquals("код+SmTtl", m.mode());
        assertTrue(problems.isEmpty());
    }

    @Test
    void schemeAwareDoesNotCrossMatch() {
        IpgPn ad = pn(14380, 2, "0.281");
        Map<String, List<IpgPn>> byCode = MonfIpgPnMatcher.indexByCode(List.of(ad));
        List<String> problems = new ArrayList<>();
        MonfIpgPnMatcher.Match m = MonfIpgPnMatcher.match(
                "051-2002384", 1, bd("0.280583"), byCode, "row", problems);
        assertNull(m);
        assertTrue(problems.get(0).contains("нет пункта этой схемы"));
    }

    @Test
    void schemeAwareExactWithinScheme() {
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

    @Test
    void schemeUniqueWithUlpDeltaDoesNotStamp() {
        // 7235-класс: единственный sh=2, lim Excel ≠ Sm на 2·ε_q
        IpgPn ad = pn(15736, 2, "1301.585", "051-2007235");
        Map<String, List<IpgPn>> byCode = MonfIpgPnMatcher.indexByCode(List.of(ad));
        List<String> problems = new ArrayList<>();
        MonfIpgPnMatcher.Match m = MonfIpgPnMatcher.match(
                "051-2007235", 2, bd("1301.58500002"), byCode, "row", problems);
        assertNull(m);
        assertTrue(problems.get(0).contains("сумма не совпала"));
        MonfIpgPnMatcher.Attempt attempt = MonfIpgPnMatcher.attempt(
                "051-2007235", 2, bd("1301.58500002"), byCode);
        assertNull(attempt.match());
        assertEquals(MonfIpgPnMatcher.MissKind.SM_MISMATCH, attempt.miss().kind());
        assertEquals(15736, attempt.miss().sole().ipgpKey());
    }

    private static IpgPn pn(int key, int sh, String sm) {
        return pn(key, sh, sm, "051-2002384");
    }

    private static IpgPn pn(int key, int sh, String sm, String code) {
        return new IpgPn(
                key, 30, 1, 1813, code, "cst", "ag",
                bd(sm), bd("0"), bd("0"), bd("0"),
                bd("0"), bd("0"), bd("0"), null, sh, "sh");
    }

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }
}
