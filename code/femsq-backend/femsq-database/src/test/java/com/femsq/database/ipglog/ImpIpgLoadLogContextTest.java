package com.femsq.database.ipglog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Тесты сборки HTML лога загрузки ИП (§3.5.4).
 */
class ImpIpgLoadLogContextTest {

    @Test
    void buildsNestedDetailsWithAuditLogClasses() {
        ImpIpgLoadLogContext ctx = new ImpIpgLoadLogContext(8);
        String root = ctx.beginSpan(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.LOAD,
                ImpIpgLoadLogCodes.IPG_LOAD_START, "Загрузка");
        String apply = ctx.beginSpan(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.APPLY,
                ImpIpgLoadLogCodes.APPLY_START, "Применение");
        ctx.append(ImpIpgLoadLogLevel.ERROR, ImpIpgLoadLogScope.APPLY,
                ImpIpgLoadLogCodes.APPLY_ROW_ERR, "ошибка");
        ctx.endSpan(apply, ImpIpgLoadLogLevel.WARNING, ImpIpgLoadLogScope.APPLY,
                ImpIpgLoadLogCodes.APPLY_END, "конец");
        ctx.endSpan(root, ImpIpgLoadLogLevel.WARNING, ImpIpgLoadLogScope.LOAD,
                ImpIpgLoadLogCodes.IPG_LOAD_END, "итог");

        String html = ctx.buildHtmlLog();

        assertTrue(html.startsWith("<div class=\"femsq-auditlog\">"));
        assertTrue(html.contains("<details open"));
        assertTrue(html.contains("lvl-error"));
        assertTrue(html.contains("badge-start"));
        assertTrue(ctx.hasErrors());
        assertEquals(2, html.split("<details", -1).length - 1);
    }

    @Test
    void cumulativeMergeKeepsPreviousBody() {
        ImpIpgLoadLogContext first = new ImpIpgLoadLogContext(1);
        first.append(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.LOAD, "X", "первая операция");
        String html1 = first.buildHtmlLog();

        ImpIpgLoadLogContext second = new ImpIpgLoadLogContext(1);
        second.append(ImpIpgLoadLogLevel.SUCCESS, ImpIpgLoadLogScope.LOAD, "Y", "вторая операция");
        String merged = second.buildHtmlLog(html1);

        assertTrue(merged.contains("первая операция"));
        assertTrue(merged.contains("вторая операция"));
        assertEquals(1, merged.split("<style>", -1).length - 1);
        assertEquals(1, merged.split("class=\"femsq-auditlog\"", -1).length - 1);
    }

    @Test
    void unknownPreviousHtmlIsIgnored() {
        ImpIpgLoadLogContext ctx = new ImpIpgLoadLogContext(1);
        ctx.append(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.LOAD, "X", "новое");

        String html = ctx.buildHtmlLog("<p>legacy</p>");

        assertFalse(html.contains("legacy"));
        assertTrue(html.contains("новое"));
    }

    @Test
    void escapesHtmlSpecialChars() {
        assertEquals("a &lt;b&gt; &amp; c", ImpIpgLoadLogContext.esc("a <b> & c"));
    }

    @Test
    void monfScopesRenderWithClosingMonfError() {
        ImpIpgLoadLogContext ctx = new ImpIpgLoadLogContext(2);
        String root = ctx.beginSpan(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.LOAD,
                ImpIpgLoadLogCodes.MONF_START, "Monf parse");
        String prep = ctx.beginSpan(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.PROGPREP,
                ImpIpgLoadLogCodes.PROGPREP_START, "ProgPrep");
        ctx.append(ImpIpgLoadLogLevel.WARNING, ImpIpgLoadLogScope.PROGPREP,
                ImpIpgLoadLogCodes.PROGPREP_STATS, "H blocked=1");
        ctx.endSpan(prep, ImpIpgLoadLogLevel.WARNING, ImpIpgLoadLogScope.PROGPREP,
                ImpIpgLoadLogCodes.PROGPREP_END, "конец");
        ctx.endSpan(root, ImpIpgLoadLogLevel.ERROR, ImpIpgLoadLogScope.LOAD,
                ImpIpgLoadLogCodes.MONF_ERROR, "сбой");

        String html = ctx.buildHtmlLog();

        assertTrue(html.contains("Monf parse"));
        assertTrue(html.contains("ProgPrep"));
        assertTrue(html.contains("lvl-warning"));
        assertTrue(html.contains("lvl-error"));
        assertTrue(ctx.hasErrors());
    }

    /** A3 §6.10.6.6: L0 summary — старт; closing L0/L1 — конец + t=. */
    @Test
    void rendersTimestampsOnL0StartAndAllClosings() {
        ImpIpgLoadLogContext ctx = new ImpIpgLoadLogContext(3);
        String root = ctx.beginSpan(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.LOAD,
                ImpIpgLoadLogCodes.MONF_START, "1. Разбор · smoke");
        String nested = ctx.beginSpan(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.FILE,
                ImpIpgLoadLogCodes.WORKBOOK_OPEN, "Файл");
        ctx.append(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.FILE, "FILE_OK", "путь ok");
        ctx.endSpan(nested, ImpIpgLoadLogLevel.SUCCESS, ImpIpgLoadLogScope.FILE,
                ImpIpgLoadLogCodes.MONF_END, "Файл найден");
        ctx.endSpan(root, ImpIpgLoadLogLevel.SUCCESS, ImpIpgLoadLogScope.LOAD,
                ImpIpgLoadLogCodes.MONF_END, "Разбор завершён · staging 10");

        String html = ctx.buildHtmlLog();
        Pattern ts = Pattern.compile("\\d{2}\\.\\d{2}\\.\\d{4} \\d{2}:\\d{2}:\\d{2}");
        assertTrue(html.contains("femsq-log-ts"));
        assertTrue(ts.matcher(html).find(), "ожидалась метка dd.MM.yyyy HH:mm:ss");
        assertTrue(html.contains("t="));
        // L0 summary содержит дату старта рядом с заголовком
        assertTrue(html.contains("1. Разбор · smoke · <span class=\"femsq-log-ts\">"));
        // L1 summary без даты старта, со структурным номером
        assertTrue(html.contains("1.1 · Файл</summary>"));
        assertFalse(html.contains("Файл · <span class=\"femsq-log-ts\">"),
                "L1 summary не должен содержать дату старта");
        assertTrue(html.contains("Файл найден · <span class=\"femsq-log-ts\">"));
        assertTrue(html.contains("Разбор завершён · staging 10 · <span class=\"femsq-log-ts\">"));
    }

    @Test
    void nestedSpansGetStructuralNumbersFromL0Title() {
        ImpIpgLoadLogContext ctx = new ImpIpgLoadLogContext(4);
        String root = ctx.beginSpan(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.LOAD,
                ImpIpgLoadLogCodes.MONF_START, "2. Подготовка · smoke");
        String l1 = ctx.beginSpan(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.PROGPREP,
                ImpIpgLoadLogCodes.PROGPREP_START, "До сопоставления с пунктами ИП");
        String l2 = ctx.beginSpan(ImpIpgLoadLogLevel.INFO, ImpIpgLoadLogScope.PROGPREP,
                ImpIpgLoadLogCodes.PROGPREP_START, "Проверка блоков строек");
        ctx.endSpan(l2, ImpIpgLoadLogLevel.SUCCESS, ImpIpgLoadLogScope.PROGPREP,
                ImpIpgLoadLogCodes.PROGPREP_END, "проверено");
        ctx.endSpan(l1, ImpIpgLoadLogLevel.SUCCESS, ImpIpgLoadLogScope.PROGPREP,
                ImpIpgLoadLogCodes.PROGPREP_END, "до пунктов");
        ctx.endSpan(root, ImpIpgLoadLogLevel.SUCCESS, ImpIpgLoadLogScope.LOAD,
                ImpIpgLoadLogCodes.MONF_END, "итог");

        assertEquals("2", ctx.spanNumber(root));
        assertEquals("2.1", ctx.spanNumber(l1));
        assertEquals("2.1.1", ctx.spanNumber(l2));
        String html = ctx.buildHtmlLog();
        assertTrue(html.contains("2.1 · До сопоставления с пунктами ИП"));
        assertTrue(html.contains("2.1.1 · Проверка блоков строек"));
        assertTrue(html.contains("2. Подготовка · smoke"));
        assertFalse(html.contains("2 · 2. Подготовка"));
    }

    @Test
    void ensureStructuralNumbersIsIdempotentOnPreservedStage() {
        String raw = "<details open style=\"padding-left:0px\">"
                + "<summary class=\"summary lvl-info phase-start\">"
                + "<span class=\"badge badge-start\">+</span>1. Разбор · smoke · "
                + "<span class=\"femsq-log-ts\">21.12.2026 13:24:04</span></summary>"
                + "<details style=\"padding-left:16px\">"
                + "<summary class=\"summary lvl-info \"><span class=\"badge badge-info\">СОБЫТИЕ</span>Файл</summary>"
                + "<div class=\"row lvl-info\">путь</div></details></details>";
        String once = ImpIpgLoadLogContext.ensureStructuralNumbers(raw);
        String twice = ImpIpgLoadLogContext.ensureStructuralNumbers(once);
        assertTrue(once.contains("1.1 · Файл"));
        assertEquals(once, twice);
    }

    @Test
    void formatElapsedMatchesParseStyle() {
        Instant t0 = Instant.parse("2026-12-14T11:00:00Z");
        assertEquals("0с", ImpIpgLoadLogContext.formatElapsed(t0, t0));
        assertEquals("12с", ImpIpgLoadLogContext.formatElapsed(t0, t0.plusSeconds(12)));
        assertEquals("3м 47с", ImpIpgLoadLogContext.formatElapsed(t0, t0.plusSeconds(3 * 60 + 47)));
        assertEquals("1ч 2м", ImpIpgLoadLogContext.formatElapsed(t0, t0.plusSeconds(3600 + 2 * 60)));
    }
}
