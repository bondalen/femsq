package com.femsq.database.service;

import com.femsq.database.dao.RaPeriodDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.RaPeriod;
import com.femsq.database.model.RaPeriodMonthLookup;
import com.femsq.database.model.RaPeriodSender;
import com.femsq.database.model.RaPeriodYearLookup;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Реализация {@link RaPeriodService}.
 */
public class DefaultRaPeriodService implements RaPeriodService {

    private static final Logger log = Logger.getLogger(DefaultRaPeriodService.class.getName());

    private final RaPeriodDao raPeriodDao;

    /**
     * @param raPeriodDao DAO
     */
    public DefaultRaPeriodService(RaPeriodDao raPeriodDao) {
        this.raPeriodDao = Objects.requireNonNull(raPeriodDao, "raPeriodDao");
    }

    @Override
    public List<RaPeriod> list() {
        return raPeriodDao.findAll();
    }

    @Override
    public List<RaPeriod> getLookups() {
        return list();
    }

    @Override
    public Optional<RaPeriod> get(int key) {
        return raPeriodDao.findByKey(key);
    }

    @Override
    public RaPeriod create(int y, int m, String p) {
        String trimmed = requireP(p);
        assertNoDuplicate(y, m, trimmed, null);
        log.info(() -> "createRaPeriod y=" + y + " m=" + m + " p=" + trimmed);
        return raPeriodDao.insert(y, m, trimmed);
    }

    @Override
    public RaPeriod update(int key, int y, int m, String p) {
        String trimmed = requireP(p);
        if (raPeriodDao.findByKey(key).isEmpty()) {
            throw new DaoException("Период не найден: " + key);
        }
        assertNoDuplicate(y, m, trimmed, key);
        log.info(() -> "updateRaPeriod key=" + key);
        return raPeriodDao.update(key, y, m, trimmed);
    }

    @Override
    public boolean delete(int key) {
        int raCount = raPeriodDao.countRaByPeriod(key);
        int rcCount = raPeriodDao.countRaChangeByPeriod(key);
        if (raCount > 0 || rcCount > 0) {
            throw new DaoException(
                    "Нельзя удалить период "
                            + key
                            + ": есть ссылки ra="
                            + raCount
                            + ", ra_change="
                            + rcCount);
        }
        log.info(() -> "deleteRaPeriod key=" + key);
        return raPeriodDao.delete(key);
    }

    @Override
    public List<RaPeriodYearLookup> yearLookups() {
        return raPeriodDao.findYearLookups();
    }

    @Override
    public List<RaPeriodMonthLookup> monthLookups() {
        return raPeriodDao.findMonthLookups();
    }

    @Override
    public List<RaPeriodSender> senders(int periodKey) {
        return raPeriodDao.findSendersByPeriod(periodKey);
    }

    private void assertNoDuplicate(int y, int m, String p, Integer excludeKey) {
        if (raPeriodDao.existsDuplicate(y, m, p, excludeKey)) {
            throw new DaoException(
                    "Период с тем же годом/месяцем/подписью уже есть (y="
                            + y
                            + ", m="
                            + m
                            + ", p="
                            + p
                            + ")");
        }
    }

    static String requireP(String p) {
        if (p == null || p.isBlank()) {
            throw new DaoException("Подпись периода (p) не может быть пустой");
        }
        return p.trim();
    }
}
