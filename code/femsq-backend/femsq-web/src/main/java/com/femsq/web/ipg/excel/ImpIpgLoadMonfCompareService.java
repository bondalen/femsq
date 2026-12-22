package com.femsq.web.ipg.excel;

import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.COMPARE_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.COMPARE_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.COMPARE_STATS;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_END;
import static com.femsq.web.ipg.excel.ImpIpgMonfStageLog.Stage;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.SUCCESS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.WARNING;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.COMPARE;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.LOAD;

import com.femsq.database.exception.DaoException;
import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.model.ImpIpgLoad;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgMonfCompareResult;
import com.femsq.database.model.ImpIpgMonfCompareRow;
import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgUtPlPnLmMnCell;
import com.femsq.database.model.IpgUtPlP;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.IpgLeavesService;
import com.femsq.database.service.IpgUtPlService;
import com.femsq.database.util.AggAxis;
import com.femsq.database.util.AggAxisKind;
import com.femsq.database.util.AggAxisResult;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * Sum compare / G-ip / PART после MERGE Monf (C2 §6.7 · §6.9.1.8 · §6.7.x).
 *
 * <p>Access {@code ipgLdM_rslt}: Sm − UtPlLim. Ось T (Σ LmMn@212 ≟ UtPlLim), G-ip (ΣM ≟ Sm),
 * PART (excel lim ≟ Σ LmMn@stc), ось C (год), месяц×PART (∀m ΣPART==@212, pass ==0) —
 * без silent fix.
 */
@Service
public class ImpIpgLoadMonfCompareService {

    private static final Logger log = Logger.getLogger(ImpIpgLoadMonfCompareService.class.getName());
    private static final int ST_TOTAL = 212;
    private static final int ST_WRK = 195;
    private static final int ST_EQU = 172;
    private static final int ST_OTH = 187;
    /** Top-N расхождений в «Ход» (§6.10.6.4) — без полной HTML-таблицы. */
    private static final int TOP_N = 15;

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadService loadService;
    private final ImpIpgLoadMonfStagingService stagingService;
    private final IpgUtPlService utPlService;
    private final IpgLeavesService leavesService;
    private final MonfStcFilterResolver filterResolver;

    public ImpIpgLoadMonfCompareService(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadService loadService,
            ImpIpgLoadMonfStagingService stagingService,
            IpgUtPlService utPlService,
            IpgLeavesService leavesService,
            MonfStcFilterResolver filterResolver) {
        this.monfService = Objects.requireNonNull(monfService, "monfService");
        this.loadService = Objects.requireNonNull(loadService, "loadService");
        this.stagingService = Objects.requireNonNull(stagingService, "stagingService");
        this.utPlService = Objects.requireNonNull(utPlService, "utPlService");
        this.leavesService = Objects.requireNonNull(leavesService, "leavesService");
        this.filterResolver = Objects.requireNonNull(filterResolver, "filterResolver");
    }

    /**
     * Сверка UtPlP / PART плана Monf с Sm и Σ LmMn.
     *
     * @param monfKey ключ Monf ({@code iilmUtPl} обязателен)
     */
    public ImpIpgMonfCompareResult compare(int monfKey) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        if (monf.iilmUtPl() == null) {
            throw new DaoException("У Monf=" + monfKey + " не задан план UtPl (iilmUtPl)");
        }
        int utPlKey = monf.iilmUtPl();
        ImpIpgLoad load = loadService.getLoad(monf.iilmLoad())
                .orElseThrow(() -> new DaoException("impIpgLoad не найден: " + monf.iilmLoad()));
        int ipgKey = load.iilIpg();

        List<ImpIpgLoadMonfRow> staging = stagingService.listRowsByMonf(monfKey);
        Map<Integer, BigDecimal> excelByPn = excelLimByPn(staging);
        Map<Integer, IpgPn> pnByKey = indexPns(leavesService.listPns(ipgKey));
        List<IpgUtPlP> headers = utPlService.listUtPlPByPlan(utPlKey);
        Map<Integer, Integer> plPnByIpgp = new HashMap<>();
        for (IpgUtPlP header : headers) {
            plPnByIpgp.put(header.iuplpIpgPn(), header.iuplpKey());
        }
        // Один SELECT Σ(plPn,stCost) вместо N×findLmMnByPlPn (§6.10.6.4 perf)
        Map<Integer, Map<Integer, BigDecimal>> lmByPlPn = utPlService.sumLmMnByPlan(utPlKey);
        MonfStcFilterProfile filter = filterResolver.resolve(monf.iilmStcFilter());

        List<ImpIpgMonfCompareRow> rows = new ArrayList<>();
        int axisTOk = 0;
        int excelOk = 0;
        int gipOk = 0;
        int axisCOk = 0;
        int axisCChecked = 0;
        List<String> axisCLog = new ArrayList<>();

        for (IpgUtPlP header : headers) {
            int pnKey = header.iuplpIpgPn();
            IpgPn pn = pnByKey.get(pnKey);
            BigDecimal sm = pn == null ? null : FemsqMoney.roundMln(pn.ipgpSmTtl());
            String code = pn == null || pn.cstAgPnCode() == null ? ("#" + pnKey) : pn.cstAgPnCode();
            BigDecimal utLim = FemsqMoney.roundMln(header.iuplpLim());
            Map<Integer, BigDecimal> stcSums = lmByPlPn.getOrDefault(header.iuplpKey(), Map.of());
            BigDecimal sum212 = FemsqMoney.roundMln(stcSums.get(ST_TOTAL));
            BigDecimal excel = excelByPn.get(pnKey);
            BigDecimal diffSm = nz(sm).subtract(nz(utLim)).setScale(FemsqMoney.SCALE_MLN);
            boolean axisOk = withinEps(sum212, utLim);
            boolean exOk = excel == null || withinEps(excel, utLim);
            boolean gOk = withinEps(sum212, sm);
            if (axisOk) {
                axisTOk++;
            }
            if (excel != null && exOk) {
                excelOk++;
            }
            if (gOk) {
                gipOk++;
            }

            // Ось C — только при закрытом фильтре сложения; голый ALL и плоский список не валят зачёт.
            if (filter.checkEnabled()) {
                BigDecimal parts = MonfStcAddCheck.sumSummands(
                        filter, MonfStcFilterProfile.ROOT_STC, stcSums);
                boolean hasPart = parts.compareTo(BigDecimal.ZERO) != 0
                        || (sum212 != null && sum212.compareTo(BigDecimal.ZERO) != 0);
                if (hasPart) {
                    axisCChecked++;
                    AggAxisResult axisC = AggAxis.reconcileMln(
                            sum212, parts, BigDecimal.ZERO, BigDecimal.ZERO);
                    boolean cOk = axisC.kind() == AggAxisKind.OK
                            || axisC.kind() == AggAxisKind.QUANTUM_FIX;
                    if (cOk) {
                        axisCOk++;
                    } else {
                        axisCLog.add("Сумма статей не сошлась pn=" + pnKey + " " + code
                                + " δ=" + plain(axisC.deltaBefore()));
                    }
                }
            }

            rows.add(new ImpIpgMonfCompareRow(
                    code, pnKey, excel, utLim, sum212, sm, diffSm, axisOk, exOk, gOk));
        }

        MonfStagingPartWriteSelector.Result parts = MonfStagingPartWriteSelector.select(staging);
        int partOk = 0;
        List<String> partLog = new ArrayList<>();
        for (ImpIpgLoadMonfRow part : parts.writers()) {
            Integer plPn = plPnByIpgp.get(part.iilmrIpgPn());
            if (plPn == null) {
                partLog.add("PART no UtPlP pn=" + part.iilmrIpgPn()
                        + " stc=" + part.iilmrStcKey()
                        + " row=" + part.iilmrExcelRow());
                continue;
            }
            BigDecimal excelLim = FemsqMoney.roundMln(part.iilmrLimYear());
            Integer stc = part.iilmrStcKey();
            BigDecimal dbSum = FemsqMoney.roundMln(
                    stc == null ? null : lmByPlPn.getOrDefault(plPn, Map.of()).get(stc));
            if (withinEps(excelLim, dbSum)) {
                partOk++;
            } else {
                partLog.add("PART δ pn=" + part.iilmrIpgPn()
                        + " stc=" + part.iilmrStcKey()
                        + " excel=" + plain(excelLim)
                        + " ΣM=" + plain(dbSum)
                        + " row=" + part.iilmrExcelRow());
            }
        }

        // §6.7.x: ∀m ΣPART(m) == @212(m) (read pass ==0)
        Set<Integer> partKeys = new HashSet<>(filter.effectivePartWhitelist());
        List<IpgUtPlPnLmMnCell> lmCells = utPlService.listLmMnByPlan(utPlKey);
        boolean scopedForMonth = !filter.loadAll();
        MonfMonthPartAxisGate.Result monthAxis = MonfMonthPartAxisGate.evaluate(
                lmCells, partKeys, scopedForMonth);
        List<String> monthAxisLog = new ArrayList<>();
        for (MonfMonthPartAxisGate.MonthMismatch miss : monthAxis.mismatches()) {
            monthAxisLog.add(MonfMonthPartAxisGate.formatMismatch(miss));
        }

        ImpIpgLoadLogContext logCtx = new ImpIpgLoadLogContext(monfKey);
        ImpIpgMonfStageLog.Frame frame = ImpIpgMonfStageLog.begin(
                logCtx, Stage.COMPARE, monfLabel(monf), false, monf.iilmResults());
        String root = frame.activeSpanId();

        // §6.10.6.4: L1 по осям + top-N; без простыни HTML-таблицы всех строк
        int excelChecked = 0;
        for (ImpIpgMonfCompareRow row : rows) {
            if (row.excelLim() != null) {
                excelChecked++;
            }
        }
        List<String> tMiss = new ArrayList<>();
        List<String> exMiss = new ArrayList<>();
        List<String> gipMiss = new ArrayList<>();
        for (ImpIpgMonfCompareRow row : rows) {
            String base = row.code() + " pn=" + row.ipgpKey();
            if (!row.axisTOk()) {
                tMiss.add(base + " ΣM=" + plain(row.sumLm212()) + " UtPl=" + plain(row.utPlLim()));
            }
            if (row.excelLim() != null && !row.excelOk()) {
                exMiss.add(base + " Excel=" + plain(row.excelLim()) + " UtPl=" + plain(row.utPlLim()));
            }
            if (!row.gipOk()) {
                gipMiss.add(base + " ΣM=" + plain(row.sumLm212()) + " Sm=" + plain(row.smTtl()));
            }
        }

        String contourSpan = logCtx.beginSpan(INFO, COMPARE, COMPARE_START, "Контур");
        logCtx.append(INFO, COMPARE, COMPARE_STATS,
                "utPl=" + utPlKey
                        + " · UtPlP=" + headers.size()
                        + " · staging=" + staging.size()
                        + " · PART writers=" + parts.writers().size()
                        + " · filter=" + ImpIpgLoadLogContext.esc(
                        monf.iilmStcFilter() == null ? "" : monf.iilmStcFilter()));
        logCtx.endSpan(contourSpan, SUCCESS, COMPARE, COMPARE_END,
                "пунктов к сверке " + rows.size());

        appendCompareAxisSpan(
                logCtx,
                "Ось T",
                axisTOk,
                rows.size(),
                tMiss,
                "Σ LmMn@212 ≟ UtPlLim");
        appendCompareAxisSpan(
                logCtx,
                "Excel ↔ UtPl (Ex)",
                excelOk,
                excelChecked,
                exMiss,
                "limYear staging ≟ UtPlLim");
        appendCompareAxisSpan(
                logCtx,
                "G-ip",
                gipOk,
                rows.size(),
                gipMiss,
                "ΣM ≟ Sm (ipgpSmTtl)");

        boolean scopedFilter = !filter.loadAll();
        boolean partWarn = !partLog.isEmpty()
                || (filter.checkEnabled() && axisCChecked > 0 && axisCOk < axisCChecked);
        String partSpan = logCtx.beginSpan(
                partWarn ? WARNING : INFO, COMPARE, COMPARE_START, "PART / ось C");
        logCtx.append(INFO, COMPARE, COMPARE_STATS,
                "PART ok=" + partOk + "/" + parts.writers().size()
                        + " · ось C ok=" + axisCOk + "/" + axisCChecked
                        + (scopedFilter
                        ? " · scoped " + filter.serialize()
                        + " (C диагностич.; 212⊃ΣPART ожидаемо)"
                        : " · ALL (C в зачёте)"));
        appendTopN(logCtx, partLog, TOP_N);
        appendTopN(logCtx, axisCLog, TOP_N);
        logCtx.endSpan(
                partSpan,
                partWarn ? WARNING : SUCCESS,
                COMPARE,
                COMPARE_END,
                "PART " + partOk + "/" + parts.writers().size()
                        + (axisCChecked > 0 ? " · C " + axisCOk + "/" + axisCChecked : "")
                        + (scopedFilter ? " · scoped" : ""));

        boolean monthWarn = monthAxis.mismatchMonths() > 0;
        List<String> monthMiss = monthAxisLog.size() <= TOP_N
                ? monthAxisLog
                : monthAxisLog.subList(0, TOP_N);
        appendCompareAxisSpan(
                logCtx,
                "Месяц×PART (C-m)",
                monthAxis.okPlPn(),
                monthAxis.checkedPlPn(),
                monthMiss,
                "∀m ΣPART(m) == @212(m)");

        ImpIpgMonfStageLog.endActive(
                logCtx,
                root,
                SUCCESS,
                MONF_END,
                "Сверка · T " + axisTOk + "/" + rows.size()
                        + " · Ex " + excelOk + "/" + excelChecked
                        + " · G-ip " + gipOk + "/" + rows.size()
                        + " · PART " + partOk + "/" + parts.writers().size()
                        + (axisCChecked > 0 ? " · C " + axisCOk + "/" + axisCChecked : "")
                        + " · C-m " + monthAxis.okPlPn() + "/" + monthAxis.checkedPlPn()
                        + (monthWarn ? " · δm=" + monthAxis.mismatchMonths() : ""),
                Stage.COMPARE);

        String logHtml = ImpIpgMonfStageLog.persist(
                logCtx, frame, true, monfService::updateResults, monfKey, log);

        final int axisFinal = axisTOk;
        final int excelFinal = excelOk;
        final int gipFinal = gipOk;
        final int rowFinal = rows.size();
        final int partCountFinal = parts.writers().size();
        final int partOkFinal = partOk;
        final int axisCOkFinal = axisCOk;
        final int axisCCheckedFinal = axisCChecked;
        final int monthOkFinal = monthAxis.okPlPn();
        final int monthCheckedFinal = monthAxis.checkedPlPn();
        log.info(() -> "compareMonf monf=" + monfKey + " rows=" + rowFinal
                + " axisT=" + axisFinal + " excel=" + excelFinal + " gip=" + gipFinal
                + " part=" + partOkFinal + "/" + partCountFinal
                + " axisC=" + axisCOkFinal + "/" + axisCCheckedFinal
                + " monthC=" + monthOkFinal + "/" + monthCheckedFinal);

        return new ImpIpgMonfCompareResult(
                monfKey,
                utPlKey,
                ipgKey,
                rowFinal,
                axisFinal,
                excelFinal,
                gipFinal,
                partCountFinal,
                partOkFinal,
                axisCOkFinal,
                axisCCheckedFinal,
                monthOkFinal,
                monthCheckedFinal,
                List.copyOf(rows),
                logHtml);
    }

    /** Подпись файла для шапки этапа лога. */
    private static String monfLabel(ImpIpgLoadMonf monf) {
        String nm = monf.iilmNm();
        if (nm != null && !nm.isBlank()) {
            return ImpIpgLoadLogContext.esc(nm.trim());
        }
        return "#" + monf.iilmKey();
    }

    /**
     * L1 оси сверки: сводка + L2 top-N расхождений (§6.10.6.4).
     */
    private static void appendCompareAxisSpan(
            ImpIpgLoadLogContext logCtx,
            String title,
            int ok,
            int total,
            List<String> misses,
            String meaning) {
        boolean warn = total > 0 && ok < total;
        String span = logCtx.beginSpan(
                warn ? WARNING : INFO, COMPARE, COMPARE_START, title);
        logCtx.append(INFO, COMPARE, COMPARE_STATS,
                "ok=" + ok + "/" + total + " · " + ImpIpgLoadLogContext.esc(meaning));
        if (!misses.isEmpty()) {
            String detail = logCtx.beginSpan(
                    WARNING, COMPARE, COMPARE_START,
                    "Расхождения · top-" + Math.min(TOP_N, misses.size()));
            appendTopN(logCtx, misses, TOP_N);
            logCtx.endSpan(detail, WARNING, COMPARE, COMPARE_END,
                    "δ=" + misses.size());
        }
        logCtx.endSpan(
                span,
                warn ? WARNING : SUCCESS,
                COMPARE,
                COMPARE_END,
                "ok=" + ok + "/" + total);
    }

    private static void appendTopN(
            ImpIpgLoadLogContext logCtx, List<String> lines, int limit) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        int shown = Math.min(lines.size(), limit);
        for (int i = 0; i < shown; i++) {
            logCtx.append(WARNING, COMPARE, COMPARE_STATS,
                    ImpIpgLoadLogContext.esc(lines.get(i)));
        }
        if (lines.size() > shown) {
            logCtx.append(WARNING, COMPARE, COMPARE_STATS,
                    "… ещё " + (lines.size() - shown) + " строк");
        }
    }

    private static Map<Integer, BigDecimal> excelLimByPn(List<ImpIpgLoadMonfRow> staging) {
        Map<Integer, BigDecimal> map = new HashMap<>();
        MonfStagingWriteSelector.Result selected = MonfStagingWriteSelector.select(staging);
        for (ImpIpgLoadMonfRow row : selected.writers()) {
            map.put(row.iilmrIpgPn(), FemsqMoney.roundMln(row.iilmrLimYear()));
        }
        return map;
    }

    private static Map<Integer, IpgPn> indexPns(List<IpgPn> pns) {
        Map<Integer, IpgPn> map = new HashMap<>();
        for (IpgPn pn : pns) {
            map.put(pn.ipgpKey(), pn);
        }
        return map;
    }

    /**
     * |a−b| ≤ ε_q (ADR 012).
     */
    static boolean withinEps(BigDecimal a, BigDecimal b) {
        BigDecimal left = FemsqMoney.roundMln(a);
        BigDecimal right = FemsqMoney.roundMln(b);
        return FemsqMoney.nz(left).subtract(FemsqMoney.nz(right)).abs()
                .compareTo(FemsqMoney.EPS_Q_MLN) <= 0;
    }

    private static boolean isNonZero(BigDecimal v) {
        BigDecimal r = FemsqMoney.roundMln(v);
        return r != null && r.compareTo(BigDecimal.ZERO) != 0;
    }

    private static BigDecimal nz(BigDecimal v) {
        return FemsqMoney.nz(FemsqMoney.roundMln(v));
    }

    private static String plain(BigDecimal v) {
        return v == null ? "—" : v.toPlainString();
    }
}
