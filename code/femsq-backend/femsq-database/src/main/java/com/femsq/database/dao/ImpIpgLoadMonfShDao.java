package com.femsq.database.dao;

import com.femsq.database.model.ImpIpgLoadMonfSh;
import java.util.List;
import java.util.Optional;

/**
 * DAO {@code ags.impIpgLoadMonfSh} (C2 §6.6.3).
 */
public interface ImpIpgLoadMonfShDao {

    /**
     * Диапазоны схем сессии Monf.
     */
    List<ImpIpgLoadMonfSh> findByMonf(int monfKey);

    /**
     * По ключу.
     */
    Optional<ImpIpgLoadMonfSh> findByKey(int iilmsKey);

    /**
     * Создать диапазон.
     */
    ImpIpgLoadMonfSh insert(int monfKey, int schemeKey, int num, int startRow, int endRow, String note);

    /**
     * Обновить диапазон.
     */
    ImpIpgLoadMonfSh update(int iilmsKey, int schemeKey, int num, int startRow, int endRow, String note);

    /**
     * Удалить диапазон (строки Row должны быть сняты вызывающим).
     */
    boolean delete(int iilmsKey);
}
