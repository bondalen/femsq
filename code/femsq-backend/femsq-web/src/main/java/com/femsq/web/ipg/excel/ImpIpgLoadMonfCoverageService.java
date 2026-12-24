package com.femsq.web.ipg.excel;

import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoad;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgLoadMonfAggRow;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import com.femsq.database.model.ImpIpgMonfCoverageAgShRow;
import com.femsq.database.model.ImpIpgMonfCoverageAgentTotals;
import com.femsq.database.model.ImpIpgMonfCoverageResult;
import com.femsq.database.model.ImpIpgMonfCoverageRow;
import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgUtPlP;
import com.femsq.database.model.IpgUtPlPnLmMnCell;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.IpgLeavesService;
import com.femsq.database.service.IpgUtPlService;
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
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * Покрытие LdM Rslt (§6.11 / §6.11.5–.6 / §6.11.9.3): все {@code ipgPn} ИП vs UtPlP сессии Monf
 * (вариант A) + сводка агент×схема (Access {@code ipgLdMnRsltGrAgSh}) + блок итогов агента.
 *
 * <p>Read-only; lazy. Зерно: listPns + UtPlP + {@code sumLmMnByPlan} (без N+1).
 * Pass на чтении — равенство после {@code roundMln} с допуском {@code |δ|≤ε_q}.
 * Taxonomy failClass + контур N_excel ({@code inExcel} из ROOT staging).
 *
 * <p>Ось C в {@code sitePass}: только при закрытом фильтре сложения (TRIPLET или профиль
 * с ролями SUM). Голый ALL и плоский список без ролей не валят зачёт осью C.
 */
@Service
public class ImpIpgLoadMonfCoverageService {

    private static final Logger log = Logger.getLogger(ImpIpgLoadMonfCoverageService.class.getName());

    /** Нет строки UtPlP (дыра покрытия). */
    public static final String STATUS_MISSING = "MISSING";
    /** Sm == UtPlLim после roundMln. */
    public static final String STATUS_OK = "OK";
    /** Есть UtPlP, Sm ≠ lim. */
    public static final String STATUS_DELTA = "DELTA";

    /**
     * Заглушка схемы «Не определена» (годовая ИП без схемы до LdM).
     * Access / ADR 015: после помесячных планов не должна оставаться с UtPlP.
     */
    public static final int STUB_SCHEME_KEY = 4;

    private static final int ST_TOTAL = 212;

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadService loadService;
    private final IpgUtPlService utPlService;
    private final IpgLeavesService leavesService;
    private final ImpIpgLoadMonfStagingService stagingService;
    private final MonfStcFilterResolver filterResolver;

    public ImpIpgLoadMonfCoverageService(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadService loadService,
            IpgUtPlService utPlService,
            IpgLeavesService leavesService,
            ImpIpgLoadMonfStagingService stagingService,
            MonfStcFilterResolver filterResolver) {
        this.monfService = Objects.requireNonNull(monfService, "monfService");
        this.loadService = Objects.requireNonNull(loadService, "loadService");
        this.utPlService = Objects.requireNonNull(utPlService, "utPlService");
        this.leavesService = Objects.requireNonNull(leavesService, "leavesService");
        this.stagingService = Objects.requireNonNull(stagingService, "stagingService");
        this.filterResolver = Objects.requireNonNull(filterResolver, "filterResolver");
    }

    /**
     * Строит зерно + сводку агент×схема для Monf (нужен {@code iilmUtPl}).
     *
     * @param monfKey ключ Monf
     * @return полное зерно + GrAgSh + сводка
     */
    public ImpIpgMonfCoverageResult coverage(int monfKey) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        if (monf.iilmUtPl() == null) {
            throw new DaoException("У Monf=" + monfKey + " не задан план UtPl (iilmUtPl)");
        }
        int utPlKey = monf.iilmUtPl();
        ImpIpgLoad load = loadService.getLoad(monf.iilmLoad())
                .orElseThrow(() -> new DaoException("impIpgLoad не найден: " + monf.iilmLoad()));
        int ipgKey = load.iilIpg();

        List<IpgPn> points = leavesService.listPns(ipgKey);
        List<IpgUtPlP> utHeaders = utPlService.listUtPlPByPlan(utPlKey);
        Map<Integer, IpgUtPlP> utByPn = indexMainUtPlP(utHeaders);
        Map<Integer, Map<Integer, BigDecimal>> lmByPlPn = utPlService.sumLmMnByPlan(utPlKey);
        List<IpgUtPlPnLmMnCell> lmCells = utPlService.listLmMnByPlan(utPlKey);
        List<ImpIpgLoadMonfAggRow> aggRows = stagingService.listAggRowsByMonf(monfKey);
        MonfStcFilterProfile filter = filterResolver.resolve(monf.iilmStcFilter());
        Set<Integer> partKeys = new HashSet<>(filter.effectivePartWhitelist());
        boolean axisCBlocksPass = filter.checkEnabled();
        Set<String> excelKeys = buildExcelRootKeys(monfKey);

        List<ImpIpgMonfCoverageRow> draft = new ArrayList<>(points.size());
        int covered = 0;
        int missing = 0;
        int ok = 0;
        int delta = 0;
        int sitePass = 0;
        int stubPoints = 0;
        int stubAfterPlan = 0;

        for (IpgPn pn : points) {
            IpgUtPlP ut = utByPn.get(pn.ipgpKey());
            BigDecimal sm = FemsqMoney.roundMln(pn.ipgpSmTtl());
            String code = pn.cstAgPnCode() == null || pn.cstAgPnCode().isBlank()
                    ? ("#" + pn.ipgpKey())
                    : pn.cstAgPnCode().trim();
            String name = pn.cstAgPnCstName() == null ? "" : pn.cstAgPnCstName().trim();
            String agentName = normalizeAgentName(pn.cstAgPnOgName());
            String schemeName = pn.ipgpShName() == null ? "" : pn.ipgpShName().trim();
            boolean stub = pn.ipgpSh() == STUB_SCHEME_KEY;
            boolean inExcel = excelKeys.contains(MonfCoverageFailTaxonomy.excelKey(code, pn.ipgpSh()));
            if (stub) {
                stubPoints++;
            }

            if (ut == null) {
                missing++;
                draft.add(new ImpIpgMonfCoverageRow(
                        pn.ipgpKey(), code, name, agentName, pn.ipgpSh(), schemeName,
                        sm, null, null, sm, STATUS_MISSING,
                        null, null, null, null, false, null, inExcel));
                continue;
            }
            covered++;
            if (stub) {
                stubAfterPlan++;
            }
            BigDecimal lim = FemsqMoney.roundMln(ut.iuplpLim());
            BigDecimal diff = diff(sm, lim);
            boolean smOk = exactEqual(sm, lim);
            String status = smOk ? STATUS_OK : STATUS_DELTA;
            if (smOk) {
                ok++;
            } else {
                delta++;
            }

            Map<Integer, BigDecimal> stcSums = lmByPlPn.getOrDefault(ut.iuplpKey(), Map.of());
            BigDecimal sum212 = FemsqMoney.roundMln(stcSums.get(ST_TOTAL));
            BigDecimal sumParts = filter.checkEnabled()
                    ? MonfStcAddCheck.sumSummands(filter, ST_TOTAL, stcSums)
                    : sumFilteredParts(stcSums, partKeys);
            boolean hasPart = filter.checkEnabled()
                    ? (sumParts.compareTo(BigDecimal.ZERO) != 0
                    || (sum212 != null && sum212.compareTo(BigDecimal.ZERO) != 0))
                    : hasFilteredPart(stcSums, partKeys);
            boolean axisT = exactEqual(sum212, lim);
            Boolean axisC = hasPart ? exactEqual(sum212, sumParts) : null;
            boolean pass = smOk && axisT
                    && (!axisCBlocksPass || axisC == null || axisC);
            if (pass) {
                sitePass++;
            }

            draft.add(new ImpIpgMonfCoverageRow(
                    pn.ipgpKey(), code, name, agentName, pn.ipgpSh(), schemeName,
                    sm, ut.iuplpKey(), lim, diff, status,
                    sum212, sumParts, axisT, axisC, pass, null, inExcel));
        }

        List<ImpIpgMonfCoverageRow> rows = MonfCoverageFailTaxonomy.annotate(draft);
        int excelRowCount = 0;
        int excelSitePassCount = 0;
        int excelPassportCount = 0;
        for (ImpIpgMonfCoverageRow row : rows) {
            if (row.inExcel()) {
                excelRowCount++;
                if (row.sitePass()) {
                    excelSitePassCount++;
                }
                if (MonfCoverageFailTaxonomy.PASSPORT.equals(row.failClass())) {
                    excelPassportCount++;
                }
            }
        }

        List<ImpIpgMonfCoverageAgShRow> agShRows = buildAgShRows(rows);
        ImpIpgMonfCoverageAgentTotals agentTotals = MonfAgentTotalsCoverage.build(
                aggRows, filter, utHeaders, lmCells, points, rows);

        final int missingF = missing;
        final int okF = ok;
        final int deltaF = delta;
        final int sitePassF = sitePass;
        final int stubPointsF = stubPoints;
        final int stubAfterPlanF = stubAfterPlan;
        final int rowCount = rows.size();
        final int agShCount = agShRows.size();
        final int excelRowsF = excelRowCount;
        final int excelPassF = excelSitePassCount;
        final int excelPassportF = excelPassportCount;
        final String filterLabel = filter.serialize();
        log.info(() -> "coverage monf=" + monfKey
                + " ipg=" + ipgKey
                + " utPl=" + utPlKey
                + " filter=" + filterLabel
                + " axisCBlocksPass=" + axisCBlocksPass
                + " rows=" + rowCount
                + " missing=" + missingF
                + " ok=" + okF
                + " delta=" + deltaF
                + " sitePass=" + sitePassF
                + " N_excel=" + excelRowsF
                + " excelPass=" + excelPassF
                + " excelPassport=" + excelPassportF
                + " stubSh4=" + stubPointsF
                + " stubAfterPlan=" + stubAfterPlanF
                + " agSh=" + agShCount
                + " totals=" + agentTotals.verdict());
        return new ImpIpgMonfCoverageResult(
                monfKey, utPlKey, ipgKey,
                rowCount, covered, missing, ok, delta, sitePass,
                stubPoints, stubAfterPlan,
                excelRowCount, excelSitePassCount, excelPassportCount,
                List.copyOf(rows), List.copyOf(agShRows), agentTotals);
    }

    /**
     * Пары (code, scheme) из ROOT staging Monf — контур N_excel.
     */
    private Set<String> buildExcelRootKeys(int monfKey) {
        Map<Integer, Integer> monfShToScheme = new HashMap<>();
        for (ImpIpgLoadMonfSh sh : stagingService.listShByMonf(monfKey)) {
            monfShToScheme.put(sh.iilmsKey(), sh.iilmsScheme());
        }
        Set<String> keys = new HashSet<>();
        for (ImpIpgLoadMonfRow row : stagingService.listRowsByMonf(monfKey)) {
            if (!"ROOT".equals(row.iilmrRole()) || row.iilmrCode() == null || row.iilmrCode().isBlank()) {
                continue;
            }
            if (row.iilmrMergedInto() != null) {
                continue;
            }
            Integer scheme = monfShToScheme.get(row.iilmrSh());
            if (scheme == null) {
                continue;
            }
            keys.add(MonfCoverageFailTaxonomy.excelKey(row.iilmrCode().trim(), scheme));
        }
        return keys;
    }

    /**
     * GROUP BY агент × схема (смысл Access {@code ipgLdMnRsltGrAgSh}).
     */
    static List<ImpIpgMonfCoverageAgShRow> buildAgShRows(List<ImpIpgMonfCoverageRow> rows) {
        Map<String, AgShAcc> acc = new LinkedHashMap<>();
        for (ImpIpgMonfCoverageRow row : rows) {
            String agent = normalizeAgentName(row.agentName());
            String key = agent + '\0' + row.schemeKey();
            AgShAcc a = acc.computeIfAbsent(key, k -> new AgShAcc(agent, row.schemeKey(), row.schemeName()));
            a.pointCount++;
            a.sumSm = a.sumSm.add(FemsqMoney.nz(FemsqMoney.roundMln(row.smTtl())));
            BigDecimal lim = row.utPlLim() == null
                    ? BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN)
                    : FemsqMoney.roundMln(row.utPlLim());
            a.sumLim = a.sumLim.add(FemsqMoney.nz(lim));
            if (row.iuplpKey() != null) {
                a.coveredCount++;
            } else {
                a.missingCount++;
            }
            if (row.sitePass()) {
                a.sitePassCount++;
            }
            if (a.schemeName == null || a.schemeName.isBlank()) {
                a.schemeName = row.schemeName() == null ? "" : row.schemeName();
            }
        }
        List<ImpIpgMonfCoverageAgShRow> out = new ArrayList<>(acc.size());
        for (AgShAcc a : acc.values()) {
            boolean stub = a.schemeKey == STUB_SCHEME_KEY;
            BigDecimal sumSm = FemsqMoney.roundMln(a.sumSm);
            BigDecimal sumLim = FemsqMoney.roundMln(a.sumLim);
            out.add(new ImpIpgMonfCoverageAgShRow(
                    a.agentName,
                    a.schemeKey,
                    a.schemeName == null ? "" : a.schemeName,
                    a.pointCount,
                    a.coveredCount,
                    a.missingCount,
                    a.sitePassCount,
                    sumSm,
                    sumLim,
                    FemsqMoney.roundMln(sumSm.subtract(sumLim)),
                    stub,
                    stub && a.coveredCount > 0));
        }
        out.sort(Comparator
                .comparing(ImpIpgMonfCoverageAgShRow::agentName, String.CASE_INSENSITIVE_ORDER)
                .thenComparingInt(ImpIpgMonfCoverageAgShRow::schemeKey));
        return out;
    }

    /**
     * Σ PART по профилю: ALL → все stc ≠ 212; scoped → whitelist.
     */
    static BigDecimal sumFilteredParts(
            Map<Integer, BigDecimal> stcSums, Set<Integer> partKeys) {
        BigDecimal sum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        if (stcSums == null || stcSums.isEmpty()) {
            return sum;
        }
        for (Map.Entry<Integer, BigDecimal> e : stcSums.entrySet()) {
            Integer stc = e.getKey();
            if (stc == null || stc == ST_TOTAL) {
                continue;
            }
            if (!partKeys.isEmpty() && !partKeys.contains(stc)) {
                continue;
            }
            sum = sum.add(FemsqMoney.nz(FemsqMoney.roundMln(e.getValue())));
        }
        return FemsqMoney.roundMln(sum);
    }

    static boolean hasFilteredPart(
            Map<Integer, BigDecimal> stcSums, Set<Integer> partKeys) {
        if (stcSums == null || stcSums.isEmpty()) {
            return false;
        }
        for (Map.Entry<Integer, BigDecimal> e : stcSums.entrySet()) {
            Integer stc = e.getKey();
            if (stc == null || stc == ST_TOTAL) {
                continue;
            }
            if (!partKeys.isEmpty() && !partKeys.contains(stc)) {
                continue;
            }
            if (isNonZero(e.getValue())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Main-строки плана: {@code iuplpSubAg IS NULL} (как Access Rslt для агента).
     */
    private static Map<Integer, IpgUtPlP> indexMainUtPlP(List<IpgUtPlP> headers) {
        Map<Integer, IpgUtPlP> byPn = new HashMap<>();
        for (IpgUtPlP header : headers) {
            if (header.iuplpSubAg() != null) {
                continue;
            }
            byPn.putIfAbsent(header.iuplpIpgPn(), header);
        }
        return byPn;
    }

    private static BigDecimal diff(BigDecimal sm, BigDecimal lim) {
        BigDecimal a = sm == null ? BigDecimal.ZERO : sm;
        BigDecimal b = lim == null ? BigDecimal.ZERO : lim;
        return FemsqMoney.roundMln(a.subtract(b));
    }

    /**
     * Равенство доменного кванта (после roundMln).
     * {@code |δ| ≤ ε_q} — OK (ulp после write / float; класс EPS taxonomy).
     */
    static boolean exactEqual(BigDecimal a, BigDecimal b) {
        BigDecimal left = FemsqMoney.roundMln(a);
        BigDecimal right = FemsqMoney.roundMln(b);
        BigDecimal delta = FemsqMoney.nz(left).subtract(FemsqMoney.nz(right)).abs();
        return delta.compareTo(FemsqMoney.EPS_Q_MLN) <= 0;
    }

    static String normalizeAgentName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "—";
        }
        return raw.trim();
    }

    private static boolean isNonZero(BigDecimal v) {
        BigDecimal r = FemsqMoney.roundMln(v);
        return r != null && r.compareTo(BigDecimal.ZERO) != 0;
    }

    /** Накопитель GROUP BY агент×схема. */
    private static final class AgShAcc {
        private final String agentName;
        private final int schemeKey;
        private String schemeName;
        private int pointCount;
        private int coveredCount;
        private int missingCount;
        private int sitePassCount;
        private BigDecimal sumSm = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        private BigDecimal sumLim = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);

        private AgShAcc(String agentName, int schemeKey, String schemeName) {
            this.agentName = agentName;
            this.schemeKey = schemeKey;
            this.schemeName = schemeName;
        }
    }
}
