package com.femsq.database.service;

import com.femsq.database.dao.ImpIpgLoadMonfDao;
import com.femsq.database.dao.ImpIpgLoadMonfRowDao;
import com.femsq.database.dao.ImpIpgLoadMonfShDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Реализация {@link ImpIpgLoadMonfStagingService}.
 */
public class DefaultImpIpgLoadMonfStagingService implements ImpIpgLoadMonfStagingService {

    private static final Logger log = Logger.getLogger(DefaultImpIpgLoadMonfStagingService.class.getName());

    private final ImpIpgLoadMonfDao monfDao;
    private final ImpIpgLoadMonfShDao shDao;
    private final ImpIpgLoadMonfRowDao rowDao;

    public DefaultImpIpgLoadMonfStagingService(
            ImpIpgLoadMonfDao monfDao,
            ImpIpgLoadMonfShDao shDao,
            ImpIpgLoadMonfRowDao rowDao) {
        this.monfDao = Objects.requireNonNull(monfDao, "monfDao");
        this.shDao = Objects.requireNonNull(shDao, "shDao");
        this.rowDao = Objects.requireNonNull(rowDao, "rowDao");
    }

    @Override
    public List<ImpIpgLoadMonfSh> listShByMonf(int monfKey) {
        requireMonf(monfKey);
        return shDao.findByMonf(monfKey);
    }

    @Override
    public Optional<ImpIpgLoadMonfSh> getSh(int iilmsKey) {
        return shDao.findByKey(iilmsKey);
    }

    @Override
    public ImpIpgLoadMonfSh createSh(
            int monfKey, int schemeKey, int num, int startRow, int endRow, String note) {
        requireMonf(monfKey);
        log.info(() -> "createSh monf=" + monfKey + " scheme=" + schemeKey
                + " rows=" + startRow + ".." + endRow);
        return shDao.insert(monfKey, schemeKey, num, startRow, endRow, note);
    }

    @Override
    public ImpIpgLoadMonfSh updateSh(
            int iilmsKey, int schemeKey, int num, int startRow, int endRow, String note) {
        return shDao.update(iilmsKey, schemeKey, num, startRow, endRow, note);
    }

    @Override
    public boolean deleteSh(int iilmsKey) {
        rowDao.deleteBySh(iilmsKey);
        return shDao.delete(iilmsKey);
    }

    @Override
    public List<ImpIpgLoadMonfRow> listRowsByMonf(int monfKey) {
        requireMonf(monfKey);
        return rowDao.findByMonf(monfKey);
    }

    @Override
    public List<ImpIpgLoadMonfRow> listRowsBySh(int shKey) {
        return rowDao.findBySh(shKey);
    }

    @Override
    public Optional<ImpIpgLoadMonfRow> getRow(int iilmrKey) {
        return rowDao.findByKey(iilmrKey);
    }

    @Override
    public ImpIpgLoadMonfRow createRow(
            int monfKey,
            int shKey,
            int excelRow,
            String code,
            String name,
            BigDecimal limYear,
            BigDecimal[] quarters,
            BigDecimal[] months,
            String role,
            String note) {
        requireMonf(monfKey);
        shDao.findByKey(shKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonfSh не найден: " + shKey));
        return rowDao.insert(monfKey, shKey, excelRow, code, name, limYear, quarters, months, role, note);
    }

    @Override
    public ImpIpgLoadMonfRow updateRow(ImpIpgLoadMonfRow row) {
        return rowDao.update(row);
    }

    @Override
    public boolean deleteRow(int iilmrKey) {
        return rowDao.delete(iilmrKey);
    }

    @Override
    public int clearRowsByMonf(int monfKey) {
        requireMonf(monfKey);
        return rowDao.deleteByMonf(monfKey);
    }

    private void requireMonf(int monfKey) {
        monfDao.findByKey(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
    }
}
