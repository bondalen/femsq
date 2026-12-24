package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfAgg;
import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * B1: штамп {@code stcKey} для строк cost ∈ AGG ∩ filter (C2 §6.6.9.5 / §6.6.9.5e).
 *
 * <p>Источник правды — {@code impIpgLoadMonfAggRow}. Stamp на Row строек снят
 * (overlap AGG∩fSh → clear COST на Row).
 */
public final class MonfAggCostStamp {

    public static final String ROLE_COST = "COST";

    public static final String NAME_OK = "OK";
    public static final String NAME_NONE = "NONE";
    public static final String NAME_AMBIGUOUS = "AMBIGUOUS";
    public static final String NAME_FILTERED = "FILTERED";
    public static final String NAME_WARN_FILTER = "WARN_FILTER";

    /** @deprecated совместимость; новые записи — {@link #GRID_MATCH} */
    public static final String GRID_OK = "OK";
    /** Путь к пункту соответствует (родители в AGG / корень). */
    public static final String GRID_MATCH = "MATCH";
    /** Имя не опознано — сетка ещё не применима. */
    public static final String GRID_PENDING = "PENDING";
    /** @deprecated → {@link #GRID_HOLE} */
    public static final String GRID_MISSING = "MISSING";
    /** Ожидался в scope / у stamped-родителя, в файле нет. */
    public static final String GRID_HOLE = "HOLE";
    /** Ближе/выше: в AGG нет непосредственного родителя (часто плоский список). */
    public static final String GRID_SHALLOWER = "SHALLOWER";
    /** Дальше по ветви опознанного предка (промежуточный уровень пропущен в файле). */
    public static final String GRID_DEEPER = "DEEPER";
    /** Вне ветвей остальных опознанных / ключ вне DAG. */
    public static final String GRID_SIDE = "SIDE";
    /** Несколько строк Excel → один stcKey. */
    public static final String GRID_DUP = "DUP";

    private MonfAggCostStamp() {
    }

    /**
     * Черновик AggRow до/после штампа (persist → {@link ImpIpgLoadMonfAggRowInsert}).
     */
    public record AggDraft(
            int monfKey,
            int aggKey,
            int excelRow,
            String name,
            String code,
            BigDecimal limYear,
            java.util.List<BigDecimal> months,
            String role) {

        /**
         * Компактный конструктор черновика AggRow.
         */
        public AggDraft {
            months = com.femsq.database.model.ImpIpgLoadMonfAggRowInsert.copyMonths(months);
            if (role == null || role.isBlank()) {
                role = com.femsq.database.model.ImpIpgLoadMonfAggRowInsert.ROLE_COST;
            }
        }

        /**
         * Совместимый черновик без месяцев.
         */
        public AggDraft(
                int monfKey,
                int aggKey,
                int excelRow,
                String name,
                String code,
                BigDecimal limYear) {
            this(monfKey, aggKey, excelRow, name, code, limYear, null,
                    com.femsq.database.model.ImpIpgLoadMonfAggRowInsert.ROLE_COST);
        }

        /**
         * Строка «Всего» агента.
         */
        public boolean isAgentTotal() {
            return com.femsq.database.model.ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL.equals(role);
        }
    }

    /**
     * Итог B1 по AggRow (§6.6.9.5e).
     */
    public record AggResult(
            List<ImpIpgLoadMonfAggRowInsert> rows,
            int stampedCount,
            int skippedFilter,
            int ambiguousCount,
            List<String> warnLines,
            List<String> problemLines) {
    }

    /**
     * Итог legacy B1 по Row (до AggRow; тесты / совместимость).
     *
     * @deprecated источник правды — {@link #stampAggRows}
     */
    @Deprecated
    public record Result(
            List<ImpIpgLoadMonfRow> rows,
            int stampedCount,
            int skippedFilter,
            int ambiguousCount,
            List<String> warnLines,
            List<String> problemLines) {
    }

    /**
     * Штамп AggRow ∈ filter; статусы имени/сетки для обзора.
     */
    public static AggResult stampAggRows(
            List<AggDraft> input,
            Map<String, Integer> nameToKey,
            Set<String> ambiguousNames,
            MonfStcFilterProfile filter) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(nameToKey, "nameToKey");
        Objects.requireNonNull(ambiguousNames, "ambiguousNames");
        Objects.requireNonNull(filter, "filter");

        int stamped = 0;
        int skippedFilter = 0;
        int ambiguous = 0;
        Set<Integer> foundInAgg = new HashSet<>();
        List<String> problems = new ArrayList<>();
        List<ImpIpgLoadMonfAggRowInsert> out = new ArrayList<>(input.size());

        for (AggDraft draft : input) {
            if (draft.isAgentTotal()) {
                out.add(insertOf(draft, null, NAME_OK, GRID_MATCH));
                continue;
            }
            String name = draft.name();
            if (name == null || name.isBlank()) {
                out.add(insertOf(draft, null, NAME_NONE, GRID_PENDING));
                continue;
            }
            String trimmed = name.trim();
            String norm = MonfCostNamedRoleFix.normalizeName(trimmed);
            if (ambiguousNames.contains(norm) || ambiguousNames.contains(trimmed)) {
                ambiguous++;
                problems.add("B1 row " + draft.excelRow() + " имя «" + trimmed + "»: несколько stcKey");
                out.add(insertOf(draft, null, NAME_AMBIGUOUS, GRID_PENDING));
                continue;
            }
            Integer key = nameToKey.get(norm);
            if (key == null) {
                key = nameToKey.get(trimmed);
            }
            if (key == null) {
                out.add(insertOf(draft, null, NAME_NONE, GRID_PENDING));
                continue;
            }
            if (!filter.allowsPart(key)) {
                skippedFilter++;
                out.add(insertOf(draft, null, NAME_FILTERED, GRID_PENDING));
                continue;
            }
            foundInAgg.add(key);
            stamped++;
            out.add(insertOf(draft, key, NAME_OK, GRID_MATCH));
        }

        List<String> warns = buildFilterWarns(filter, foundInAgg);
        return new AggResult(
                List.copyOf(out),
                stamped,
                skippedFilter,
                ambiguous,
                List.copyOf(warns),
                List.copyOf(problems));
    }

    /**
     * Legacy: штамп stcKey на Row ∈ AGG ∩ filter.
     *
     * @deprecated use {@link #stampAggRows}
     */
    @Deprecated
    public static Result stamp(
            List<ImpIpgLoadMonfRow> input,
            List<ImpIpgLoadMonfAgg> aggWindows,
            Map<String, Integer> nameToKey,
            Set<String> ambiguousNames,
            MonfStcFilterProfile filter) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(aggWindows, "aggWindows");
        Objects.requireNonNull(nameToKey, "nameToKey");
        Objects.requireNonNull(ambiguousNames, "ambiguousNames");
        Objects.requireNonNull(filter, "filter");

        int stamped = 0;
        int skippedFilter = 0;
        int ambiguous = 0;
        Set<Integer> foundInAgg = new HashSet<>();
        List<String> problems = new ArrayList<>();
        List<ImpIpgLoadMonfRow> out = new ArrayList<>(input.size());

        for (ImpIpgLoadMonfRow row : input) {
            Integer excelRow = row.iilmrExcelRow();
            if (excelRow == null || !excelRowInAgg(aggWindows, excelRow)) {
                out.add(clearStcIfPresent(row));
                continue;
            }
            String name = row.iilmrName();
            if (name == null || name.isBlank()) {
                out.add(clearStcIfPresent(row));
                continue;
            }
            String trimmed = name.trim();
            String norm = MonfCostNamedRoleFix.normalizeName(trimmed);
            if (ambiguousNames.contains(norm) || ambiguousNames.contains(trimmed)) {
                ambiguous++;
                problems.add("B1 row " + excelRow + " имя «" + trimmed + "»: несколько stcKey");
                out.add(clearStcIfPresent(row));
                continue;
            }
            Integer key = nameToKey.get(norm);
            if (key == null) {
                key = nameToKey.get(trimmed);
            }
            if (key == null) {
                out.add(clearStcIfPresent(row));
                continue;
            }
            if (!filter.allowsPart(key)) {
                skippedFilter++;
                out.add(clearStcIfPresent(row));
                continue;
            }
            foundInAgg.add(key);
            stamped++;
            out.add(withStc(row, key, ROLE_COST));
        }

        return new Result(
                List.copyOf(out),
                stamped,
                skippedFilter,
                ambiguous,
                List.copyOf(buildFilterWarns(filter, foundInAgg)),
                List.copyOf(problems));
    }

    /**
     * Сброс cost-штампа на Row (AggRow — источник правды).
     */
    public static ImpIpgLoadMonfRow clearCostStamp(ImpIpgLoadMonfRow row) {
        return clearStcIfPresent(row);
    }

    /**
     * Строка Excel ∈ union(AGG).
     */
    public static boolean excelRowInAgg(List<ImpIpgLoadMonfAgg> aggs, int excelRow) {
        for (ImpIpgLoadMonfAgg agg : aggs) {
            if (excelRow >= agg.iilmaStart() && excelRow <= agg.iilmaEnd()) {
                return true;
            }
        }
        return false;
    }

    private static List<String> buildFilterWarns(MonfStcFilterProfile filter, Set<Integer> foundInAgg) {
        return missingFilterKeyWarns(filter, foundInAgg);
    }

    /**
     * WARN: ключ фильтра PART не найден среди stamped AggRow (после AUTO/MANUAL).
     */
    public static List<String> missingFilterKeyWarns(
            MonfStcFilterProfile filter, Set<Integer> foundInAgg) {
        List<String> warns = new ArrayList<>();
        Set<Integer> whitelist = filter.effectivePartWhitelist();
        if (!whitelist.isEmpty()) {
            Set<Integer> missing = new LinkedHashSet<>(whitelist);
            if (foundInAgg != null) {
                missing.removeAll(foundInAgg);
            }
            for (Integer key : missing) {
                warns.add("В фильтре нет в AGG: stcKey=" + key);
            }
        }
        return warns;
    }

    private static ImpIpgLoadMonfAggRowInsert insertOf(
            AggDraft draft, Integer stcKey, String nameStatus, String gridStatus) {
        return ImpIpgLoadMonfAggRowInsert.auto(
                draft.monfKey(),
                draft.aggKey(),
                draft.excelRow(),
                draft.name(),
                draft.code(),
                draft.limYear(),
                stcKey,
                nameStatus,
                gridStatus,
                draft.months(),
                draft.role());
    }

    private static ImpIpgLoadMonfRow withStc(ImpIpgLoadMonfRow row, int stcKey, String role) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), stcKey, row.iilmrIpgPn(), row.iilmrOgKey(),
                role, row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }

    private static ImpIpgLoadMonfRow clearStcIfPresent(ImpIpgLoadMonfRow row) {
        if (row.iilmrStcKey() == null
                && !ROLE_COST.equals(row.iilmrRole())
                && !MonfCostPartBinder.ROLE_COST_FILTERED.equals(row.iilmrRole())) {
            return row;
        }
        String role = row.iilmrRole();
        if (ROLE_COST.equals(role) || MonfCostPartBinder.ROLE_COST_FILTERED.equals(role)) {
            role = "PENDING";
        }
        if (row.iilmrStcKey() == null && Objects.equals(role, row.iilmrRole())) {
            return row;
        }
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), null, row.iilmrIpgPn(), row.iilmrOgKey(),
                role, row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }
}
