package com.femsq.database.dao;

import com.femsq.database.model.ImpIpgLoadMonfAggRow;
import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.util.List;
import java.util.Optional;

/**
 * DAO {@code ags.impIpgLoadMonfAggRow} — staging cost ∈ AGG (C2 §6.6.9.5).
 */
public interface ImpIpgLoadMonfAggRowDao {

    /**
     * Строки cost сессии Monf.
     */
    List<ImpIpgLoadMonfAggRow> findByMonf(int monfKey);

    /**
     * Строки одного AGG-окна.
     */
    List<ImpIpgLoadMonfAggRow> findByAgg(int aggKey);

    /**
     * По ключу.
     */
    Optional<ImpIpgLoadMonfAggRow> findByKey(int iilmarKey);

    /**
     * Пакетная вставка на одном JDBC-соединении.
     *
     * @return число вставленных строк
     */
    int insertBatch(List<ImpIpgLoadMonfAggRowInsert> rows);

    /**
     * Удалить все AggRow Monf (перед повторным «Распознать cost»).
     */
    int deleteByMonf(int monfKey);

    /**
     * Удалить AggRow окна (перед deleteAgg / clear окна).
     */
    int deleteByAgg(int aggKey);
}
