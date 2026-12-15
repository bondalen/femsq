package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * PART dual → Σ; foreign code на чужой ipgp → skip.
 */
class MonfStagingPartWriteSelectorTest {

    @Test
    void skipsForeignCodeOnRootIpgp() {
        ImpIpgLoadMonfRow root = root("051-2000863", 100, 13930, 1);
        ImpIpgLoadMonfRow own = cost("051-2000863", 195, 13930, "48.88", 2);
        ImpIpgLoadMonfRow foreign = cost("051-2000961", 195, 13930, "2666.39", 3);
        MonfStagingPartWriteSelector.Result result =
                MonfStagingPartWriteSelector.select(List.of(root, own, foreign));
        assertEquals(1, result.writers().size());
        assertEquals(0, new BigDecimal("48.88")
                .compareTo(result.writers().get(0).iilmrLimYear()));
        assertEquals(1, result.logLines().stream()
                .filter(l -> l.contains("foreign code")).count());
    }

    @Test
    void sumsDualPartSameIpgpStc() {
        ImpIpgLoadMonfRow root = root("051-2002669", 50, 13932, 1);
        ImpIpgLoadMonfRow a = cost("051-2002669", 172, 13932, "3", 10);
        ImpIpgLoadMonfRow b = cost("051-2002669", 172, 13932, "659.71", 20);
        MonfStagingPartWriteSelector.Result result =
                MonfStagingPartWriteSelector.select(List.of(root, a, b));
        assertEquals(1, result.writers().size());
        assertEquals(1, result.duplicateSkipCount());
        assertEquals(0, new BigDecimal("662.71")
                .compareTo(result.writers().get(0).iilmrLimYear()));
    }

    private static ImpIpgLoadMonfRow root(String code, int excelRow, int ipgPn, int key) {
        return new ImpIpgLoadMonfRow(
                key, 3, 1, excelRow, code, "n", new BigDecimal("1"),
                null, null, null, null,
                null, null, null, null, null, null,
                null, null, null, null, null, null,
                1, null, ipgPn, null,
                "ROOT", null, false, null, null, null,
                LocalDateTime.now());
    }

    private static ImpIpgLoadMonfRow cost(
            String code, int stc, int ipgPn, String lim, int excelRow) {
        return new ImpIpgLoadMonfRow(
                excelRow, 3, 1, excelRow, code, "n", new BigDecimal(lim),
                null, null, null, null,
                null, null, null, null, null, null,
                null, null, null, null, null, null,
                1, stc, ipgPn, null,
                "COST", null, false, null, null, null,
                LocalDateTime.now());
    }
}
