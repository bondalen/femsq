package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Сводки AggRow для «Ход» (§6.6.9.10).
 */
class MonfAggCostLogStatsTest {

    @Test
    void countsManualMatchSoftHole() {
        List<ImpIpgLoadMonfAggRowInsert> rows = List.of(
                row(9, 172, MonfAggCostStamp.GRID_MATCH, ImpIpgLoadMonfAggRowInsert.STC_AUTO),
                row(10, 187, MonfAggCostStamp.GRID_SHALLOWER, ImpIpgLoadMonfAggRowInsert.STC_MANUAL),
                row(11, 195, MonfAggCostStamp.GRID_DUP, ImpIpgLoadMonfAggRowInsert.STC_AUTO),
                row(-1, 212, MonfAggCostStamp.GRID_HOLE, ImpIpgLoadMonfAggRowInsert.STC_AUTO));

        MonfAggCostLogStats stats = MonfAggCostLogStats.from(rows);

        assertEquals(3, stats.inAgg());
        assertEquals(3, stats.stamped());
        assertEquals(1, stats.manual());
        assertEquals(1, stats.match());
        assertEquals(1, stats.soft());
        assertEquals(1, stats.dup());
        assertEquals(1, stats.hole());
        assertTrue(stats.stampedLine(0, 0).contains("manual=1"));
        assertTrue(stats.gridLine().contains("HOLE=1"));
        assertTrue(stats.stampedLineRu(0, 0).contains("ручной выбор оператора: 1"));
        assertTrue(stats.stampedLineRu(0, 0).contains("сопоставлено с фильтром: 3"));
        assertTrue(stats.gridLineRu().contains("дыры: 1"));
        assertTrue(stats.gridLineRu().contains("совпало: 1"));
        assertTrue(stats.gridLineRu().contains("без привязки к статье:"));
    }

    private static ImpIpgLoadMonfAggRowInsert row(
            int excelRow, int stcKey, String grid, String source) {
        return new ImpIpgLoadMonfAggRowInsert(
                3,
                1,
                excelRow,
                "n" + excelRow,
                null,
                BigDecimal.ONE,
                stcKey,
                MonfAggCostStamp.NAME_OK,
                grid,
                source,
                stcKey);
    }
}
