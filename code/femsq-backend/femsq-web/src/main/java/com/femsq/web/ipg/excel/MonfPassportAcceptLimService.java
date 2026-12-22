package com.femsq.web.ipg.excel;

import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoad;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.IpgPn;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.IpgLeavesService;
import com.femsq.database.util.AggAxisKind;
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
 * «Принять lim из ipgPn» + SE оси T + PART bind (§6.6.9.13.3).
 */
@Service
public class MonfPassportAcceptLimService {

    private static final Logger log =
            Logger.getLogger(MonfPassportAcceptLimService.class.getName());

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadService loadService;
    private final ImpIpgLoadMonfStagingService stagingService;
    private final IpgLeavesService leavesService;
    private final MonfPassportBasketsService basketsService;
    private final MonfStcFilterResolver filterResolver;

    /**
     * @param monfService     заголовок Monf
     * @param loadService     load → ipg
     * @param stagingService  staging rows
     * @param leavesService   пункты ИП
     * @param basketsService  пересчёт корзин после accept
     */
    public MonfPassportAcceptLimService(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadService loadService,
            ImpIpgLoadMonfStagingService stagingService,
            IpgLeavesService leavesService,
            MonfPassportBasketsService basketsService,
            MonfStcFilterResolver filterResolver) {
        this.monfService = monfService;
        this.loadService = loadService;
        this.stagingService = stagingService;
        this.leavesService = leavesService;
        this.basketsService = basketsService;
        this.filterResolver = Objects.requireNonNull(filterResolver, "filterResolver");
    }

    /**
     * Итог accept lim.
     */
    public record AcceptResult(
            int monfKey,
            int ipgpKey,
            int stagingRowKey,
            BigDecimal limBefore,
            BigDecimal limAfter,
            BigDecimal deltaApplied,
            Integer seMonthIndex,
            String seKind,
            int partBound,
            boolean blocked,
            String message,
            MonfPassportBaskets.Result baskets) {
    }

    /**
     * Принимает SmTtl пункта на ROOT staging: lim←SmTtl, SE месяцы, stamp ipgPn, PART.
     *
     * @param monfKey        ключ Monf
     * @param ipgpKey        пункт ИП
     * @param stagingRowKey  ключ ROOT-носителя
     */
    public AcceptResult accept(int monfKey, int ipgpKey, int stagingRowKey) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        ImpIpgLoad load = loadService.getLoad(monf.iilmLoad())
                .orElseThrow(() -> new DaoException("impIpgLoad не найден: " + monf.iilmLoad()));
        int ipgKey = load.iilIpg();

        IpgPn pn = leavesService.getPn(ipgpKey)
                .orElseThrow(() -> new DaoException("ipgPn не найден: " + ipgpKey));
        if (pn.ipgpIpg() != ipgKey) {
            throw new IllegalArgumentException(
                    "ipgPn " + ipgpKey + " не принадлежит ИП " + ipgKey);
        }

        ImpIpgLoadMonfRow staging = stagingService.getRow(stagingRowKey)
                .orElseThrow(() -> new DaoException("staging row не найден: " + stagingRowKey));
        if (staging.iilmrMonf() != monfKey) {
            throw new IllegalArgumentException("строка staging не из Monf " + monfKey);
        }
        if (!"ROOT".equals(staging.iilmrRole())
                || staging.iilmrMergedInto() != null
                || staging.iilmrStcKey() != null) {
            throw new IllegalArgumentException(
                    "accept lim только для ROOT-носителя (не donor / не cost)");
        }

        String pnCode = trim(pn.cstAgPnCode());
        String rowCode = trim(staging.iilmrCode());
        if (pnCode == null || rowCode == null || !pnCode.equals(rowCode)) {
            throw new IllegalArgumentException(
                    "код staging «" + rowCode + "» ≠ код ipgPn «" + pnCode + "»");
        }

        BigDecimal limBefore = FemsqMoney.roundMln(staging.iilmrLimYear());
        BigDecimal limAfter = FemsqMoney.roundMln(pn.ipgpSmTtl());
        if (limAfter == null) {
            throw new IllegalArgumentException("у ipgPn " + ipgpKey + " нет SmTtl");
        }

        log.info(() -> "acceptLim monf=" + monfKey + " ipgp=" + ipgpKey
                + " row=" + stagingRowKey
                + " lim " + plain(limBefore) + "→" + plain(limAfter));

        MonfAcceptLimSe.Result se = MonfAcceptLimSe.apply(staging, limAfter, ipgpKey);
        List<ImpIpgLoadMonfRow> all = new ArrayList<>(stagingService.listRowsByMonf(monfKey));
        // baseline = снимок до SE, иначе dirty пуст и lim/ipgPn не пишутся (§6.6.9.13.5)
        Map<Integer, ImpIpgLoadMonfRow> baseline = indexByKey(all);
        replaceRow(all, se.row());

        MonfBlockBoundsAssigner.Result blocks = MonfBlockBoundsAssigner.assign(all);
        MonfStcFilterProfile filter = filterResolver.resolve(monf.iilmStcFilter());
        MonfCostPartBinder.Result part = MonfCostPartBinder.bind(blocks.rows(), filter);

        List<ImpIpgLoadMonfRow> dirty = new ArrayList<>();
        for (ImpIpgLoadMonfRow row : part.rows()) {
            ImpIpgLoadMonfRow orig = baseline.get(row.iilmrKey());
            if (orig == null || !sameContent(orig, row)) {
                dirty.add(row);
            }
        }
        if (!dirty.isEmpty()) {
            stagingService.updateRowsBatch(dirty);
        }

        boolean blocked = se.kind() == AggAxisKind.BLOCK;
        String message = blocked
                ? "Lim принят, SE заблокирован (δ велик) — правьте месяцы вручную"
                : "Lim принят · " + se.logCode()
                        + (se.seMonthIndex() == null ? "" : " · M" + se.seMonthIndex());

        MonfPassportBaskets.Result baskets = basketsService.load(monfKey);
        return new AcceptResult(
                monfKey,
                ipgpKey,
                stagingRowKey,
                limBefore,
                limAfter,
                se.deltaBefore(),
                se.seMonthIndex(),
                se.logCode(),
                part.boundCount(),
                blocked,
                message,
                baskets);
    }

    private static void replaceRow(List<ImpIpgLoadMonfRow> rows, ImpIpgLoadMonfRow next) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).iilmrKey() == next.iilmrKey()) {
                rows.set(i, next);
                return;
            }
        }
        rows.add(next);
    }

    private static Map<Integer, ImpIpgLoadMonfRow> indexByKey(List<ImpIpgLoadMonfRow> rows) {
        Map<Integer, ImpIpgLoadMonfRow> map = new HashMap<>(Math.max(16, rows.size() * 2));
        for (ImpIpgLoadMonfRow row : rows) {
            map.put(row.iilmrKey(), row);
        }
        return map;
    }

    private static boolean sameContent(ImpIpgLoadMonfRow a, ImpIpgLoadMonfRow b) {
        return decimalEq(a.iilmrLimYear(), b.iilmrLimYear())
                && decimalEq(a.iilmrQ1(), b.iilmrQ1())
                && decimalEq(a.iilmrQ2(), b.iilmrQ2())
                && decimalEq(a.iilmrQ3(), b.iilmrQ3())
                && decimalEq(a.iilmrQ4(), b.iilmrQ4())
                && decimalEq(a.iilmrM01(), b.iilmrM01())
                && decimalEq(a.iilmrM02(), b.iilmrM02())
                && decimalEq(a.iilmrM03(), b.iilmrM03())
                && decimalEq(a.iilmrM04(), b.iilmrM04())
                && decimalEq(a.iilmrM05(), b.iilmrM05())
                && decimalEq(a.iilmrM06(), b.iilmrM06())
                && decimalEq(a.iilmrM07(), b.iilmrM07())
                && decimalEq(a.iilmrM08(), b.iilmrM08())
                && decimalEq(a.iilmrM09(), b.iilmrM09())
                && decimalEq(a.iilmrM10(), b.iilmrM10())
                && decimalEq(a.iilmrM11(), b.iilmrM11())
                && decimalEq(a.iilmrM12(), b.iilmrM12())
                && Objects.equals(a.iilmrIpgPn(), b.iilmrIpgPn())
                && Objects.equals(a.iilmrRole(), b.iilmrRole())
                && a.iilmrBlockHard() == b.iilmrBlockHard()
                && Objects.equals(a.iilmrBlockStart(), b.iilmrBlockStart())
                && Objects.equals(a.iilmrBlockEnd(), b.iilmrBlockEnd());
    }

    private static boolean decimalEq(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return left == right;
        }
        return left.compareTo(right) == 0;
    }

    private static String trim(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String plain(BigDecimal value) {
        return value == null ? "—" : value.toPlainString();
    }
}
