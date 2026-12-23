package com.femsq.web.ipg.excel;

import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.LOAD;

import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.ipglog.ImpIpgLoadLogLevel;
import com.femsq.database.ipglog.ImpIpgLoadLogSupport;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Каркас журнала Monf «Ход»: четыре L0-раздела.
 *
 * <p>На кнопке этапа N: этапы {@code 1..N−1} сохраняются с пометкой «в этом прогоне не
 * обновлялся»; N перезаписывается; {@code N+1..4} сбрасываются в заглушку (без черезполосицы).
 */
public final class ImpIpgMonfStageLog {

    private static final String NOT_UPDATED =
            "<div class=\"row lvl-info\">в этом прогоне не обновлялся</div>";
    private static final Pattern NOT_UPDATED_ROW = Pattern.compile(
            "<div class=\"row lvl-info\">в этом прогоне не обновлялся</div>",
            Pattern.LITERAL);

    /** Этап пайплайна «Ход» (кнопка). */
    public enum Stage {
        PARSE(1, "Разбор", "Разобрать"),
        PROGPREP(2, "Подготовка", "Подготовить"),
        APPLY(3, "Проверка / Запись", "Проверить / Применить"),
        COMPARE(4, "Сверка", "Сравнить");

        private final int number;
        private final String baseTitle;
        private final String buttonHint;

        Stage(int number, String baseTitle, String buttonHint) {
            this.number = number;
            this.baseTitle = baseTitle;
            this.buttonHint = buttonHint;
        }

        int number() {
            return number;
        }

        String baseTitle() {
            return baseTitle;
        }

        String buttonHint() {
            return buttonHint;
        }
    }

    /**
     * Результат {@link #begin}: id активного span и HTML-префикс сохранённых этапов 1..N−1.
     */
    public record Frame(String activeSpanId, String bodyPrefix) {
    }

    private ImpIpgMonfStageLog() {
    }

    /**
     * Собирает префикс из предыдущего журнала (этапы до активного) и открывает L0 активного.
     *
     * @param previousHtml {@code iilmResults} до операции (nullable)
     * @param applyDryRun  для {@link Stage#APPLY}: {@code true} → «Проверка», иначе «Запись»
     */
    public static Frame begin(
            ImpIpgLoadLogContext ctx,
            Stage active,
            String monfLabelHtml,
            boolean applyDryRun,
            String previousHtml) {
        String bodyPrefix = buildBodyPrefix(previousHtml, active);
        String activeId = ctx.beginSpan(
                INFO, LOAD, MONF_START, title(active, monfLabelHtml, applyDryRun));
        return new Frame(activeId, bodyPrefix);
    }

    /**
     * Закрывает активный этап и дописывает заглушки для этапов после него.
     */
    public static void endActive(
            ImpIpgLoadLogContext ctx,
            String activeSpanId,
            ImpIpgLoadLogLevel level,
            String endCode,
            String endMessageHtml,
            Stage active) {
        ctx.endSpan(activeSpanId, level, LOAD, endCode, endMessageHtml);
        for (Stage stage : Stage.values()) {
            if (stage.ordinal() > active.ordinal()) {
                emitSkipped(ctx, stage);
            }
        }
    }

    /**
     * Собирает HTML (префикс 1..N−1 + текущая операция) и при необходимости пишет в БД.
     */
    public static String persist(
            ImpIpgLoadLogContext ctx,
            Frame frame,
            boolean persist,
            BiConsumer<Integer, String> saver,
            int monfKey,
            Logger log) {
        return ImpIpgLoadLogSupport.finishAndPersistWithBodyPrefix(
                ctx,
                frame == null ? "" : frame.bodyPrefix(),
                persist,
                saver,
                monfKey,
                log);
    }

    static String buildBodyPrefix(String previousHtml, Stage active) {
        Map<Stage, String> byStage = mapStages(previousHtml);
        StringBuilder prefix = new StringBuilder();
        for (Stage stage : Stage.values()) {
            if (stage.ordinal() >= active.ordinal()) {
                break;
            }
            String details = byStage.get(stage);
            if (details != null && !isPlaceholder(details)) {
                prefix.append(ImpIpgLoadLogContext.ensureStructuralNumbers(annotateNotUpdated(details)));
            } else {
                prefix.append(renderSkipDetailsHtml(stage, true));
            }
        }
        return prefix.toString();
    }

    private static void emitSkipped(ImpIpgLoadLogContext ctx, Stage stage) {
        String id = ctx.beginSpan(INFO, LOAD, MONF_START, stage.number() + ". " + stage.baseTitle());
        ctx.append(INFO, LOAD, MONF_START,
                "не заполняется — нажмите «" + stage.buttonHint() + "»");
        ctx.endSpan(id, INFO, LOAD, MONF_END, "не заполняется");
    }

    private static String renderSkipDetailsHtml(Stage stage, boolean neverRan) {
        String msg = neverRan
                ? "ещё не выполнялся — нажмите «" + stage.buttonHint() + "»"
                : "не заполняется — нажмите «" + stage.buttonHint() + "»";
        return "<details open style=\"padding-left:0px\">"
                + "<summary class=\"summary lvl-info phase-start\">"
                + "<span class=\"badge badge-start\">+</span>"
                + stage.number() + ". " + stage.baseTitle()
                + "</summary>"
                + "<div class=\"row lvl-info\">" + msg + "</div>"
                + "<div class=\"row lvl-info\">не заполняется</div>"
                + "</details>";
    }

    private static String annotateNotUpdated(String detailsHtml) {
        String cleaned = NOT_UPDATED_ROW.matcher(detailsHtml).replaceAll("");
        int summaryEnd = cleaned.indexOf("</summary>");
        if (summaryEnd < 0) {
            return NOT_UPDATED + cleaned;
        }
        int insertAt = summaryEnd + "</summary>".length();
        return cleaned.substring(0, insertAt) + NOT_UPDATED + cleaned.substring(insertAt);
    }

    private static boolean isPlaceholder(String detailsHtml) {
        return detailsHtml.contains("не заполняется")
                || detailsHtml.contains("ещё не выполнялся");
    }

    private static Map<Stage, String> mapStages(String previousHtml) {
        Map<Stage, String> map = new EnumMap<>(Stage.class);
        String body = ImpIpgLoadLogContext.extractLogBody(previousHtml);
        if (body.isBlank()) {
            return map;
        }
        for (String details : splitTopLevelDetails(body)) {
            Stage stage = matchStage(details);
            if (stage != null) {
                map.put(stage, details);
            }
        }
        return map;
    }

    private static Stage matchStage(String detailsHtml) {
        int summaryStart = detailsHtml.indexOf("<summary");
        int summaryEnd = detailsHtml.indexOf("</summary>");
        if (summaryStart < 0 || summaryEnd < summaryStart) {
            return null;
        }
        String summary = detailsHtml.substring(summaryStart, summaryEnd);
        for (Stage stage : Stage.values()) {
            // «3. Проверка» / «3. Запись» / «3. Проверка / Запись»
            if (summaryContainsStage(summary, stage.number())) {
                return stage;
            }
        }
        return null;
    }

    private static boolean summaryContainsStage(String summary, int number) {
        Matcher m = Pattern.compile("(^|[\\s>])" + number + "\\.\\s").matcher(summary);
        return m.find();
    }

    /**
     * Верхнеуровневые {@code <details>}…{@code </details>} с учётом вложенности.
     */
    static List<String> splitTopLevelDetails(String body) {
        List<String> out = new ArrayList<>();
        int i = 0;
        int n = body.length();
        while (i < n) {
            int start = indexOfTag(body, "<details", i);
            if (start < 0) {
                break;
            }
            int depth = 0;
            int p = start;
            boolean closed = false;
            while (p < n) {
                int open = indexOfTag(body, "<details", p);
                int close = body.indexOf("</details>", p);
                if (close < 0) {
                    break;
                }
                if (open >= 0 && open < close) {
                    depth++;
                    p = open + 8;
                } else {
                    depth--;
                    p = close + "</details>".length();
                    if (depth == 0) {
                        out.add(body.substring(start, p));
                        i = p;
                        closed = true;
                        break;
                    }
                }
            }
            if (!closed) {
                break;
            }
        }
        return out;
    }

    private static int indexOfTag(String html, String tag, int from) {
        int p = from;
        while (p < html.length()) {
            int at = html.indexOf(tag, p);
            if (at < 0) {
                return -1;
            }
            int after = at + tag.length();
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

    private static String title(Stage stage, String monfLabelHtml, boolean applyDryRun) {
        String name = switch (stage) {
            case APPLY -> applyDryRun ? "Проверка" : "Запись";
            default -> stage.baseTitle();
        };
        String head = stage.number() + ". " + name;
        if (monfLabelHtml == null || monfLabelHtml.isBlank()) {
            return head;
        }
        return head + " · " + monfLabelHtml;
    }
}
