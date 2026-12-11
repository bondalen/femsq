package com.femsq.web.ipg.excel;

import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoad;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgSh;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.IpgLeavesService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * Загрузка данных и селектор корзин 2/4 (C2 §6.6.9.13.1).
 */
@Service
public class MonfPassportBasketsService {

    private static final Logger log = Logger.getLogger(MonfPassportBasketsService.class.getName());

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadService loadService;
    private final ImpIpgLoadMonfStagingService stagingService;
    private final IpgLeavesService leavesService;

    /**
     * @param monfService     заголовок Monf
     * @param loadService     сессия load → ipg
     * @param stagingService  строки staging
     * @param leavesService   пункты ИП
     */
    public MonfPassportBasketsService(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadService loadService,
            ImpIpgLoadMonfStagingService stagingService,
            IpgLeavesService leavesService) {
        this.monfService = monfService;
        this.loadService = loadService;
        this.stagingService = stagingService;
        this.leavesService = leavesService;
    }

    /**
     * Строит корзины 2 и 4 для Monf после ProgPrep.
     *
     * @param monfKey ключ {@code impIpgLoadMonf}
     * @return селекторы корзин
     */
    public MonfPassportBaskets.Result load(int monfKey) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        ImpIpgLoad load = loadService.getLoad(monf.iilmLoad())
                .orElseThrow(() -> new DaoException("impIpgLoad не найден: " + monf.iilmLoad()));
        int ipgKey = load.iilIpg();
        List<ImpIpgLoadMonfRow> rows = stagingService.listRowsByMonf(monfKey);
        List<IpgPn> points = leavesService.listPns(ipgKey);
        Map<Integer, Integer> monfShToScheme = new HashMap<>();
        for (ImpIpgLoadMonfSh sh : stagingService.listShByMonf(monfKey)) {
            monfShToScheme.put(sh.iilmsKey(), sh.iilmsScheme());
        }
        Map<Integer, String> schemeNames = new HashMap<>();
        for (IpgSh sh : leavesService.listSh()) {
            if (sh.ipgsNm() != null && !sh.ipgsNm().isBlank()) {
                schemeNames.put(sh.ipgsKey(), sh.ipgsNm().trim());
            }
        }
        for (IpgPn pn : points) {
            if (pn.ipgpShName() != null && !pn.ipgpShName().isBlank()) {
                schemeNames.putIfAbsent(pn.ipgpSh(), pn.ipgpShName().trim());
            }
        }
        log.info(() -> "passportBaskets monf=" + monfKey + " ipg=" + ipgKey
                + " rows=" + rows.size() + " pns=" + points.size()
                + " sh=" + monfShToScheme.size());
        return MonfPassportBaskets.build(
                monfKey, ipgKey, rows, points, monfShToScheme, schemeNames);
    }
}
