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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * Sum compare / G-ip / PART после MERGE Monf (C2 §6.7 · §6.9.1.8).
 *
 * <p>Access {@code ipgLdM_rslt}: Sm − UtPlLim. Ось T (Σ LmMn@212 ≟ UtPlLim), G-ip (ΣM ≟ Sm),
 * PART (excel lim ≟ Σ LmMn@stc), ось C (212 ≟ 195+172+187 где части есть) — без silent fix.
 */
@Service
public class ImpIpgLoadMonfCompareService {

    private static final Logger log = Logger.getLogger(ImpIpgLoadMonfCompareService.class.getName());
    private static final int ST_TOTAL = 212;
    private static final int ST_WRK = 195;
    private static final int ST_EQU = 172;
    private static final int ST_OTH = 187;

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadService loadService;
    private final ImpIpgLoadMonfStagingService stagingService;
    private final IpgUtPlService utPlService;
    private final IpgLeavesService leavesService;

    public ImpIpgLoadMonfCompareService(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadService loadService,
            ImpIpgLoadMonfStagingService stagingService,
            IpgUtPlService utPlService,
            IpgLeavesService leavesService) {
        this.monfService = Objects.requireNonNull(monfService, "monfService");
        this.loadService = Objects.requireNonNull(loadService, "loadService");
        this.stagingService = Objects.requireNonNull(stagingService, "stagingService");
        this.utPlService = Objects.requireNonNull(utPlService, "utPlService");
        this.leavesService = Objects.requireNonNull(leavesService, "leavesService");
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
            BigDecimal sum212 = FemsqMoney.roundMln(utPlService.sumLmMn212(header.iuplpKey()));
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

            BigDecimal s195 = utPlService.sumLmMnAtStc(header.iuplpKey(), ST_WRK);
            BigDecimal s172 = utPlService.sumLmMnAtStc(header.iuplpKey(), ST_EQU);
            BigDecimal s187 = utPlService.sumLmMnAtStc(header.iuplpKey(), ST_OTH);
            boolean hasPart = isNonZero(s195) || isNonZero(s172) || isNonZero(s187);
            if (hasPart) {
                axisCChecked++;
                AggAxisResult axisC = AggAxis.reconcileMln(sum212, s195, s172, s187);
                boolean cOk = axisC.kind() != AggAxisKind.BLOCK;
                if (cOk) {
                    axisCOk++;
                } else {
                    axisCLog.add("axisC BLOCK pn=" + pnKey + " " + code
                            + " δ=" + plain(axisC.deltaBefore()));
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
            BigDecimal dbSum = FemsqMoney.roundMln(
                    utPlService.sumLmMnAtStc(plPn, part.iilmrStcKey()));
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

        ImpIpgLoadLogContext logCtx = new ImpIpgLoadLogContext(monfKey);
        ImpIpgMonfStageLog.Frame frame = ImpIpgMonfStageLog.begin(
                logCtx, Stage.COMPARE, monfLabel(monf), false, monf.iilmResults());
        String root = frame.activeSpanId();
        String cmpSpan = logCtx.beginSpan(INFO, COMPARE, COMPARE_START, "Сверка сумм с годовым планом");
        logCtx.append(SUCCESS, COMPARE, COMPARE_STATS,
                "пунктов=" + rows.size()
                        + " · ось T ok=" + axisTOk
                        + " · лимит Excel ok=" + excelOk
                        + " · G-ip ok=" + gipOk
                        + " · PART " + partOk + "/" + parts.writers().size()
                        + " · ось C " + axisCOk + "/" + axisCChecked);
        logCtx.append(INFO, COMPARE, COMPARE_STATS, compareTableHtml(rows));
        if (!partLog.isEmpty()) {
            logCtx.append(WARNING, COMPARE, COMPARE_STATS,
                    "PART mismatches (" + partLog.size() + "):");
            int shown = Math.min(partLog.size(), 40);
            for (int i = 0; i < shown; i++) {
                logCtx.append(WARNING, COMPARE, COMPARE_STATS,
                        ImpIpgLoadLogContext.esc(partLog.get(i)));
            }
        }
        if (!axisCLog.isEmpty()) {
            for (String line : axisCLog) {
                logCtx.append(WARNING, COMPARE, COMPARE_STATS, ImpIpgLoadLogContext.esc(line));
            }
        }
        logCtx.endSpan(cmpSpan, SUCCESS, COMPARE, COMPARE_END, "Сверка сумм завершена");
        ImpIpgMonfStageLog.endActive(
                logCtx,
                root,
                SUCCESS,
                MONF_END,
                "Сверка: по лимиту " + excelOk + "/" + rows.size()
                        + " · PART " + partOk + "/" + parts.writers().size()
                        + (axisCChecked > 0 ? " · ось C " + axisCOk + "/" + axisCChecked : ""),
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
        log.info(() -> "compareMonf monf=" + monfKey + " rows=" + rowFinal
                + " axisT=" + axisFinal + " excel=" + excelFinal + " gip=" + gipFinal
                + " part=" + partOkFinal + "/" + partCountFinal
                + " axisC=" + axisCOkFinal + "/" + axisCCheckedFinal);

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

    private static String compareTableHtml(List<ImpIpgMonfCompareRow> rows) {
        StringBuilder html = new StringBuilder();
        html.append("<table border=\"1\" cellpadding=\"3\"><thead><tr>")
                .append("<th>code</th><th>pn</th><th>excel</th><th>utPl</th><th>ΣM212</th>")
                .append("<th>Sm</th><th>Sm−UtPl</th><th>T</th><th>Ex</th><th>G-ip</th>")
                .append("</tr></thead><tbody>");
        for (ImpIpgMonfCompareRow row : rows) {
            html.append("<tr>")
                    .append("<td>").append(ImpIpgLoadLogContext.esc(row.code())).append("</td>")
                    .append("<td>").append(row.ipgpKey()).append("</td>")
                    .append("<td>").append(plain(row.excelLim())).append("</td>")
                    .append("<td>").append(plain(row.utPlLim())).append("</td>")
                    .append("<td>").append(plain(row.sumLm212())).append("</td>")
                    .append("<td>").append(plain(row.smTtl())).append("</td>")
                    .append("<td>").append(plain(row.diffSm())).append("</td>")
                    .append("<td>").append(row.axisTOk() ? "OK" : "δ").append("</td>")
                    .append("<td>").append(row.excelOk() ? "OK" : "δ").append("</td>")
                    .append("<td>").append(row.gipOk() ? "OK" : "δ").append("</td>")
                    .append("</tr>");
        }
        html.append("</tbody></table>");
        return html.toString();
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
