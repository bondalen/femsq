package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Внутренняя сверка блока итогов агента по staging AggRow (C2 §6.11.9.2).
 *
 * <p>Сначала {@link FemsqMoney#roundMln} каждой ячейки. Класс <strong>Q</strong>
 * ({@code 0 < |δ| ≤ ε_q}) считается согласованным: суммы файла не правятся.
 * Класс <strong>A</strong> ({@code |δ| > ε_q}) и класс <strong>S</strong>
 * (нет разбивки при ненулевом итоге) — противоречие блока. Автоfix запрещён.
 */
public final class MonfAgentTotalsCheck {

    /** Класс расхождения ADR 012. */
    public enum Klass {
        OK,
        Q,
        A,
        S
    }

    /** Вид внутренней оси блока итогов. */
    public enum AxisKind {
        YEAR_MONTHS,
        TOTAL_VS_ROOTS,
        PARENT_SUM,
        MISSING_TOTAL,
        DUPLICATE_TOTAL,
        DUPLICATE_STC
    }

    /**
     * Одна ось сверки.
     *
     * @param kind      вид
     * @param klass     класс δ / S
     * @param excelRow  строка Excel левой стороны; {@code null} если строки нет
     * @param label     подпись оси для «Хода»
     * @param period    {@code год} или номер месяца 1–12; {@code null} для служебных
     * @param left      левая сумма после roundMln
     * @param right     правая сумма после roundMln
     * @param delta     left − right
     */
    public record Axis(
            AxisKind kind,
            Klass klass,
            Integer excelRow,
            String label,
            String period,
            BigDecimal left,
            BigDecimal right,
            BigDecimal delta) {
    }

    /**
     * Итог сверки блока.
     *
     * @param refused      есть отказ (A / S / нет «Всего» / дубль)
     * @param total        строка «Всего» или {@code null}
     * @param costCount    статей COST в окне (без HOLE)
     * @param qCount       осей класса Q
     * @param aCount       осей класса A
     * @param sCount       осей класса S
     * @param axes         все оси, включая OK
     * @param structureOn  сверка структуры фильтра выполнялась
     */
    public record Result(
            boolean refused,
            ImpIpgLoadMonfAggRowInsert total,
            int costCount,
            int qCount,
            int aCount,
            int sCount,
            List<Axis> axes,
            boolean structureOn) {

        /**
         * Оси отказа (A, S и служебные дубли / отсутствие «Всего»).
         */
        public List<Axis> refuseAxes() {
            List<Axis> out = new ArrayList<>();
            for (Axis axis : axes) {
                if (axis.klass() == Klass.A || axis.klass() == Klass.S
                        || axis.kind() == AxisKind.MISSING_TOTAL
                        || axis.kind() == AxisKind.DUPLICATE_TOTAL
                        || axis.kind() == AxisKind.DUPLICATE_STC) {
                    out.add(axis);
                }
            }
            return List.copyOf(out);
        }

        /**
         * Оси класса Q — суммы файла не меняются, δ фиксируется в «Ходе».
         */
        public List<Axis> quantumAxes() {
            List<Axis> out = new ArrayList<>();
            for (Axis axis : axes) {
                if (axis.klass() == Klass.Q) {
                    out.add(axis);
                }
            }
            return List.copyOf(out);
        }
    }

    private MonfAgentTotalsCheck() {
    }

    /**
     * Сверяет блок итогов агента.
     *
     * @param rows      AggRow окна агрегации (HOLE с {@code excelRow < 0} пропускаются)
     * @param filter    профиль фильтра записи
     * @param nameByKey имена stCost для подписей; может быть {@code null}
     */
    public static Result check(
            List<ImpIpgLoadMonfAggRowInsert> rows,
            MonfStcFilterProfile filter,
            Map<Integer, String> nameByKey) {
        Objects.requireNonNull(filter, "filter");
        Map<Integer, String> names = nameByKey == null ? Map.of() : nameByKey;
        List<ImpIpgLoadMonfAggRowInsert> live = liveRows(rows);
        List<Axis> axes = new ArrayList<>();

        List<ImpIpgLoadMonfAggRowInsert> totals = new ArrayList<>();
        List<ImpIpgLoadMonfAggRowInsert> costs = new ArrayList<>();
        for (ImpIpgLoadMonfAggRowInsert row : live) {
            if (row.isAgentTotal()) {
                totals.add(row);
            } else {
                costs.add(row);
            }
        }

        if (totals.isEmpty()) {
            axes.add(refuseAxis(AxisKind.MISSING_TOTAL, null,
                    "нет строки «Всего» агента в окне агрегации"));
        } else if (totals.size() > 1) {
            axes.add(refuseAxis(AxisKind.DUPLICATE_TOTAL, totals.get(0).excelRow(),
                    "в окне агрегации несколько строк «Всего»"));
        }

        Map<Integer, ImpIpgLoadMonfAggRowInsert> byStc = new LinkedHashMap<>();
        Set<Integer> dupStc = new LinkedHashSet<>();
        for (ImpIpgLoadMonfAggRowInsert cost : costs) {
            Integer stc = cost.stcKey();
            if (stc == null) {
                continue;
            }
            if (byStc.containsKey(stc)) {
                dupStc.add(stc);
            } else {
                byStc.put(stc, cost);
            }
        }
        for (Integer stc : dupStc) {
            ImpIpgLoadMonfAggRowInsert first = byStc.get(stc);
            axes.add(refuseAxis(AxisKind.DUPLICATE_STC, first == null ? null : first.excelRow(),
                    "повтор статьи " + articleLabel(stc, names) + " в блоке итогов"));
        }

        ImpIpgLoadMonfAggRowInsert total = totals.size() == 1 ? totals.get(0) : null;
        if (total != null) {
            axes.addAll(yearMonthsAxes(total, "«Всего»"));
        }
        for (ImpIpgLoadMonfAggRowInsert cost : costs) {
            if (cost.limYear() == null) {
                continue;
            }
            String label = cost.name() == null || cost.name().isBlank()
                    ? "статья"
                    : cost.name().trim();
            axes.addAll(yearMonthsAxes(cost, label));
        }

        boolean structureOn = filter.checkEnabled();
        if (structureOn && total != null) {
            axes.addAll(structureAxes(total, byStc, filter, names));
        }

        int q = 0;
        int a = 0;
        int s = 0;
        boolean refused = false;
        for (Axis axis : axes) {
            if (axis.klass() == Klass.Q) {
                q++;
            } else if (axis.klass() == Klass.A) {
                a++;
                refused = true;
            } else if (axis.klass() == Klass.S) {
                s++;
                refused = true;
            }
            if (axis.kind() == AxisKind.MISSING_TOTAL
                    || axis.kind() == AxisKind.DUPLICATE_TOTAL
                    || axis.kind() == AxisKind.DUPLICATE_STC) {
                refused = true;
            }
        }
        return new Result(
                refused,
                total,
                costs.size(),
                q,
                a,
                s,
                List.copyOf(axes),
                structureOn);
    }

    private static List<ImpIpgLoadMonfAggRowInsert> liveRows(List<ImpIpgLoadMonfAggRowInsert> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<ImpIpgLoadMonfAggRowInsert> out = new ArrayList<>();
        for (ImpIpgLoadMonfAggRowInsert row : rows) {
            if (row == null || row.excelRow() < 0) {
                continue;
            }
            out.add(row);
        }
        return out;
    }

    /**
     * Ось «год = сумма месяцев» одной строки блока.
     */
    static List<Axis> yearMonthsAxes(ImpIpgLoadMonfAggRowInsert row, String label) {
        List<Axis> out = new ArrayList<>(1);
        BigDecimal year = FemsqMoney.roundMln(row.limYear());
        if (year == null) {
            return out;
        }
        if (row.monthsMissing()) {
            boolean nonzero = year.signum() != 0;
            out.add(new Axis(
                    AxisKind.YEAR_MONTHS,
                    nonzero ? Klass.S : Klass.OK,
                    row.excelRow(),
                    label,
                    "год",
                    year,
                    null,
                    null));
            return out;
        }
        BigDecimal months = sumMonths(row.months());
        BigDecimal delta = year.subtract(months);
        out.add(new Axis(
                AxisKind.YEAR_MONTHS,
                classify(delta),
                row.excelRow(),
                label,
                "год",
                year,
                months,
                delta));
        return out;
    }

    private static List<Axis> structureAxes(
            ImpIpgLoadMonfAggRowInsert total,
            Map<Integer, ImpIpgLoadMonfAggRowInsert> byStc,
            MonfStcFilterProfile filter,
            Map<Integer, String> names) {
        List<Axis> out = new ArrayList<>();
        for (Integer parent : filter.closedParents()) {
            List<MonfStcFilterProfile.Member> summands = filter.summandsOf(parent);
            if (summands.isEmpty()) {
                continue;
            }
            String sumLabel = summandsLabel(summands, names);
            if (parent == MonfStcFilterProfile.ROOT_STC) {
                out.addAll(compareToSummands(
                        total,
                        "«Всего» = " + sumLabel,
                        AxisKind.TOTAL_VS_ROOTS,
                        byStc,
                        summands));
                continue;
            }
            ImpIpgLoadMonfAggRowInsert parentRow = byStc.get(parent);
            String parentLabel = articleLabel(parent, names) + " = " + sumLabel;
            if (parentRow == null) {
                BigDecimal parts = sumYearOfPresent(byStc, summands);
                boolean nonzeroParts = parts.signum() != 0;
                out.add(new Axis(
                        AxisKind.PARENT_SUM,
                        nonzeroParts ? Klass.S : Klass.A,
                        null,
                        parentLabel + " · нет строки родителя",
                        "год",
                        null,
                        parts,
                        null));
                continue;
            }
            out.addAll(compareToSummands(
                    parentRow,
                    parentLabel,
                    AxisKind.PARENT_SUM,
                    byStc,
                    summands));
        }
        return out;
    }

    private static List<Axis> compareToSummands(
            ImpIpgLoadMonfAggRowInsert leftRow,
            String label,
            AxisKind kind,
            Map<Integer, ImpIpgLoadMonfAggRowInsert> byStc,
            List<MonfStcFilterProfile.Member> summands) {
        List<Axis> out = new ArrayList<>();
        BigDecimal parentYear = FemsqMoney.roundMln(leftRow.limYear());
        boolean missingChild = false;
        for (MonfStcFilterProfile.Member m : summands) {
            if (!byStc.containsKey(m.stcKey())) {
                missingChild = true;
                break;
            }
        }
        if (missingChild) {
            boolean nonzero = parentYear != null && parentYear.signum() != 0;
            out.add(new Axis(
                    kind,
                    nonzero ? Klass.S : Klass.A,
                    leftRow.excelRow(),
                    label + " · нет разбивки",
                    "год",
                    parentYear,
                    null,
                    null));
            return out;
        }
        BigDecimal partsYear = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        for (MonfStcFilterProfile.Member m : summands) {
            partsYear = partsYear.add(nzRound(byStc.get(m.stcKey()).limYear()));
        }
        BigDecimal leftYear = parentYear == null ? BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN) : parentYear;
        BigDecimal yearDelta = leftYear.subtract(partsYear);
        out.add(new Axis(
                kind,
                classify(yearDelta),
                leftRow.excelRow(),
                label,
                "год",
                leftYear,
                partsYear,
                yearDelta));
        if (leftRow.monthsMissing()) {
            return out;
        }
        for (int i = 0; i < 12; i++) {
            BigDecimal leftM = monthAt(leftRow.months(), i);
            BigDecimal partsM = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
            for (MonfStcFilterProfile.Member m : summands) {
                partsM = partsM.add(monthAt(byStc.get(m.stcKey()).months(), i));
            }
            BigDecimal delta = leftM.subtract(partsM);
            out.add(new Axis(
                    kind,
                    classify(delta),
                    leftRow.excelRow(),
                    label,
                    "месяц " + (i + 1),
                    leftM,
                    partsM,
                    delta));
        }
        return out;
    }

    /**
     * Класс δ после roundMln: 0 → OK, квант → Q, иначе A.
     */
    static Klass classify(BigDecimal delta) {
        if (delta == null) {
            return Klass.A;
        }
        BigDecimal rounded = FemsqMoney.roundMln(delta);
        BigDecimal abs = rounded.abs();
        if (abs.signum() == 0) {
            return Klass.OK;
        }
        if (abs.compareTo(FemsqMoney.EPS_Q_MLN) <= 0) {
            return Klass.Q;
        }
        return Klass.A;
    }

    static BigDecimal sumMonths(List<BigDecimal> months) {
        BigDecimal sum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        if (months == null) {
            return sum;
        }
        for (BigDecimal month : months) {
            sum = sum.add(nzRound(month));
        }
        return sum;
    }

    private static BigDecimal monthAt(List<BigDecimal> months, int index) {
        if (months == null || index < 0 || index >= months.size()) {
            return BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        }
        return nzRound(months.get(index));
    }

    private static BigDecimal nzRound(BigDecimal value) {
        BigDecimal rounded = FemsqMoney.roundMln(FemsqMoney.nz(value));
        return rounded == null ? BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN) : rounded;
    }

    private static BigDecimal sumYearOfPresent(
            Map<Integer, ImpIpgLoadMonfAggRowInsert> byStc,
            List<MonfStcFilterProfile.Member> summands) {
        BigDecimal sum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        for (MonfStcFilterProfile.Member m : summands) {
            ImpIpgLoadMonfAggRowInsert row = byStc.get(m.stcKey());
            if (row != null) {
                sum = sum.add(nzRound(row.limYear()));
            }
        }
        return sum;
    }

    private static Axis refuseAxis(AxisKind kind, Integer excelRow, String label) {
        return new Axis(kind, Klass.A, excelRow, label, null, null, null, null);
    }

    static String articleLabel(int stcKey, Map<Integer, String> names) {
        String name = names.get(stcKey);
        if (name == null || name.isBlank()) {
            return "статья " + stcKey;
        }
        return "«" + name.trim() + "» (" + stcKey + ")";
    }

    private static String summandsLabel(
            List<MonfStcFilterProfile.Member> summands,
            Map<Integer, String> names) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < summands.size(); i++) {
            if (i > 0) {
                sb.append('+');
            }
            sb.append(summands.get(i).stcKey());
        }
        if (names != null && !names.isEmpty()) {
            sb.append(" (");
            for (int i = 0; i < summands.size(); i++) {
                if (i > 0) {
                    sb.append(" + ");
                }
                int key = summands.get(i).stcKey();
                String name = names.get(key);
                sb.append(name == null || name.isBlank() ? String.valueOf(key) : name.trim());
            }
            sb.append(')');
        }
        return sb.toString();
    }
}
