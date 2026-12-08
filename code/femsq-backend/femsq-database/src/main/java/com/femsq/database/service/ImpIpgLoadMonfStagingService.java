package com.femsq.database.service;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgLoadMonfRowInsert;
import com.femsq.database.model.ImpIpgLoadMonfRowRev;
import com.femsq.database.model.ImpIpgLoadMonfRowRevInsert;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Тонкий сервис staging Monf Sh/Row (C2 §6.6.3). ProgPrep — позже.
 */
public interface ImpIpgLoadMonfStagingService {

    /**
     * Диапазоны схем Monf.
     */
    List<ImpIpgLoadMonfSh> listShByMonf(int monfKey);

    /**
     * Диапазон по ключу.
     */
    Optional<ImpIpgLoadMonfSh> getSh(int iilmsKey);

    /**
     * Создать диапазон.
     */
    ImpIpgLoadMonfSh createSh(int monfKey, int schemeKey, int num, int startRow, int endRow, String note);

    /**
     * Обновить диапазон.
     */
    ImpIpgLoadMonfSh updateSh(int iilmsKey, int schemeKey, int num, int startRow, int endRow, String note);

    /**
     * Удалить диапазон, его ревизии и строки.
     */
    boolean deleteSh(int iilmsKey);

    /**
     * Строки Monf.
     */
    List<ImpIpgLoadMonfRow> listRowsByMonf(int monfKey);

    /**
     * Строки диапазона.
     */
    List<ImpIpgLoadMonfRow> listRowsBySh(int shKey);

    /**
     * Строка по ключу.
     */
    Optional<ImpIpgLoadMonfRow> getRow(int iilmrKey);

    /**
     * Вставить строку staging.
     */
    ImpIpgLoadMonfRow createRow(
            int monfKey,
            int shKey,
            int excelRow,
            String code,
            String name,
            BigDecimal limYear,
            BigDecimal[] quarters,
            BigDecimal[] months,
            String role,
            String note);

    /**
     * Пакетная вставка Row (Parse / массовый staging).
     *
     * @return число вставленных
     */
    int createRowsBatch(List<ImpIpgLoadMonfRowInsert> rows);

    /**
     * Полное обновление строки staging.
     */
    ImpIpgLoadMonfRow updateRow(ImpIpgLoadMonfRow row);

    /**
     * Удалить строку.
     */
    boolean deleteRow(int iilmrKey);

    /**
     * Очистить все строки Monf.
     */
    int clearRowsByMonf(int monfKey);

    /**
     * Ревизии Monf (строки вне Row с причиной).
     */
    List<ImpIpgLoadMonfRowRev> listRowRevsByMonf(int monfKey);

    /**
     * Ревизии диапазона.
     */
    List<ImpIpgLoadMonfRowRev> listRowRevsBySh(int shKey);

    /**
     * Вставить ревизию staging.
     */
    ImpIpgLoadMonfRowRev createRowRev(
            int monfKey,
            int shKey,
            int excelRow,
            String code,
            String name,
            BigDecimal limYear,
            BigDecimal[] quarters,
            BigDecimal[] months,
            String reason,
            String note);

    /**
     * Пакетная вставка RowRev.
     *
     * @return число вставленных
     */
    int createRowRevsBatch(List<ImpIpgLoadMonfRowRevInsert> rows);

    /**
     * Очистить все ревизии Monf (не затрагивается {@link #clearRowsByMonf(int)}).
     */
    int clearRowRevsByMonf(int monfKey);
}
