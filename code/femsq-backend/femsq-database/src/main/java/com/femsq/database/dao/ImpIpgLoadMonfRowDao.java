package com.femsq.database.dao;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgLoadMonfRowInsert;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * DAO {@code ags.impIpgLoadMonfRow} (C2 §6.6.3) — тонкий CRUD staging.
 */
public interface ImpIpgLoadMonfRowDao {

    /**
     * Строки сессии Monf.
     */
    List<ImpIpgLoadMonfRow> findByMonf(int monfKey);

    /**
     * Строки одного диапазона схемы.
     */
    List<ImpIpgLoadMonfRow> findBySh(int shKey);

    /**
     * По ключу.
     */
    Optional<ImpIpgLoadMonfRow> findByKey(int iilmrKey);

    /**
     * Вставить строку (метаданные + суммы; stamps nullable).
     */
    ImpIpgLoadMonfRow insert(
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
     * Пакетная вставка на одном JDBC-соединении ({@code addBatch}/{@code executeBatch}).
     *
     * @return число вставленных строк
     */
    int insertBatch(List<ImpIpgLoadMonfRowInsert> rows);

    /**
     * Обновить stamps / суммы / флаги G·H (полный upsert полей staging).
     */
    ImpIpgLoadMonfRow update(ImpIpgLoadMonfRow row);

    /**
     * Пакетное обновление на одном JDBC-соединении ({@code addBatch}/{@code executeBatch}).
     *
     * <p>Без повторного {@code findByKey} после каждой строки (C2 §6.6.9.6p / ProgPrep perf).
     * Полный набор полей staging (суммы + штампы + блоки). Для фаз H (ось T).
     *
     * @return число обновлённых строк
     */
    int updateBatch(List<ImpIpgLoadMonfRow> rows);

    /**
     * Пакетное обновление только штампов ({@code cstAgPn/stcKey/ipgPn/ogKey/role}).
     *
     * <p>ProgPrep B→C / E / D: без пересылки 12 месяцев и лимита по VPN.
     *
     * @return число обновлённых строк
     */
    int updateBatchStamps(List<ImpIpgLoadMonfRow> rows);

    /**
     * Пакетное обновление метаданных без сумм (штампы + merge + блоки + note).
     *
     * <p>ProgPrep G′ / блоки / PART: суммы в БД не трогаем.
     *
     * @return число обновлённых строк
     */
    int updateBatchMeta(List<ImpIpgLoadMonfRow> rows);

    /**
     * Удалить строку.
     */
    boolean delete(int iilmrKey);

    /**
     * Удалить все строки Monf (перед повторным A).
     */
    int deleteByMonf(int monfKey);

    /**
     * Удалить строки диапазона.
     */
    int deleteBySh(int shKey);
}
