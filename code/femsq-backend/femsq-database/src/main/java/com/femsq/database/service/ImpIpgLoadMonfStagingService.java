package com.femsq.database.service;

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
import java.util.Optional;

/**
 * Тонкий сервис staging Monf Sh/Row/Agg/AggRow (C2 §6.6.3 · §6.6.9).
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
     * AGG-окна cost Monf (§6.6.9).
     */
    List<ImpIpgLoadMonfAgg> listAggByMonf(int monfKey);

    /**
     * AGG-окно по ключу.
     */
    Optional<ImpIpgLoadMonfAgg> getAgg(int iilmaKey);

    /**
     * Создать AGG-окно ({@code schemeKey} null — общий блок).
     */
    ImpIpgLoadMonfAgg createAgg(
            int monfKey, Integer schemeKey, int num, int startRow, int endRow, String note);

    /**
     * Обновить AGG-окно.
     */
    ImpIpgLoadMonfAgg updateAgg(
            int iilmaKey, Integer schemeKey, int num, int startRow, int endRow, String note);

    /**
     * Удалить AGG-окно (сначала дочерние AggRow).
     */
    boolean deleteAgg(int iilmaKey);

    /**
     * Staging-строки cost ∈ AGG по Monf.
     */
    List<ImpIpgLoadMonfAggRow> listAggRowsByMonf(int monfKey);

    /**
     * Staging-строки cost одного AGG-окна.
     */
    List<ImpIpgLoadMonfAggRow> listAggRowsByAgg(int aggKey);

    /**
     * AggRow по PK.
     */
    Optional<ImpIpgLoadMonfAggRow> findAggRow(int iilmarKey);

    /**
     * Пакетная вставка AggRow («Распознать cost»).
     *
     * @return число вставленных
     */
    int createAggRowsBatch(List<ImpIpgLoadMonfAggRowInsert> rows);

    /**
     * Очистить AggRow Monf (перед повторным recognize).
     */
    int clearAggRowsByMonf(int monfKey);

    /**
     * Очистить AggRow окна.
     */
    int clearAggRowsByAgg(int aggKey);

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
     * Пакетное обновление строк staging — полный набор полей (ProgPrep H / суммы).
     *
     * @return число обновлённых
     */
    int updateRowsBatch(List<ImpIpgLoadMonfRow> rows);

    /**
     * Пакетное обновление только штампов (ProgPrep B→C / E / D).
     *
     * @return число обновлённых
     */
    int updateRowsBatchStamps(List<ImpIpgLoadMonfRow> rows);

    /**
     * Пакетное обновление метаданных без сумм (ProgPrep G′ / блоки / PART).
     *
     * @return число обновлённых
     */
    int updateRowsBatchMeta(List<ImpIpgLoadMonfRow> rows);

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
