package com.femsq.database.service;

import com.femsq.database.dao.ImpIpgLoadMonfAggDao;
import com.femsq.database.dao.ImpIpgLoadMonfAggRowDao;
import com.femsq.database.dao.ImpIpgLoadMonfDao;
import com.femsq.database.dao.ImpIpgLoadMonfRowDao;
import com.femsq.database.dao.ImpIpgLoadMonfRowRevDao;
import com.femsq.database.dao.ImpIpgLoadMonfShDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoadMonfAgg;
import com.femsq.database.model.ImpIpgLoadMonfAggRow;
import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgLoadMonfRowInsert;
import com.femsq.database.model.ImpIpgLoadMonfRowRev;
import com.femsq.database.model.ImpIpgLoadMonfRowRevInsert;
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
    private final ImpIpgLoadMonfAggDao aggDao;
    private final ImpIpgLoadMonfAggRowDao aggRowDao;
    private final ImpIpgLoadMonfRowDao rowDao;
    private final ImpIpgLoadMonfRowRevDao rowRevDao;

    public DefaultImpIpgLoadMonfStagingService(
            ImpIpgLoadMonfDao monfDao,
            ImpIpgLoadMonfShDao shDao,
            ImpIpgLoadMonfAggDao aggDao,
            ImpIpgLoadMonfAggRowDao aggRowDao,
            ImpIpgLoadMonfRowDao rowDao,
            ImpIpgLoadMonfRowRevDao rowRevDao) {
        this.monfDao = Objects.requireNonNull(monfDao, "monfDao");
        this.shDao = Objects.requireNonNull(shDao, "shDao");
        this.aggDao = Objects.requireNonNull(aggDao, "aggDao");
        this.aggRowDao = Objects.requireNonNull(aggRowDao, "aggRowDao");
        this.rowDao = Objects.requireNonNull(rowDao, "rowDao");
        this.rowRevDao = Objects.requireNonNull(rowRevDao, "rowRevDao");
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
        rowRevDao.deleteBySh(iilmsKey);
        rowDao.deleteBySh(iilmsKey);
        return shDao.delete(iilmsKey);
    }

    @Override
    public List<ImpIpgLoadMonfAgg> listAggByMonf(int monfKey) {
        requireMonf(monfKey);
        return aggDao.findByMonf(monfKey);
    }

    @Override
    public Optional<ImpIpgLoadMonfAgg> getAgg(int iilmaKey) {
        return aggDao.findByKey(iilmaKey);
    }

    @Override
    public ImpIpgLoadMonfAgg createAgg(
            int monfKey, Integer schemeKey, int num, int startRow, int endRow, String note) {
        requireMonf(monfKey);
        assertUniqueAggScheme(monfKey, schemeKey, null);
        log.info(() -> "createAgg monf=" + monfKey + " scheme=" + schemeKey
                + " rows=" + startRow + ".." + endRow);
        return aggDao.insert(monfKey, schemeKey, num, startRow, endRow, note);
    }

    @Override
    public ImpIpgLoadMonfAgg updateAgg(
            int iilmaKey, Integer schemeKey, int num, int startRow, int endRow, String note) {
        ImpIpgLoadMonfAgg existing = aggDao.findByKey(iilmaKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonfAgg не найден: " + iilmaKey));
        assertUniqueAggScheme(existing.iilmaMonf(), schemeKey, iilmaKey);
        return aggDao.update(iilmaKey, schemeKey, num, startRow, endRow, note);
    }

    /**
     * ≤1 блок «в целом» ({@code scheme IS NULL}) и ≤1 блок на каждую схему Monf (C2 §6.6.9.11).
     *
     * @param monfKey    ключ Monf
     * @param schemeKey  схема или {@code null} («в целом по агенту»)
     * @param excludeKey PK обновляемого окна (или {@code null} при create)
     */
    private void assertUniqueAggScheme(int monfKey, Integer schemeKey, Integer excludeKey) {
        for (ImpIpgLoadMonfAgg existing : aggDao.findByMonf(monfKey)) {
            if (excludeKey != null && existing.iilmaKey() == excludeKey) {
                continue;
            }
            boolean same = (schemeKey == null && existing.iilmaScheme() == null)
                    || (schemeKey != null && schemeKey.equals(existing.iilmaScheme()));
            if (same) {
                if (schemeKey == null) {
                    throw new DaoException(
                            "На Monf уже есть блок AGG «в целом по агенту» (≤1). "
                                    + "Измените существующее окно или удалите его");
                }
                throw new DaoException(
                        "На Monf уже есть блок AGG для схемы ipgsKey=" + schemeKey
                                + " (≤1 на схему). Измените существующее окно или удалите его");
            }
        }
    }

    @Override
    public boolean deleteAgg(int iilmaKey) {
        aggRowDao.deleteByAgg(iilmaKey);
        return aggDao.delete(iilmaKey);
    }

    @Override
    public List<ImpIpgLoadMonfAggRow> listAggRowsByMonf(int monfKey) {
        requireMonf(monfKey);
        return aggRowDao.findByMonf(monfKey);
    }

    @Override
    public List<ImpIpgLoadMonfAggRow> listAggRowsByAgg(int aggKey) {
        return aggRowDao.findByAgg(aggKey);
    }

    @Override
    public Optional<ImpIpgLoadMonfAggRow> findAggRow(int iilmarKey) {
        return aggRowDao.findByKey(iilmarKey);
    }

    @Override
    public int createAggRowsBatch(List<ImpIpgLoadMonfAggRowInsert> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        requireMonf(rows.get(0).monfKey());
        return aggRowDao.insertBatch(rows);
    }

    @Override
    public int clearAggRowsByMonf(int monfKey) {
        requireMonf(monfKey);
        return aggRowDao.deleteByMonf(monfKey);
    }

    @Override
    public int clearAggRowsByAgg(int aggKey) {
        return aggRowDao.deleteByAgg(aggKey);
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
    public int createRowsBatch(List<ImpIpgLoadMonfRowInsert> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        requireMonf(rows.get(0).monfKey());
        return rowDao.insertBatch(rows);
    }

    @Override
    public ImpIpgLoadMonfRow updateRow(ImpIpgLoadMonfRow row) {
        return rowDao.update(row);
    }

    @Override
    public int updateRowsBatch(List<ImpIpgLoadMonfRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        return rowDao.updateBatch(rows);
    }

    @Override
    public int updateRowsBatchStamps(List<ImpIpgLoadMonfRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        return rowDao.updateBatchStamps(rows);
    }

    @Override
    public int updateRowsBatchMeta(List<ImpIpgLoadMonfRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        return rowDao.updateBatchMeta(rows);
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

    @Override
    public List<ImpIpgLoadMonfRowRev> listRowRevsByMonf(int monfKey) {
        requireMonf(monfKey);
        return rowRevDao.findByMonf(monfKey);
    }

    @Override
    public List<ImpIpgLoadMonfRowRev> listRowRevsBySh(int shKey) {
        return rowRevDao.findBySh(shKey);
    }

    @Override
    public ImpIpgLoadMonfRowRev createRowRev(
            int monfKey,
            int shKey,
            int excelRow,
            String code,
            String name,
            BigDecimal limYear,
            BigDecimal[] quarters,
            BigDecimal[] months,
            String reason,
            String note) {
        requireMonf(monfKey);
        shDao.findByKey(shKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonfSh не найден: " + shKey));
        return rowRevDao.insert(monfKey, shKey, excelRow, code, name, limYear, quarters, months, reason, note);
    }

    @Override
    public int createRowRevsBatch(List<ImpIpgLoadMonfRowRevInsert> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        requireMonf(rows.get(0).monfKey());
        return rowRevDao.insertBatch(rows);
    }

    @Override
    public int clearRowRevsByMonf(int monfKey) {
        requireMonf(monfKey);
        return rowRevDao.deleteByMonf(monfKey);
    }

    private void requireMonf(int monfKey) {
        monfDao.findByKey(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
    }
}
