package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfAggRow;
import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import com.femsq.database.model.ImpIpgMonfCoverageAgentTotals;
import com.femsq.database.model.ImpIpgMonfCoverageAgentTotalsMonth;
import com.femsq.database.model.ImpIpgMonfCoverageAgentTotalsRow;
import com.femsq.database.model.ImpIpgMonfCoverageRow;
import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgUtPlP;
import com.femsq.database.model.IpgUtPlPnLmMnCell;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Сборка блока «Покрытие → Итоги агента»: файл · UtPl · ipgPn (C2 §6.11.9.3).
 *
 * <p>Сначала внутренняя сверка файла. Если она отказала, вердикт —
 * {@code CONTRADICTION}: план не достоверен, даже когда склад UtPl ещё от прошлого Apply.
 * Сверка с UtPl — по записанному плану, не по сырой сумме строек «Свода».
 * ipgPn — контур N_excel. Автоfix сумм нет. Класс Q не валит вердикт.
 * Строки отказа — те же, что в «Ходе» {@code 2.1.9}: период, суммы, разница.
 * Класс строки учитывает отказ структуры фильтра.
 */
public final class MonfAgentTotalsCoverage {

    /** Нет блока итогов в staging. */
    public static final String VERDICT_NO_FILE = "NO_FILE";
    /** Файл внутренне противоречив. */
    public static final String VERDICT_CONTRADICTION = "CONTRADICTION";
    /** Файл согласован, UtPl или ipgPn не равны итогам. */
    public static final String VERDICT_PLAN_MISMATCH = "PLAN_MISMATCH";
    /** Файл согласован и совпадает с UtPl / ipgPn в допуске кванта. */
    public static final String VERDICT_MATCHED = "MATCHED";

    public static final String LABEL_NO_FILE = "нет блока итогов агента";
    public static final String LABEL_CONTRADICTION = "противоречие блока итогов";
    public static final String LABEL_PLAN_MISMATCH = "план не равен итогам агента";
    public static final String LABEL_MATCHED = "итоги агента согласованы с планом";

    private MonfAgentTotalsCoverage() {
    }

    /**
     * Строит блок покрытия итогов.
     *
     * @param aggRows      staging AggRow окна агрегации
     * @param filter       фильтр записи
     * @param utHeaders    заголовки UtPlP main (без subAg)
     * @param lmCells      ячейки LmMn плана
     * @param points       пункты ИП
     * @param coverageRows зерно покрытия (для N_excel)
     */
    public static ImpIpgMonfCoverageAgentTotals build(
            List<ImpIpgLoadMonfAggRow> aggRows,
            MonfStcFilterProfile filter,
            List<IpgUtPlP> utHeaders,
            List<IpgUtPlPnLmMnCell> lmCells,
            List<IpgPn> points,
            List<ImpIpgMonfCoverageRow> coverageRows) {
        Objects.requireNonNull(filter, "filter");
        List<ImpIpgLoadMonfAggRowInsert> inserts = toInserts(aggRows);
        Map<Integer, String> names = namesOf(inserts);
        MonfAgentTotalsCheck.Result check = MonfAgentTotalsCheck.check(inserts, filter, names);
        String filterLabel = MonfAggBlocksLog.formatFilterLabel(filter);

        if (inserts.isEmpty() || check.total() == null) {
            List<String> problems = new ArrayList<>();
            problems.add(LABEL_NO_FILE);
            return new ImpIpgMonfCoverageAgentTotals(
                    VERDICT_NO_FILE,
                    LABEL_NO_FILE,
                    true,
                    check.qCount(),
                    check.aCount(),
                    check.sCount(),
                    filterLabel,
                    null,
                    List.of(),
                    List.of(),
                    List.copyOf(problems));
        }

        Set<Integer> mainPlPn = mainHeaderKeys(utHeaders);
        Map<Integer, BigDecimal> utYearByStc = sumLmByStc(lmCells, mainPlPn);
        Map<Integer, BigDecimal[]> utMonthsByStc = monthsByStc(lmCells, mainPlPn);
        BigDecimal utTotalYear = sumUtLim(utHeaders);
        IpgpYearSums ipgp = sumIpgpExcel(points, coverageRows);

        List<ImpIpgMonfCoverageAgentTotalsRow> rows = new ArrayList<>();
        ImpIpgLoadMonfAggRowInsert total = check.total();
        rows.add(rowOf(
                ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL,
                total,
                null,
                displayName(total, "Всего"),
                true,
                true,
                utTotalYear,
                utMonthsByStc.containsKey(MonfStcFilterProfile.ROOT_STC)
                        ? monthSum(utMonthsByStc.get(MonfStcFilterProfile.ROOT_STC))
                        : null,
                ipgp.absent() ? null : ipgp.ttl()));

        Map<Integer, ImpIpgLoadMonfAggRowInsert> byStc = indexCost(inserts);
        for (Integer stc : articleKeys(filter, byStc)) {
            ImpIpgLoadMonfAggRowInsert cost = byStc.get(stc);
            boolean inFilter = inFilter(filter, stc);
            boolean planAxis = planAxis(filter, stc);
            BigDecimal utMonths = utMonthsByStc.containsKey(stc)
                    ? monthSum(utMonthsByStc.get(stc))
                    : null;
            BigDecimal utYear = utYearByStc.get(stc);
            if (utYear == null) {
                utYear = utMonths;
            }
            if (!planAxis && utYear == null) {
                utYear = null;
                utMonths = null;
            }
            rows.add(rowOf(
                    ImpIpgLoadMonfAggRowInsert.ROLE_COST,
                    cost,
                    stc,
                    cost == null ? names.getOrDefault(stc, "статья " + stc) : displayName(cost, "статья " + stc),
                    inFilter,
                    planAxis,
                    utYear,
                    utMonths,
                    ipgpYearOf(ipgp, stc)));
        }

        List<ImpIpgMonfCoverageAgentTotalsMonth> months = totalMonths(
                total, utMonthsByStc.get(MonfStcFilterProfile.ROOT_STC));
        rows = applyStructureKlass(rows, check);

        List<String> problems = new ArrayList<>();
        boolean planMismatch = false;
        if (check.refused()) {
            problems.addAll(MonfAgentTotalsHodLog.refuseLines(check));
        }
        for (ImpIpgMonfCoverageAgentTotalsRow row : rows) {
            if (!planAxis(filter, row.stcKey() == null
                    ? MonfStcFilterProfile.ROOT_STC
                    : row.stcKey())
                    && !ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL.equals(row.role())) {
                continue;
            }
            if (isMismatch(row.diffFileUtPl())) {
                planMismatch = true;
                problems.add(planProblem(row, "UtPl", row.diffFileUtPl()));
            }
            if (isMismatch(row.diffFileIpgp())) {
                planMismatch = true;
                problems.add(planProblem(row, "ipgPn", row.diffFileIpgp()));
            }
        }
        for (ImpIpgMonfCoverageAgentTotalsMonth month : months) {
            if (isMismatch(month.diff())) {
                planMismatch = true;
                problems.add("Всего · месяц " + month.month()
                        + " · файл не равен UtPl · разница "
                        + mln(month.diff()));
            }
        }

        String verdict;
        String label;
        if (check.refused()) {
            verdict = VERDICT_CONTRADICTION;
            label = LABEL_CONTRADICTION;
        } else if (planMismatch) {
            verdict = VERDICT_PLAN_MISMATCH;
            label = LABEL_PLAN_MISMATCH;
        } else {
            verdict = VERDICT_MATCHED;
            label = LABEL_MATCHED;
        }

        return new ImpIpgMonfCoverageAgentTotals(
                verdict,
                label,
                check.refused(),
                check.qCount(),
                check.aCount(),
                check.sCount(),
                filterLabel,
                total.excelRow(),
                List.copyOf(rows),
                List.copyOf(months),
                List.copyOf(problems));
    }

    /**
     * Класс δ после roundMln: 0 → OK, квант → Q, иначе A; оба null → OK.
     */
    static String klassOf(BigDecimal delta) {
        if (delta == null) {
            return MonfAgentTotalsCheck.Klass.OK.name();
        }
        return MonfAgentTotalsCheck.classify(delta).name();
    }

    private static ImpIpgMonfCoverageAgentTotalsRow rowOf(
            String role,
            ImpIpgLoadMonfAggRowInsert file,
            Integer stcKey,
            String name,
            boolean inFilter,
            boolean planAxis,
            BigDecimal utPlYear,
            BigDecimal utPlMonthSum,
            BigDecimal ipgPnYear) {
        BigDecimal fileYear = file == null ? null : FemsqMoney.roundMln(file.limYear());
        BigDecimal fileMonthSum = file == null || file.monthsMissing()
                ? null
                : MonfAgentTotalsCheck.sumMonths(file.months());
        BigDecimal yearMonthsDelta = fileYear == null || fileMonthSum == null
                ? null
                : FemsqMoney.roundMln(fileYear.subtract(fileMonthSum));
        BigDecimal utYear = FemsqMoney.roundMln(utPlYear);
        BigDecimal utMonths = FemsqMoney.roundMln(utPlMonthSum);
        BigDecimal ipgp = FemsqMoney.roundMln(ipgPnYear);
        BigDecimal diffUt = planAxis ? diff(fileYear, utYear) : null;
        BigDecimal diffPn = ipgp == null ? null : diff(fileYear, ipgp);
        String klass = worst(
                klassOf(yearMonthsDelta),
                planAxis ? klassOf(diffUt) : MonfAgentTotalsCheck.Klass.OK.name(),
                ipgp == null ? MonfAgentTotalsCheck.Klass.OK.name() : klassOf(diffPn));
        if (fileYear != null && fileMonthSum == null) {
            klass = worst(klass, MonfAgentTotalsCheck.Klass.S.name());
        }
        return new ImpIpgMonfCoverageAgentTotalsRow(
                role,
                file == null ? null : file.excelRow(),
                stcKey,
                name,
                inFilter,
                fileYear,
                fileMonthSum,
                utYear,
                utMonths,
                ipgp,
                diffUt,
                diffPn,
                yearMonthsDelta,
                klass);
    }

    private static List<ImpIpgMonfCoverageAgentTotalsMonth> totalMonths(
            ImpIpgLoadMonfAggRowInsert total, BigDecimal[] utMonths) {
        List<ImpIpgMonfCoverageAgentTotalsMonth> out = new ArrayList<>(12);
        for (int i = 0; i < 12; i++) {
            BigDecimal file = total.monthsMissing() ? null : monthAt(total.months(), i);
            BigDecimal ut = utMonths == null ? BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN) : nz(utMonths[i]);
            BigDecimal delta = diff(file, ut);
            out.add(new ImpIpgMonfCoverageAgentTotalsMonth(
                    i + 1, file, ut, delta, klassOf(delta)));
        }
        return out;
    }

    private static List<Integer> articleKeys(
            MonfStcFilterProfile filter, Map<Integer, ImpIpgLoadMonfAggRowInsert> byStc) {
        Set<Integer> keys = new HashSet<>();
        Set<Integer> whitelist = filter.effectivePartWhitelist();
        if (whitelist.isEmpty()) {
            keys.addAll(byStc.keySet());
        } else {
            keys.addAll(whitelist);
        }
        keys.remove(MonfStcFilterProfile.ROOT_STC);
        List<Integer> sorted = new ArrayList<>(keys);
        sorted.sort(Comparator
                .comparing((Integer stc) -> {
                    ImpIpgLoadMonfAggRowInsert row = byStc.get(stc);
                    return row == null ? Integer.MAX_VALUE : row.excelRow();
                })
                .thenComparingInt(stc -> stc));
        return sorted;
    }

    private static boolean inFilter(MonfStcFilterProfile filter, int stc) {
        Set<Integer> whitelist = filter.effectivePartWhitelist();
        return whitelist.isEmpty() || whitelist.contains(stc);
    }

    /**
     * Ось записи: «Всего» и слагаемые SUM. «Кроме того» видны, в зачёт плана не входят.
     */
    static boolean planAxis(MonfStcFilterProfile filter, int stc) {
        if (stc == MonfStcFilterProfile.ROOT_STC) {
            return true;
        }
        if (!filter.members().isEmpty()) {
            for (MonfStcFilterProfile.Member member : filter.members()) {
                if (member.stcKey() == stc) {
                    return member.sum();
                }
            }
            return false;
        }
        if (filter.mode() == MonfStcFilterProfile.Mode.TRIPLET) {
            return MonfStcFilterProfile.TRIPLET_KEYS.contains(stc);
        }
        return true;
    }

    private static Map<Integer, ImpIpgLoadMonfAggRowInsert> indexCost(
            List<ImpIpgLoadMonfAggRowInsert> inserts) {
        Map<Integer, ImpIpgLoadMonfAggRowInsert> byStc = new LinkedHashMap<>();
        for (ImpIpgLoadMonfAggRowInsert row : inserts) {
            if (row.isAgentTotal() || row.excelRow() < 0 || row.stcKey() == null) {
                continue;
            }
            byStc.putIfAbsent(row.stcKey(), row);
        }
        return byStc;
    }

    private static List<ImpIpgLoadMonfAggRowInsert> toInserts(List<ImpIpgLoadMonfAggRow> aggRows) {
        if (aggRows == null || aggRows.isEmpty()) {
            return List.of();
        }
        List<ImpIpgLoadMonfAggRowInsert> out = new ArrayList<>(aggRows.size());
        for (ImpIpgLoadMonfAggRow row : aggRows) {
            if (row == null) {
                continue;
            }
            out.add(new ImpIpgLoadMonfAggRowInsert(
                    row.iilmarMonf(),
                    row.iilmarAgg(),
                    row.iilmarExcelRow(),
                    row.iilmarName(),
                    row.iilmarCode(),
                    row.iilmarLimYear(),
                    row.iilmarStcKey(),
                    row.iilmarNameStatus(),
                    row.iilmarGridStatus(),
                    row.iilmarStcSource(),
                    row.iilmarStcAutoKey(),
                    row.months(),
                    row.iilmarRole()));
        }
        return out;
    }

    private static Map<Integer, String> namesOf(List<ImpIpgLoadMonfAggRowInsert> inserts) {
        Map<Integer, String> names = new HashMap<>();
        for (ImpIpgLoadMonfAggRowInsert row : inserts) {
            if (row.stcKey() != null && row.name() != null && !row.name().isBlank()) {
                names.put(row.stcKey(), row.name().trim());
            }
        }
        return names;
    }

    private static Set<Integer> mainHeaderKeys(List<IpgUtPlP> headers) {
        Set<Integer> keys = new HashSet<>();
        if (headers == null) {
            return keys;
        }
        for (IpgUtPlP header : headers) {
            if (header != null && header.iuplpSubAg() == null) {
                keys.add(header.iuplpKey());
            }
        }
        return keys;
    }

    private static BigDecimal sumUtLim(List<IpgUtPlP> headers) {
        BigDecimal sum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        if (headers == null) {
            return sum;
        }
        for (IpgUtPlP header : headers) {
            if (header == null || header.iuplpSubAg() != null) {
                continue;
            }
            sum = sum.add(nz(FemsqMoney.roundMln(header.iuplpLim())));
        }
        return FemsqMoney.roundMln(sum);
    }

    private static Map<Integer, BigDecimal> sumLmByStc(
            List<IpgUtPlPnLmMnCell> cells, Set<Integer> mainPlPn) {
        Map<Integer, BigDecimal> out = new HashMap<>();
        if (cells == null) {
            return out;
        }
        for (IpgUtPlPnLmMnCell cell : cells) {
            if (cell == null || !mainPlPn.contains(cell.iuplpmPlPn())) {
                continue;
            }
            BigDecimal prev = out.getOrDefault(
                    cell.iuplpmStCost(), BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN));
            out.put(cell.iuplpmStCost(), FemsqMoney.roundMln(prev.add(nz(FemsqMoney.roundMln(cell.iuplpmLim())))));
        }
        return out;
    }

    private static Map<Integer, BigDecimal[]> monthsByStc(
            List<IpgUtPlPnLmMnCell> cells, Set<Integer> mainPlPn) {
        Map<Integer, BigDecimal[]> out = new HashMap<>();
        if (cells == null) {
            return out;
        }
        for (IpgUtPlPnLmMnCell cell : cells) {
            if (cell == null || !mainPlPn.contains(cell.iuplpmPlPn())) {
                continue;
            }
            int mn = cell.iuplpmMn();
            if (mn < 1 || mn > 12) {
                continue;
            }
            BigDecimal[] months = out.computeIfAbsent(cell.iuplpmStCost(), key -> emptyMonths());
            months[mn - 1] = FemsqMoney.roundMln(nz(months[mn - 1]).add(nz(FemsqMoney.roundMln(cell.iuplpmLim()))));
        }
        return out;
    }

    private static IpgpYearSums sumIpgpExcel(List<IpgPn> points, List<ImpIpgMonfCoverageRow> coverageRows) {
        Set<Integer> excelPn = new HashSet<>();
        if (coverageRows != null) {
            for (ImpIpgMonfCoverageRow row : coverageRows) {
                if (row != null && row.inExcel()) {
                    excelPn.add(row.ipgpKey());
                }
            }
        }
        if (excelPn.isEmpty() || points == null) {
            return IpgpYearSums.none();
        }
        BigDecimal ttl = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        BigDecimal wrk = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        BigDecimal equ = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        BigDecimal oth = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        for (IpgPn pn : points) {
            if (pn == null || !excelPn.contains(pn.ipgpKey())) {
                continue;
            }
            ttl = ttl.add(nz(FemsqMoney.roundMln(pn.ipgpSmTtl())));
            wrk = wrk.add(nz(FemsqMoney.roundMln(pn.ipgpSmWrk())));
            equ = equ.add(nz(FemsqMoney.roundMln(pn.ipgpSmEqu())));
            oth = oth.add(nz(FemsqMoney.roundMln(pn.ipgpSmOth())));
        }
        return new IpgpYearSums(
                FemsqMoney.roundMln(ttl),
                FemsqMoney.roundMln(wrk),
                FemsqMoney.roundMln(equ),
                FemsqMoney.roundMln(oth));
    }

    private static BigDecimal ipgpYearOf(IpgpYearSums ipgp, int stc) {
        if (ipgp == null || ipgp.absent()) {
            return null;
        }
        if (stc == MonfStcFilterProfile.WORK_CANON) {
            return ipgp.wrk;
        }
        if (stc == 172) {
            return ipgp.equ;
        }
        if (stc == 187) {
            return ipgp.oth;
        }
        return null;
    }

    /**
     * Отказ структуры фильтра валит «Сверку» строки родителя, даже если год равен сумме месяцев.
     */
    private static List<ImpIpgMonfCoverageAgentTotalsRow> applyStructureKlass(
            List<ImpIpgMonfCoverageAgentTotalsRow> rows,
            MonfAgentTotalsCheck.Result check) {
        Map<Integer, String> byExcel = new HashMap<>();
        for (MonfAgentTotalsCheck.Axis axis : check.refuseAxes()) {
            if (axis.kind() != MonfAgentTotalsCheck.AxisKind.PARENT_SUM
                    && axis.kind() != MonfAgentTotalsCheck.AxisKind.TOTAL_VS_ROOTS) {
                continue;
            }
            if (axis.excelRow() == null) {
                continue;
            }
            String klass = axis.klass().name();
            byExcel.merge(axis.excelRow(), klass, MonfAgentTotalsCoverage::worst);
        }
        if (byExcel.isEmpty()) {
            return rows;
        }
        List<ImpIpgMonfCoverageAgentTotalsRow> out = new ArrayList<>(rows.size());
        for (ImpIpgMonfCoverageAgentTotalsRow row : rows) {
            String structure = row.excelRow() == null ? null : byExcel.get(row.excelRow());
            if (structure == null) {
                out.add(row);
                continue;
            }
            out.add(new ImpIpgMonfCoverageAgentTotalsRow(
                    row.role(),
                    row.excelRow(),
                    row.stcKey(),
                    row.name(),
                    row.inFilter(),
                    row.fileYear(),
                    row.fileMonthSum(),
                    row.utPlYear(),
                    row.utPlMonthSum(),
                    row.ipgPnYear(),
                    row.diffFileUtPl(),
                    row.diffFileIpgp(),
                    row.yearMonthsDelta(),
                    worst(row.klass(), structure)));
        }
        return out;
    }

    private static String planProblem(
            ImpIpgMonfCoverageAgentTotalsRow row, String side, BigDecimal delta) {
        String who = ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL.equals(row.role())
                ? "Всего"
                : row.name();
        return who + " · файл не равен " + side + " · разница " + mln(delta);
    }

    private static boolean isMismatch(BigDecimal delta) {
        return delta != null && MonfAgentTotalsCheck.classify(delta) == MonfAgentTotalsCheck.Klass.A;
    }

    private static String worst(String... classes) {
        String worst = MonfAgentTotalsCheck.Klass.OK.name();
        for (String klass : classes) {
            if (rank(klass) > rank(worst)) {
                worst = klass;
            }
        }
        return worst;
    }

    private static int rank(String klass) {
        if (MonfAgentTotalsCheck.Klass.A.name().equals(klass)
                || MonfAgentTotalsCheck.Klass.S.name().equals(klass)) {
            return 3;
        }
        if (MonfAgentTotalsCheck.Klass.Q.name().equals(klass)) {
            return 1;
        }
        return 0;
    }

    private static BigDecimal diff(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return null;
        }
        return FemsqMoney.roundMln(left.subtract(right));
    }

    private static BigDecimal monthSum(BigDecimal[] months) {
        if (months == null) {
            return BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        }
        BigDecimal sum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        for (BigDecimal month : months) {
            sum = sum.add(nz(month));
        }
        return FemsqMoney.roundMln(sum);
    }

    private static BigDecimal[] emptyMonths() {
        BigDecimal[] months = new BigDecimal[12];
        for (int i = 0; i < 12; i++) {
            months[i] = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        }
        return months;
    }

    private static BigDecimal monthAt(List<BigDecimal> months, int index) {
        if (months == null || index < 0 || index >= months.size()) {
            return BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        }
        return nz(FemsqMoney.roundMln(months.get(index)));
    }

    private static BigDecimal nz(BigDecimal value) {
        BigDecimal rounded = FemsqMoney.roundMln(FemsqMoney.nz(value));
        return rounded == null ? BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN) : rounded;
    }

    private static String displayName(ImpIpgLoadMonfAggRowInsert row, String fallback) {
        if (row != null && row.name() != null && !row.name().isBlank()) {
            return row.name().trim();
        }
        return fallback;
    }

    private static String mln(BigDecimal value) {
        return MonfCdHodLog.formatMlnLog(value);
    }

    private record IpgpYearSums(
            BigDecimal ttl, BigDecimal wrk, BigDecimal equ, BigDecimal oth, boolean absent) {
        IpgpYearSums(BigDecimal ttl, BigDecimal wrk, BigDecimal equ, BigDecimal oth) {
            this(ttl, wrk, equ, oth, false);
        }

        static IpgpYearSums none() {
            return new IpgpYearSums(null, null, null, null, true);
        }
    }
}
