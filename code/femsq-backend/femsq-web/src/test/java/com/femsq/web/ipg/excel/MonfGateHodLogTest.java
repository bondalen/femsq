package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.model.ImpIpgLoadMonfAgg;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Читаемость L2 «Проверка исходных данных» (§6.10.6 Gate).
 */
class MonfGateHodLogTest {

    @Test
    void emitUsesRussianLabelsWithoutGateJargon() {
        ImpIpgLoadLogContext ctx = new ImpIpgLoadLogContext(3);
        LocalDateTime now = LocalDateTime.of(2026, 12, 14, 15, 0);
        ImpIpgLoadMonfSh sh = new ImpIpgLoadMonfSh(1, 3, 10, 1, 39, 128, null, now);
        ImpIpgLoadMonfAgg agg = new ImpIpgLoadMonfAgg(1, 3, null, 1, 9, 37, null, now);

        MonfGateHodLog.emit(ctx, new MonfGateHodLog.Input(
                List.of(sh),
                List.of(agg),
                MonfStcFilterProfile.triplet(),
                151,
                151,
                4590,
                4590,
                Map.of(10, "Инвестиционная")));

        String html = ctx.buildHtmlLog();
        assertTrue(html.contains(MonfGateHodLog.TITLE));
        assertTrue(html.contains("Окна схем: 1"));
        assertTrue(html.contains("Инвестиционная · строки Excel 39–128"));
        assertTrue(html.contains("Окна агрегации по структуре затрат: 1"));
        assertTrue(html.contains("в целом по агенту · строки Excel 9–37"));
        assertTrue(html.contains("Фильтр статей структуры затрат: Тройка (195+172+187)"));
        assertTrue(html.contains("Справочник имён структуры затрат: 151 · все однозначны"));
        assertTrue(html.contains("Таблица разбора: 4590 строк после «Разобрать»"));
        assertTrue(html.contains("роли строк ещё не проставлены: стройка и статья"));
        assertFalse(html.contains("(PART)"));
        assertFalse(html.contains("ROOT/COST"));
        assertTrue(html.contains("Готово · 4590 строк · схем 1 · окна агрегации: 1"));
        assertFalse(html.contains("Gate"));
        assertFalse(html.contains("filter="));
        assertFalse(html.contains("TRIPLET"));
        assertFalse(html.contains("Cost-пул"));
        assertFalse(html.contains("fSh"));
        assertFalse(html.contains("AGG #"));
    }

    @Test
    void closingAndFilterLabels() {
        assertEquals(
                "Готово · 10 строк · схем 2 · окна агрегации: 1",
                MonfGateHodLog.closing(10, 2, 1));
        assertEquals("Тройка (195+172+187)", MonfGateHodLog.filterLabelRu(MonfStcFilterProfile.triplet()));
        assertEquals("без ограничения (все статьи)", MonfGateHodLog.filterLabelRu(MonfStcFilterProfile.all()));
    }
}
