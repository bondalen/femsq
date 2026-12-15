package com.femsq.web.ipg.excel;

import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoad;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgMonfCoverageResult;
import com.femsq.database.model.ImpIpgMonfCoverageRow;
import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgUtPlP;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.IpgLeavesService;
import com.femsq.database.service.IpgUtPlService;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * Покрытие LdM Rslt (§6.11 / §6.11.5): все {@code ipgPn} ИП vs UtPlP сессии Monf (вариант A).
 *
 * <p>Read-only; lazy. Зерно: listPns + UtPlP + {@code sumLmMnByPlan} (без N+1).
 * Pass на чтении — строгое равенство после {@code roundMln} (ε_q только на write).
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

    private static final int ST_TOTAL = 212;
    private static final int ST_WRK = 195;
    private static final int ST_EQU = 172;
    private static final int ST_OTH = 187;

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadService loadService;
    private final IpgUtPlService utPlService;
    private final IpgLeavesService leavesService;

    public ImpIpgLoadMonfCoverageService(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadService loadService,
            IpgUtPlService utPlService,
            IpgLeavesService leavesService) {
        this.monfService = Objects.requireNonNull(monfService, "monfService");
        this.loadService = Objects.requireNonNull(loadService, "loadService");
        this.utPlService = Objects.requireNonNull(utPlService, "utPlService");
        this.leavesService = Objects.requireNonNull(leavesService, "leavesService");
    }

    /**
     * Строит зерно покрытия для Monf (нужен {@code iilmUtPl}).
     *
     * @param monfKey ключ Monf
     * @return полное зерно + сводка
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
        Map<Integer, IpgUtPlP> utByPn = indexMainUtPlP(utPlService.listUtPlPByPlan(utPlKey));
        Map<Integer, Map<Integer, BigDecimal>> lmByPlPn = utPlService.sumLmMnByPlan(utPlKey);

        List<ImpIpgMonfCoverageRow> rows = new ArrayList<>(points.size());
        int covered = 0;
        int missing = 0;
        int ok = 0;
        int delta = 0;
        int sitePass = 0;

        for (IpgPn pn : points) {
            IpgUtPlP ut = utByPn.get(pn.ipgpKey());
            BigDecimal sm = FemsqMoney.roundMln(pn.ipgpSmTtl());
            String code = pn.cstAgPnCode() == null || pn.cstAgPnCode().isBlank()
                    ? ("#" + pn.ipgpKey())
                    : pn.cstAgPnCode().trim();
            String name = pn.cstAgPnCstName() == null ? "" : pn.cstAgPnCstName().trim();
            String schemeName = pn.ipgpShName() == null ? "" : pn.ipgpShName().trim();

            if (ut == null) {
                missing++;
                rows.add(new ImpIpgMonfCoverageRow(
                        pn.ipgpKey(), code, name, pn.ipgpSh(), schemeName,
                        sm, null, null, sm, STATUS_MISSING,
                        null, null, null, null, false));
                continue;
            }
            covered++;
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
            BigDecimal s195 = FemsqMoney.roundMln(stcSums.get(ST_WRK));
            BigDecimal s172 = FemsqMoney.roundMln(stcSums.get(ST_EQU));
            BigDecimal s187 = FemsqMoney.roundMln(stcSums.get(ST_OTH));
            BigDecimal sumParts = FemsqMoney.roundMln(
                    FemsqMoney.nz(s195).add(FemsqMoney.nz(s172)).add(FemsqMoney.nz(s187)));
            boolean hasPart = isNonZero(s195) || isNonZero(s172) || isNonZero(s187);
            boolean axisT = exactEqual(sum212, lim);
            Boolean axisC = hasPart ? exactEqual(sum212, sumParts) : null;
            boolean pass = smOk && axisT && (axisC == null || axisC);
            if (pass) {
                sitePass++;
            }

            rows.add(new ImpIpgMonfCoverageRow(
                    pn.ipgpKey(), code, name, pn.ipgpSh(), schemeName,
                    sm, ut.iuplpKey(), lim, diff, status,
                    sum212, sumParts, axisT, axisC, pass));
        }

        final int missingF = missing;
        final int okF = ok;
        final int deltaF = delta;
        final int sitePassF = sitePass;
        final int rowCount = rows.size();
        log.info(() -> "coverage monf=" + monfKey
                + " ipg=" + ipgKey
                + " utPl=" + utPlKey
                + " rows=" + rowCount
                + " missing=" + missingF
                + " ok=" + okF
                + " delta=" + deltaF
                + " sitePass=" + sitePassF);
        return new ImpIpgMonfCoverageResult(
                monfKey, utPlKey, ipgKey,
                rowCount, covered, missing, ok, delta, sitePass,
                List.copyOf(rows));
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

    /** Равенство доменного кванта (после roundMln). */
    static boolean exactEqual(BigDecimal a, BigDecimal b) {
        BigDecimal left = FemsqMoney.roundMln(a);
        BigDecimal right = FemsqMoney.roundMln(b);
        return FemsqMoney.nz(left).compareTo(FemsqMoney.nz(right)) == 0;
    }

    private static boolean isNonZero(BigDecimal v) {
        BigDecimal r = FemsqMoney.roundMln(v);
        return r != null && r.compareTo(BigDecimal.ZERO) != 0;
    }
}
