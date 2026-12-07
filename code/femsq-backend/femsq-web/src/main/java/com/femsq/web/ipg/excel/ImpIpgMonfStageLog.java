package com.femsq.web.ipg.excel;

import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.LOAD;

import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.ipglog.ImpIpgLoadLogLevel;

/**
 * Каркас журнала Monf: всегда четыре L0-раздела; активный заполняется вызывающим,
 * остальные кратко помечаются «не заполняется» (без черезполосицы старых прогонов).
 */
public final class ImpIpgMonfStageLog {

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

    private ImpIpgMonfStageLog() {
    }

    /**
     * Пишет пропущенные этапы до активного и открывает L0 активного этапа.
     *
     * @param applyDryRun для {@link Stage#APPLY}: {@code true} → «Проверка», иначе «Запись»
     * @return id span активного этапа (закрыть через {@link #endActive})
     */
    public static String begin(
            ImpIpgLoadLogContext ctx,
            Stage active,
            String monfLabelHtml,
            boolean applyDryRun) {
        for (Stage stage : Stage.values()) {
            if (stage.ordinal() >= active.ordinal()) {
                break;
            }
            emitSkipped(ctx, stage);
        }
        return ctx.beginSpan(INFO, LOAD, MONF_START, title(active, monfLabelHtml, applyDryRun));
    }

    /**
     * Закрывает активный этап и дописывает хвост «не заполняется» для следующих.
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

    private static void emitSkipped(ImpIpgLoadLogContext ctx, Stage stage) {
        String id = ctx.beginSpan(INFO, LOAD, MONF_START, stage.number() + ". " + stage.baseTitle());
        ctx.append(INFO, LOAD, MONF_START,
                "не заполняется — нажмите «" + stage.buttonHint() + "»");
        ctx.endSpan(id, INFO, LOAD, MONF_END, "не заполняется");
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
