package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * «Ход» L2 «Итоги агента»: суммы блока, внутренняя сверка, отказ со строкой Excel
 * (C2 §6.11.9.2).
 */
public final class MonfAgentTotalsHodLog {

    /** L2 заголовок блока итогов агента. */
    public static final String TITLE = "Итоги агента";

    /** Отказ: противоречие внутри блока итогов. */
    public static final String BLOCK_CONTRADICTION = "противоречие блока итогов";

    /** Нет помесячной разбивки при ненулевом итоге. */
    public static final String NO_BREAKDOWN = "нет разбивки сумм";

    private MonfAgentTotalsHodLog() {
    }

    /**
     * Сводка L2 без простыни всех осей OK.
     *
     * @param result      итог сверки
     * @param filterLabel подпись фильтра как на вкладке «Параметры»
     */
    public static List<String> summaryLines(MonfAgentTotalsCheck.Result result, String filterLabel) {
        Objects.requireNonNull(result, "result");
        List<String> lines = new ArrayList<>();
        ImpIpgLoadMonfAggRowInsert total = result.total();
        if (total == null) {
            lines.add("Строка «Всего» агента в окне агрегации не найдена");
        } else {
            String name = total.name() == null || total.name().isBlank()
                    ? "Всего"
                    : total.name().trim();
            BigDecimal year = total.limYear();
            BigDecimal months = total.monthsMissing() ? null : MonfAgentTotalsCheck.sumMonths(total.months());
            lines.add("Строка Excel " + total.excelRow()
                    + " · «" + name + "»"
                    + " · год " + MonfCdHodLog.formatMlnLog(year)
                    + " · сумма месяцев " + MonfCdHodLog.formatMlnLog(months));
        }
        lines.add("Статей окна: " + result.costCount());
        lines.add("Фильтр статей: " + (filterLabel == null || filterLabel.isBlank() ? "—" : filterLabel));
        lines.add(yearMonthsSummary(result));
        if (result.structureOn()) {
            lines.add(structureSummary(result));
        } else {
            lines.add("Сверка структуры фильтра не выполнялась");
        }
        return List.copyOf(lines);
    }

    /**
     * Строки класса Q: суммы файла не правятся, фиксируется δ.
     */
    public static List<String> quantumLines(MonfAgentTotalsCheck.Result result) {
        List<String> lines = new ArrayList<>();
        for (MonfAgentTotalsCheck.Axis axis : result.quantumAxes()) {
            lines.add(axisPrefix(axis)
                    + " · округление · разница " + MonfCdHodLog.formatMlnLog(axis.delta()));
        }
        return List.copyOf(lines);
    }

    /**
     * Строки отказа со строкой Excel.
     */
    public static List<String> refuseLines(MonfAgentTotalsCheck.Result result) {
        List<String> lines = new ArrayList<>();
        for (MonfAgentTotalsCheck.Axis axis : result.refuseAxes()) {
            lines.add(refuseLine(axis));
        }
        return List.copyOf(lines);
    }

    /**
     * Closing L2.
     */
    public static String closing(MonfAgentTotalsCheck.Result result) {
        if (!result.refused()) {
            if (result.qCount() > 0) {
                return "Готово · итоги агента согласованы · округление " + result.qCount();
            }
            return "Готово · итоги агента согласованы";
        }
        StringBuilder sb = new StringBuilder("Подготовка не завершена · ")
                .append(BLOCK_CONTRADICTION);
        MonfAgentTotalsCheck.Axis first = result.refuseAxes().isEmpty()
                ? null
                : result.refuseAxes().get(0);
        if (first != null) {
            if (first.excelRow() != null) {
                sb.append(" · строка Excel ").append(first.excelRow());
            }
            sb.append(" · ").append(refuseKind(first));
        }
        return sb.toString();
    }

    /**
     * Строка для L2 «Проблемы».
     */
    public static String problemLine(MonfAgentTotalsCheck.Result result, String hodNumber) {
        if (result == null || !result.refused()) {
            return null;
        }
        String where = (hodNumber == null || hodNumber.isBlank() ? "" : hodNumber + " ")
                + "«" + TITLE + "»";
        StringBuilder sb = new StringBuilder("Итоги агента: ")
                .append(BLOCK_CONTRADICTION);
        MonfAgentTotalsCheck.Axis first = result.refuseAxes().isEmpty()
                ? null
                : result.refuseAxes().get(0);
        if (first != null) {
            if (first.excelRow() != null) {
                sb.append(" · строка Excel ").append(first.excelRow());
            }
            sb.append(" · ").append(refuseKind(first));
        }
        sb.append(" (детали — ").append(where).append(')');
        return sb.toString();
    }

    private static String yearMonthsSummary(MonfAgentTotalsCheck.Result result) {
        int ok = 0;
        int q = 0;
        int a = 0;
        int s = 0;
        for (MonfAgentTotalsCheck.Axis axis : result.axes()) {
            if (axis.kind() != MonfAgentTotalsCheck.AxisKind.YEAR_MONTHS) {
                continue;
            }
            switch (axis.klass()) {
                case OK -> ok++;
                case Q -> q++;
                case A -> a++;
                case S -> s++;
            }
        }
        return "Год и месяцы: совпало " + ok
                + " · округление " + q
                + " · " + MonfGhpHodLog.YEAR_MONTHS_MISMATCH + " " + a
                + " · " + NO_BREAKDOWN + " " + s;
    }

    private static String structureSummary(MonfAgentTotalsCheck.Result result) {
        int ok = 0;
        int q = 0;
        int a = 0;
        int s = 0;
        for (MonfAgentTotalsCheck.Axis axis : result.axes()) {
            if (axis.kind() != MonfAgentTotalsCheck.AxisKind.TOTAL_VS_ROOTS
                    && axis.kind() != MonfAgentTotalsCheck.AxisKind.PARENT_SUM) {
                continue;
            }
            switch (axis.klass()) {
                case OK -> ok++;
                case Q -> q++;
                case A -> a++;
                case S -> s++;
            }
        }
        return "Структура фильтра: совпало " + ok
                + " · округление " + q
                + " · сумма статей не сошлась " + a
                + " · " + NO_BREAKDOWN + " " + s;
    }

    private static String refuseLine(MonfAgentTotalsCheck.Axis axis) {
        StringBuilder sb = new StringBuilder(axisPrefix(axis));
        sb.append(" · ").append(refuseKind(axis));
        if (axis.left() != null) {
            sb.append(" · ").append(leftCaption(axis)).append(' ')
                    .append(MonfCdHodLog.formatMlnLog(axis.left()));
        }
        if (axis.right() != null) {
            sb.append(" · ").append(rightCaption(axis)).append(' ')
                    .append(MonfCdHodLog.formatMlnLog(axis.right()));
        }
        if (axis.delta() != null) {
            sb.append(" · разница ").append(MonfCdHodLog.formatMlnLog(axis.delta()));
        }
        return sb.toString();
    }

    private static String refuseKind(MonfAgentTotalsCheck.Axis axis) {
        if (axis.klass() == MonfAgentTotalsCheck.Klass.S) {
            return NO_BREAKDOWN;
        }
        if (axis.kind() == MonfAgentTotalsCheck.AxisKind.YEAR_MONTHS) {
            return MonfGhpHodLog.YEAR_MONTHS_MISMATCH;
        }
        if (axis.kind() == MonfAgentTotalsCheck.AxisKind.MISSING_TOTAL
                || axis.kind() == MonfAgentTotalsCheck.AxisKind.DUPLICATE_TOTAL
                || axis.kind() == MonfAgentTotalsCheck.AxisKind.DUPLICATE_STC) {
            return axis.label();
        }
        return "сумма статей не сошлась";
    }

    private static String leftCaption(MonfAgentTotalsCheck.Axis axis) {
        if (axis.kind() == MonfAgentTotalsCheck.AxisKind.YEAR_MONTHS) {
            return "год";
        }
        return "итог";
    }

    private static String rightCaption(MonfAgentTotalsCheck.Axis axis) {
        if (axis.kind() == MonfAgentTotalsCheck.AxisKind.YEAR_MONTHS) {
            return "сумма месяцев";
        }
        return "сумма статей";
    }

    private static String axisPrefix(MonfAgentTotalsCheck.Axis axis) {
        StringBuilder sb = new StringBuilder();
        if (axis.excelRow() != null) {
            sb.append("строка Excel ").append(axis.excelRow()).append(" · ");
        }
        sb.append(axis.label() == null ? "ось" : axis.label());
        if (axis.period() != null && !"год".equals(axis.period())) {
            sb.append(" · ").append(axis.period());
        }
        return sb.toString();
    }
}
