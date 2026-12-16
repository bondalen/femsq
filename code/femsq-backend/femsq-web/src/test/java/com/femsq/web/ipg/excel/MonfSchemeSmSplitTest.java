package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты разнесения Sm ∝ lim (§6.11.7) — эталон 2384 / 2669.
 */
class MonfSchemeSmSplitTest {

    @Test
    void allocates2384Proportionally() {
        // donor AD SmTtl=0.281 = Equ 0.28 + Oth 0.001; lim ID 0.280583 + AD 0.000417
        MonfSchemeSmSplit.SmAxis donor = new MonfSchemeSmSplit.SmAxis(
                bd("0.281"), bd("0"), bd("0.28"), bd("0.001"),
                bd("0"), bd("0"), bd("0"));
        LinkedHashMap<Integer, BigDecimal> lim = new LinkedHashMap<>();
        lim.put(1, bd("0.280583"));
        lim.put(2, bd("0.000417"));

        List<MonfSchemeSmSplit.Share> shares = MonfSchemeSmSplit.allocate(donor, lim);
        assertEquals(2, shares.size());
        assertEquals(1, shares.get(0).schemeKey());
        assertEquals(2, shares.get(1).schemeKey());

        BigDecimal sumTtl = shares.get(0).sm().ttl().add(shares.get(1).sm().ttl());
        assertEquals(0, FemsqMoney.roundMln(bd("0.281")).compareTo(FemsqMoney.roundMln(sumTtl)));

        // ID забирает почти всё; AD — остаток ~0.000417
        assertTrue(shares.get(0).sm().ttl().compareTo(shares.get(1).sm().ttl()) > 0);
        assertEquals(0, FemsqMoney.roundMln(bd("0.000417"))
                .compareTo(FemsqMoney.roundMln(shares.get(1).sm().ttl())));
    }

    @Test
    void allocates2669Proportionally() {
        MonfSchemeSmSplit.SmAxis donor = new MonfSchemeSmSplit.SmAxis(
                bd("1738.36"), bd("829.36"), bd("662.71"), bd("246.29"),
                bd("0"), bd("0"), bd("0"));
        Map<Integer, BigDecimal> lim = new LinkedHashMap<>();
        lim.put(1, bd("3"));
        lim.put(2, bd("1735.36"));

        List<MonfSchemeSmSplit.Share> shares = MonfSchemeSmSplit.allocate(donor, lim);
        assertEquals(2, shares.size());
        BigDecimal sumTtl = shares.get(0).sm().ttl().add(shares.get(1).sm().ttl());
        assertEquals(0, FemsqMoney.roundMln(bd("1738.36")).compareTo(FemsqMoney.roundMln(sumTtl)));
        assertEquals(0, FemsqMoney.roundMln(bd("3"))
                .compareTo(FemsqMoney.roundMln(shares.get(0).sm().ttl())));
    }

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }
}
