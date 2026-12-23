package com.femsq.database.ipglog;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Контекст структурированного лога загрузки годовой ИП (C2 §3.5.4).
 *
 * <p>Тонкая копия модели {@code AuditExecutionContext} (femsq-web) без зависимости от web-модуля:
 * записи → дерево span-ов → HTML с {@code <details>}/{@code <summary>} и классами
 * {@code .femsq-auditlog} / {@code lvl-*} / {@code badge}, совместимыми с frontend
 * {@code audit-log.css} / {@code audit-log-surface}.
 *
 * <p>Не потокобезопасен: один контекст — одна операция (parse / reconcile / apply).
 * Накопительный лог по сессии получается слиянием через {@link #buildHtmlLog(String)}.
 *
 * <p>Метки времени (C2 §6.10.6.6 / A3): L0 summary — старт; closing любого span —
 * конец + {@code t=} (стена begin→end). ZoneId — системный JVM.
 */
public class ImpIpgLoadLogContext {

    /** Отступ вложенности (px на уровень) — как в «Ходе ревизии». */
    private static final int INDENT_STEP_PX = 16;

    /** Предохранитель размера накопленного HTML тела (символов). */
    static final int MAX_PREVIOUS_BODY_CHARS = 1_000_000;

    /** Формат меток в «Ход» (локальная TZ JVM). */
    private static final DateTimeFormatter LOG_TS =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.systemDefault());

    private static final String ROOT_OPEN = "<div class=\"femsq-auditlog\">";
    private static final String ROOT_CLOSE = "</div>";

    /** Минимальный набор стилей (цвета/плотность — во frontend {@code audit-log.css}). */
    static final String STYLE_BLOCK = """
            <style>
              .femsq-auditlog details {
                margin: 0;
                border-left: 1px solid rgba(120, 139, 166, 0.35);
                margin-left: 1px;
              }
              .femsq-auditlog summary { list-style: none; }
              .femsq-auditlog summary::-webkit-details-marker { display: none; }
              .femsq-auditlog summary::marker { content: ""; }
              .femsq-auditlog .row { margin: 0; padding: 0 4px; line-height: 1.15; }
              .femsq-auditlog .summary { padding: 0 4px; border-radius: 4px; cursor: pointer; user-select: none; line-height: 1.15; }
              .femsq-auditlog p, .femsq-auditlog P { margin: 0; padding: 0; line-height: 1.15; }
              .femsq-auditlog .badge { display: inline-block; font-size: 10px; line-height: 12px; padding: 0 4px; border-radius: 999px; margin-right: 4px; vertical-align: baseline; }
              .femsq-auditlog details > summary .badge-start {
                font-size: 0;
                min-width: 1.1em;
                text-align: center;
              }
              .femsq-auditlog details > summary .badge-start::before {
                content: "+";
                font-size: 10px;
                line-height: 12px;
              }
              .femsq-auditlog details[open] > summary .badge-start::before {
                content: "\u2212";
              }
              .femsq-auditlog .phase-start { font-weight: 650; }
              .femsq-auditlog .phase-end { font-weight: 650; opacity: 0.95; }
              .femsq-auditlog .femsq-log-ts {
                opacity: 0.75;
                font-weight: 500;
                white-space: nowrap;
              }
              .femsq-auditlog .femsq-log-dots::after {
                content: "";
                display: inline-block;
                min-width: 1.2em;
                text-align: left;
                animation: femsq-log-dots 1.2s steps(4, end) infinite;
              }
              @keyframes femsq-log-dots {
                0% { content: ""; }
                25% { content: "."; }
                50% { content: ".."; }
                75% { content: "..."; }
                100% { content: ""; }
              }
            </style>
            """;

    private static final String HTML_PREFIX = ROOT_OPEN + STYLE_BLOCK;

    /** Номер L0 в заголовке: {@code 2. Подготовка}. */
    private static final Pattern L0_NUMBER = Pattern.compile("^(\\d+)\\.\\s");

    /** Уже проставленный вложенный номер: {@code 2.1.7 · }. */
    private static final Pattern NESTED_NUMBER = Pattern.compile("^\\d+(?:\\.\\d+)+\\s·\\s");

    private static final String ROOT_PARENT = "";

    private final long loadKey;
    private final List<ImpIpgLoadLogEntry> entries = new ArrayList<>();
    private final AtomicLong spanSeq = new AtomicLong(0);
    private final List<String> spanStack = new ArrayList<>();
    private final Map<String, Integer> spanSiblingSeq = new HashMap<>();
    private final Map<String, String> spanNumbers = new HashMap<>();

    /**
     * @param loadKey ключ сессии {@code impIpgLoad} (для диагностики)
     */
    public ImpIpgLoadLogContext(long loadKey) {
        this.loadKey = loadKey;
    }

    public long getLoadKey() {
        return loadKey;
    }

    /** Записи в хронологическом порядке (только чтение). */
    public List<ImpIpgLoadLogEntry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    /** {@code true}, если есть хотя бы одна запись уровня ERROR. */
    public boolean hasErrors() {
        return entries.stream().anyMatch(e -> e.level() == ImpIpgLoadLogLevel.ERROR);
    }

    /** Экранирует текст для вставки в HTML-сообщение. */
    public static String esc(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Добавляет листовую запись в текущий span (или в корень).
     */
    public void append(
            ImpIpgLoadLogLevel level,
            ImpIpgLoadLogScope scope,
            String code,
            String messageHtml,
            Map<String, String> meta) {
        entries.add(new ImpIpgLoadLogEntry(
                Instant.now(), level, scope, null, currentSpanId(), code, messageHtml, meta));
    }

    /** Краткая форма {@link #append} без метаданных. */
    public void append(
            ImpIpgLoadLogLevel level, ImpIpgLoadLogScope scope, String code, String messageHtml) {
        append(level, scope, code, messageHtml, null);
    }

    /**
     * Обновляет (или создаёт) единственную «живую» строку хода в текущем span.
     *
     * <p>Используется для heartbeat UI: не засоряет лог, а перезаписывает предыдущий
     * {@code PARSE_PROGRESS} / указанный код в том же parent-span.
     */
    public void upsertProgress(
            ImpIpgLoadLogLevel level, ImpIpgLoadLogScope scope, String code, String messageHtml) {
        String parent = currentSpanId();
        for (int i = entries.size() - 1; i >= 0; i--) {
            ImpIpgLoadLogEntry e = entries.get(i);
            if (e.spanId() != null) {
                continue;
            }
            if (code.equals(e.code())
                    && java.util.Objects.equals(parent, e.parentSpanId())) {
                entries.set(
                        i,
                        new ImpIpgLoadLogEntry(
                                Instant.now(),
                                level,
                                scope,
                                null,
                                parent,
                                code,
                                messageHtml,
                                null));
                return;
            }
        }
        append(level, scope, code, messageHtml, null);
    }

    /**
     * Удаляет «живую» строку хода текущего span (после закрытия фазы чтения/записи).
     */
    public void clearProgress(String code) {
        String parent = currentSpanId();
        for (int i = entries.size() - 1; i >= 0; i--) {
            ImpIpgLoadLogEntry e = entries.get(i);
            if (e.spanId() != null) {
                continue;
            }
            if (code.equals(e.code())
                    && java.util.Objects.equals(parent, e.parentSpanId())) {
                entries.remove(i);
                return;
            }
        }
    }

    /**
     * Открывает вложенный блок и делает его текущим.
     *
     * @return идентификатор span-а для {@link #endSpan}
     */
    public String beginSpan(
            ImpIpgLoadLogLevel level,
            ImpIpgLoadLogScope scope,
            String code,
            String messageHtml,
            Map<String, String> meta) {
        String spanId = "s" + spanSeq.incrementAndGet();
        String parent = currentSpanId();
        assignSpanNumber(spanId, parent, messageHtml);
        entries.add(new ImpIpgLoadLogEntry(
                Instant.now(), level, scope, spanId, parent, code, messageHtml, meta));
        spanStack.add(spanId);
        return spanId;
    }

    /**
     * Структурный номер span-а ({@code 2}, {@code 2.1.7}) для ссылок из «Проблемы».
     *
     * @param spanId идентификатор {@link #beginSpan}
     * @return номер или {@code null}, если span неизвестен
     */
    public String spanNumber(String spanId) {
        if (spanId == null || spanId.isBlank()) {
            return null;
        }
        return spanNumbers.get(spanId);
    }

    /** Краткая форма {@link #beginSpan} без метаданных. */
    public String beginSpan(
            ImpIpgLoadLogLevel level, ImpIpgLoadLogScope scope, String code, String messageHtml) {
        return beginSpan(level, scope, code, messageHtml, null);
    }

    /**
     * Закрывает блок: добавляет закрывающую строку (код {@code *_END}/{@code *_CLOSE}) внутрь него.
     * При {@code spanId == null} ведёт себя как {@link #append}.
     */
    public void endSpan(
            String spanId,
            ImpIpgLoadLogLevel level,
            ImpIpgLoadLogScope scope,
            String code,
            String messageHtml,
            Map<String, String> meta) {
        if (spanId == null) {
            append(level, scope, code, messageHtml, meta);
            return;
        }
        entries.add(new ImpIpgLoadLogEntry(
                Instant.now(), level, scope, null, spanId, code, messageHtml, meta));
        popSpan(spanId);
    }

    /** Краткая форма {@link #endSpan} без метаданных. */
    public void endSpan(
            String spanId,
            ImpIpgLoadLogLevel level,
            ImpIpgLoadLogScope scope,
            String code,
            String messageHtml) {
        endSpan(spanId, level, scope, code, messageHtml, null);
    }

    private String currentSpanId() {
        return spanStack.isEmpty() ? null : spanStack.get(spanStack.size() - 1);
    }

    private void popSpan(String expected) {
        for (int i = spanStack.size() - 1; i >= 0; i--) {
            if (expected.equals(spanStack.get(i))) {
                spanStack.remove(i);
                return;
            }
        }
    }

    /**
     * HTML только этой операции (прямой хронологический порядок).
     */
    public String buildHtmlLog() {
        return buildHtmlLog(null);
    }

    /**
     * Накопительный HTML: тело ранее сохранённого лога сессии + записи текущей операции.
     *
     * @param previousHtml {@code iilResults} из БД или null
     */
    public String buildHtmlLog(String previousHtml) {
        String previousBody = extractBody(previousHtml);
        StringBuilder sb = new StringBuilder(HTML_PREFIX);
        if (previousBody.length() > MAX_PREVIOUS_BODY_CHARS) {
            sb.append("<div class=\"row lvl-warning\">")
                    .append("Ранее накопленный лог усечён (превышен предел размера)</div>");
        } else {
            sb.append(previousBody);
        }
        sb.append(renderBody()).append(ROOT_CLOSE);
        return sb.toString();
    }

    /**
     * Извлекает тело ранее собранного лога (после {@code </style>} и до закрывающего {@code </div>}).
     * Устойчиво к изменению набора стилей между версиями.
     */
    static String extractBody(String html) {
        if (html == null || html.isBlank() || !html.startsWith(ROOT_OPEN) || !html.endsWith(ROOT_CLOSE)) {
            return "";
        }
        int styleEnd = html.indexOf("</style>");
        if (styleEnd < 0) {
            return "";
        }
        int start = styleEnd + "</style>".length();
        while (start < html.length() && (html.charAt(start) == '\n' || html.charAt(start) == '\r')) {
            start++;
        }
        int end = html.length() - ROOT_CLOSE.length();
        return start >= end ? "" : html.substring(start, end);
    }

    /**
     * Публичный доступ к {@link #extractBody} для сборки каркаса этапов Monf (femsq-web).
     */
    public static String extractLogBody(String html) {
        return extractBody(html);
    }

    /**
     * Оборачивает уже собранное тело (фрагменты {@code <details>}) в корневой HTML лога.
     */
    public static String wrapBody(String body) {
        StringBuilder sb = new StringBuilder(HTML_PREFIX);
        if (body != null && !body.isBlank()) {
            sb.append(body);
        }
        sb.append(ROOT_CLOSE);
        return sb.toString();
    }

    /**
     * HTML текущей операции с произвольным телом-префиксом (уже извлечённые {@code <details>}).
     */
    public String buildHtmlLogPrependingBody(String bodyPrefix) {
        StringBuilder sb = new StringBuilder(HTML_PREFIX);
        if (bodyPrefix != null && !bodyPrefix.isBlank()) {
            if (bodyPrefix.length() > MAX_PREVIOUS_BODY_CHARS) {
                sb.append("<div class=\"row lvl-warning\">")
                        .append("Ранее накопленный лог усечён (превышен предел размера)</div>");
            } else {
                sb.append(bodyPrefix);
            }
        }
        sb.append(renderBody()).append(ROOT_CLOSE);
        return sb.toString();
    }

    /**
     * HTML только текущей операции (без обёртки и без previous) — для heartbeat «Ход».
     */
    public String renderOperationBody() {
        return renderBody();
    }

    private String renderBody() {
        Map<String, SpanNode> spans = new HashMap<>();
        for (ImpIpgLoadLogEntry entry : entries) {
            if (entry.spanId() != null && !entry.spanId().isBlank()) {
                spans.put(entry.spanId(), new SpanNode(entry));
            }
        }
        RootNode root = new RootNode();
        for (ImpIpgLoadLogEntry entry : entries) {
            if (entry.spanId() != null && !entry.spanId().isBlank()) {
                attach(root, spans, entry.parentSpanId(), spans.get(entry.spanId()));
            } else {
                attach(root, spans, entry.parentSpanId(), new LeafNode(entry));
            }
        }
        for (Node child : root.children) {
            if (child instanceof SpanNode s) {
                s.computeAggLevels();
            }
        }
        StringBuilder sb = new StringBuilder();
        for (Node child : root.children) {
            sb.append(render(child, 0));
        }
        return sb.toString();
    }

    private static void attach(RootNode root, Map<String, SpanNode> spans, String parentSpanId, Node node) {
        if (node == null) {
            return;
        }
        SpanNode parent = (parentSpanId == null || parentSpanId.isBlank()) ? null : spans.get(parentSpanId);
        if (parent == null) {
            root.children.add(node);
        } else {
            parent.children.add(node);
        }
    }

    private String render(Node node, int depth) {
        return render(node, depth, null);
    }

    private String render(Node node, int depth, SpanNode parent) {
        int indentPx = Math.max(0, depth) * INDENT_STEP_PX;
        if (node instanceof LeafNode leaf) {
            ImpIpgLoadLogEntry e = leaf.entry;
            String message = nullToEmpty(e.messageHtml());
            if (isClosingLine(e) && parent != null) {
                message = appendEndStamp(message, parent.anchor.timestamp(), e.timestamp());
            }
            return "<div class=\"row " + levelClass(e.level()) + "\" style=\"padding-left:" + indentPx + "px\">"
                    + message + "</div>";
        }
        SpanNode span = (SpanNode) node;
        ImpIpgLoadLogEntry anchor = span.anchor;
        boolean open = isOpenByDefault(anchor) || span.containsWarningOrError;
        String title = nullToEmpty(anchor.messageHtml()).trim();
        title = prefixNestedNumber(title, spanNumbers.get(anchor.spanId()));
        // A3: старт только на L0 (scope LOAD); L1+ — без даты в summary.
        if (isL0Span(anchor)) {
            title = appendTsMark(title, anchor.timestamp());
        }
        String summary = phaseBadge(anchor) + title;
        String summaryClass = "summary " + levelClass(anchor.level()) + " " + phaseClass(anchor);
        StringBuilder sb = new StringBuilder("<details");
        if (open) {
            sb.append(" open");
        }
        sb.append(" style=\"padding-left:").append(indentPx).append("px\">");
        sb.append("<summary class=\"").append(summaryClass).append("\">").append(summary).append("</summary>");
        for (Node child : span.children) {
            int childDepth = depth + 1;
            if (child instanceof LeafNode leaf && isClosingLine(leaf.entry)) {
                childDepth = depth;
            }
            sb.append(render(child, childDepth, span));
        }
        sb.append("</details>");
        return sb.toString();
    }

    /** L0 «Ход» Monf / корень этапа годовой ИП — scope {@link ImpIpgLoadLogScope#LOAD}. */
    private static boolean isL0Span(ImpIpgLoadLogEntry anchor) {
        return anchor != null && anchor.scope() == ImpIpgLoadLogScope.LOAD;
    }

    /**
     * Добавляет метку времени к тексту ({@code · dd.MM.yyyy HH:mm:ss}).
     */
    static String appendTsMark(String messageHtml, Instant instant) {
        if (instant == null) {
            return messageHtml;
        }
        String base = messageHtml == null ? "" : messageHtml;
        return base + " · <span class=\"femsq-log-ts\">" + esc(formatLogTs(instant)) + "</span>";
    }

    /**
     * Closing: время окончания + длительность span ({@code · ts · t=…}).
     */
    static String appendEndStamp(String messageHtml, Instant startedAt, Instant endedAt) {
        if (endedAt == null) {
            return messageHtml;
        }
        String base = appendTsMark(messageHtml, endedAt);
        if (startedAt == null) {
            return base;
        }
        return base + " · <span class=\"femsq-log-ts\">t=" + esc(formatElapsed(startedAt, endedAt)) + "</span>";
    }

    /** Дата/время для «Ход» (системная TZ). */
    static String formatLogTs(Instant instant) {
        return LOG_TS.format(instant);
    }

    /**
     * Длительность как в Parse ({@code Nм Mс} / {@code Nс}); при ≥1ч — {@code Nч Mm}.
     */
    static String formatElapsed(Instant startedAt, Instant endedAt) {
        long ms = Duration.between(startedAt, endedAt).toMillis();
        if (ms < 0L) {
            ms = 0L;
        }
        long sec = ms / 1000L;
        long hours = sec / 3600L;
        long min = (sec % 3600L) / 60L;
        long remSec = sec % 60L;
        if (hours > 0L) {
            return hours + "ч " + min + "м";
        }
        if (min > 0L) {
            return min + "м " + remSec + "с";
        }
        return remSec + "с";
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static boolean isClosingLine(ImpIpgLoadLogEntry entry) {
        String code = entry == null ? null : entry.code();
        return code != null
                && (code.endsWith("_END")
                        || code.endsWith("_CLOSE")
                        || "IPG_LOAD_ERROR".equals(code)
                        || "MONF_ERROR".equals(code));
    }

    /**
     * Корень этапа (LOAD) раскрыт; вложенные L1 свёрнуты — оператор раскрывает по необходимости.
     * WARN/ERROR внутри всё равно открывают span через {@code containsWarningOrError}.
     */
    private static boolean isOpenByDefault(ImpIpgLoadLogEntry anchor) {
        if (anchor == null) {
            return true;
        }
        return anchor.scope() == ImpIpgLoadLogScope.LOAD;
    }

    private static String levelClass(ImpIpgLoadLogLevel level) {
        if (level == null) {
            return "lvl-info";
        }
        return switch (level) {
            case INFO -> "lvl-info";
            case SUCCESS -> "lvl-success";
            case WARNING -> "lvl-warning";
            case ERROR -> "lvl-error";
            case SUMMARY -> "lvl-summary";
        };
    }

    private static String phaseClass(ImpIpgLoadLogEntry entry) {
        String code = entry == null ? null : entry.code();
        if (code == null) {
            return "";
        }
        if (code.endsWith("_START")) {
            return "phase-start";
        }
        if (code.endsWith("_END")) {
            return "phase-end";
        }
        return "";
    }

    private static String phaseBadge(ImpIpgLoadLogEntry entry) {
        String code = entry == null ? null : entry.code();
        if (code == null) {
            return "<span class=\"badge badge-info\">INFO</span>";
        }
        if (code.endsWith("_START")) {
            return "<span class=\"badge badge-start\">+</span>";
        }
        if (code.endsWith("_END")) {
            return "<span class=\"badge badge-end\">END</span>";
        }
        return "<span class=\"badge badge-info\">" + esc(localizeCode(code)) + "</span>";
    }

    private static String localizeCode(String code) {
        return switch (code) {
            case "WORKBOOK_OPEN" -> "КНИГА";
            case "PARSE_START" -> "РАЗБОР";
            case "RECONCILE_START" -> "СВЕРКА";
            case "GATE_START" -> "ГЕЙТ";
            case "STI_INHERIT_START" -> "STI";
            case "SH_RESOLVE_START" -> "SH";
            case "APPLY_START" -> "ПРИМЕНЕНИЕ";
            default -> "СОБЫТИЕ";
        };
    }

    private sealed interface Node permits RootNode, SpanNode, LeafNode {
    }

    private static final class RootNode implements Node {
        private final List<Node> children = new ArrayList<>();
    }

    private static final class SpanNode implements Node {
        private final ImpIpgLoadLogEntry anchor;
        private final List<Node> children = new ArrayList<>();
        private boolean containsWarningOrError;

        private SpanNode(ImpIpgLoadLogEntry anchor) {
            this.anchor = anchor;
        }

        private void computeAggLevels() {
            boolean any = isWarningOrError(anchor.level());
            for (Node child : children) {
                if (child instanceof SpanNode s) {
                    s.computeAggLevels();
                    any = any || s.containsWarningOrError;
                } else if (child instanceof LeafNode l) {
                    any = any || isWarningOrError(l.entry.level());
                }
            }
            containsWarningOrError = any;
        }
    }

    private static final class LeafNode implements Node {
        private final ImpIpgLoadLogEntry entry;

        private LeafNode(ImpIpgLoadLogEntry entry) {
            this.entry = entry;
        }
    }

    private static boolean isWarningOrError(ImpIpgLoadLogLevel level) {
        return level == ImpIpgLoadLogLevel.WARNING || level == ImpIpgLoadLogLevel.ERROR;
    }

    /**
     * Назначает структурный номер: L0 берёт цифру из заголовка {@code 2. …},
     * вложенный span — номер родителя и порядковый номер среди соседних блоков.
     */
    private void assignSpanNumber(String spanId, String parentSpanId, String messageHtml) {
        String parentKey = parentSpanId == null || parentSpanId.isBlank() ? ROOT_PARENT : parentSpanId;
        int index = spanSiblingSeq.merge(parentKey, 1, Integer::sum);
        String number;
        if (parentSpanId == null || parentSpanId.isBlank()) {
            Matcher l0 = L0_NUMBER.matcher(nullToEmpty(messageHtml).trim());
            number = l0.find() ? l0.group(1) : String.valueOf(index);
        } else {
            String parentNumber = spanNumbers.get(parentSpanId);
            number = parentNumber == null || parentNumber.isBlank()
                    ? String.valueOf(index)
                    : parentNumber + "." + index;
        }
        spanNumbers.put(spanId, number);
    }

    /**
     * Вложенный заголовок: {@code 2.1.7 · Проверка блоков строек}. L0 не дублирует номер.
     */
    static String prefixNestedNumber(String title, String number) {
        String base = title == null ? "" : title;
        if (number == null || number.isBlank() || !number.contains(".")) {
            return base;
        }
        if (base.startsWith(number + " · ") || NESTED_NUMBER.matcher(base).find()) {
            return base;
        }
        return number + " · " + base;
    }

    /**
     * Проставляет вложенные номера в уже собранный HTML этапа (сохранённый L0 «не обновлялся»).
     * Повторный вызов безопасен.
     *
     * @param detailsHtml один верхнеуровневый {@code <details>} этапа
     * @return HTML с номерами вида {@code 1.2 · Файл}
     */
    public static String ensureStructuralNumbers(String detailsHtml) {
        if (detailsHtml == null || detailsHtml.isBlank()) {
            return detailsHtml == null ? "" : detailsHtml;
        }
        String l0 = extractL0Number(detailsHtml);
        if (l0 == null || l0.isBlank()) {
            return detailsHtml;
        }
        return numberDetailsBlock(detailsHtml, l0, true);
    }

    private static String extractL0Number(String detailsHtml) {
        String title = summaryPlainTitle(detailsHtml);
        Matcher m = L0_NUMBER.matcher(title);
        return m.find() ? m.group(1) : null;
    }

    private static String summaryPlainTitle(String detailsHtml) {
        int summaryStart = detailsHtml.indexOf("<summary");
        int summaryEnd = detailsHtml.indexOf("</summary>");
        if (summaryStart < 0 || summaryEnd < summaryStart) {
            return "";
        }
        int tagEnd = detailsHtml.indexOf('>', summaryStart);
        if (tagEnd < 0 || tagEnd >= summaryEnd) {
            return "";
        }
        String plain = detailsHtml.substring(tagEnd + 1, summaryEnd).replaceAll("<[^>]+>", "").trim();
        if (plain.startsWith("+") || plain.startsWith("\u2212") || plain.startsWith("-")) {
            plain = plain.substring(1).trim();
        }
        return plain;
    }

    /**
     * Нумерует один {@code details}: сам блок (если не L0) и прямых потомков-блоков.
     */
    private static String numberDetailsBlock(String detailsHtml, String number, boolean l0) {
        String numbered = l0 ? detailsHtml : prefixDetailsSummary(detailsHtml, number);
        int summaryEnd = numbered.indexOf("</summary>");
        if (summaryEnd < 0) {
            return numbered;
        }
        int bodyStart = summaryEnd + "</summary>".length();
        int close = numbered.lastIndexOf("</details>");
        if (close < bodyStart) {
            return numbered;
        }
        String body = numbered.substring(bodyStart, close);
        String numberedBody = numberChildDetails(body, number);
        return numbered.substring(0, bodyStart) + numberedBody + numbered.substring(close);
    }

    private static String prefixDetailsSummary(String detailsHtml, String number) {
        int summaryStart = detailsHtml.indexOf("<summary");
        int summaryEnd = detailsHtml.indexOf("</summary>");
        if (summaryStart < 0 || summaryEnd < summaryStart) {
            return detailsHtml;
        }
        String summary = detailsHtml.substring(summaryStart, summaryEnd);
        int badgeEnd = summary.indexOf("</span>");
        int insertAt;
        String after;
        if (badgeEnd >= 0) {
            insertAt = summaryStart + badgeEnd + "</span>".length();
            after = detailsHtml.substring(insertAt, summaryEnd);
        } else {
            int tagEnd = detailsHtml.indexOf('>', summaryStart);
            insertAt = tagEnd + 1;
            after = detailsHtml.substring(insertAt, summaryEnd);
        }
        String plain = after.replaceAll("<[^>]+>", "").trim();
        if (plain.startsWith("+") || plain.startsWith("\u2212") || plain.startsWith("-")) {
            plain = plain.substring(1).trim();
        }
        if (plain.startsWith(number + " · ") || NESTED_NUMBER.matcher(plain).find()) {
            return detailsHtml;
        }
        return detailsHtml.substring(0, insertAt) + number + " · " + detailsHtml.substring(insertAt);
    }

    private static String numberChildDetails(String body, String parentNumber) {
        StringBuilder out = new StringBuilder();
        int i = 0;
        int child = 0;
        int n = body.length();
        while (i < n) {
            int start = indexOfDetailsTag(body, i);
            if (start < 0) {
                out.append(body.substring(i));
                break;
            }
            out.append(body, i, start);
            int end = endOfDetails(body, start);
            if (end < 0) {
                out.append(body.substring(start));
                break;
            }
            child++;
            String childHtml = body.substring(start, end);
            out.append(numberDetailsBlock(childHtml, parentNumber + "." + child, false));
            i = end;
        }
        return out.toString();
    }

    private static int endOfDetails(String html, int start) {
        int depth = 0;
        int p = start;
        int n = html.length();
        while (p < n) {
            int open = indexOfDetailsTag(html, p);
            int close = html.indexOf("</details>", p);
            if (close < 0) {
                return -1;
            }
            if (open >= 0 && open < close) {
                depth++;
                p = open + 8;
            } else {
                depth--;
                p = close + "</details>".length();
                if (depth == 0) {
                    return p;
                }
            }
        }
        return -1;
    }

    private static int indexOfDetailsTag(String html, int from) {
        int p = from;
        while (p < html.length()) {
            int at = html.indexOf("<details", p);
            if (at < 0) {
                return -1;
            }
            int after = at + 8;
            if (after >= html.length()) {
                return at;
            }
            char c = html.charAt(after);
            if (c == '>' || Character.isWhitespace(c)) {
                return at;
            }
            p = after;
        }
        return -1;
    }
}
