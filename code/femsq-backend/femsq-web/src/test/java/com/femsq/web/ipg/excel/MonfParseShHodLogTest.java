package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfSh;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Читаемость L1 «Окна схем» Parse (§6.10.6.10).
 */
class MonfParseShHodLogTest {

    @Test
    void overviewAndWindowWithoutParseJargon() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 14, 17, 0);
        ImpIpgLoadMonfSh sh = new ImpIpgLoadMonfSh(10, 3, 1, 1, 39, 128, null, now);
        List<String> overview = MonfParseShHodLog.overviewLines(
                List.of(sh), Map.of(1, "Инвестиционная"));
        assertTrue(overview.get(0).contains("Задано окон: 1"));
        assertTrue(overview.get(1).contains("строки Excel 39–128"));
        String closing = MonfParseShHodLog.windowClosing(16, 0, 74, 0);
        assertTrue(closing.contains("Взято в таблицу: 16"));
        assertTrue(closing.contains("пропущено с нулевым лимитом: 74"));
        assertFalse(closing.contains("main="));
        assertFalse(closing.contains("zeroLim"));
        assertTrue(MonfParseShHodLog.totalsLine(4628, 0, 8062, 0, 39)
                .contains("По всем окнам: в таблицу 4628"));
        assertTrue(MonfParseShHodLog.schemesClosing(4628)
                .contains("Готово · 4628 строк в таблице разбора"));
        assertFalse(MonfParseShHodLog.parseClosing(4628, 0, "3м 53с").contains("staging"));
    }
}
