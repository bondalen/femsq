package com.femsq.database.dao;

import com.femsq.database.model.ImpIpgLoadMonfRowRev;
import com.femsq.database.model.ImpIpgLoadMonfRowRevInsert;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * DAO {@code ags.impIpgLoadMonfRowRev} — тонкий CRUD ревизий staging Monf.
 */
public interface ImpIpgLoadMonfRowRevDao {

    /**
     * Ревизии сессии Monf.
     */
    List<ImpIpgLoadMonfRowRev> findByMonf(int monfKey);

    /**
     * Ревизии одного диапазона схемы.
     */
    List<ImpIpgLoadMonfRowRev> findBySh(int shKey);

    /**
     * По ключу.
     */
    Optional<ImpIpgLoadMonfRowRev> findByKey(int iilmrrKey);

    /**
     * Вставить ревизию (метаданные + суммы + причина).
     */
    ImpIpgLoadMonfRowRev insert(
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
     * Пакетная вставка на одном JDBC-соединении.
     *
     * @return число вставленных строк
     */
    int insertBatch(List<ImpIpgLoadMonfRowRevInsert> rows);

    /**
     * Удалить все ревизии Monf (перед повторным Parse).
     */
    int deleteByMonf(int monfKey);

    /**
     * Удалить ревизии диапазона.
     */
    int deleteBySh(int shKey);
}
