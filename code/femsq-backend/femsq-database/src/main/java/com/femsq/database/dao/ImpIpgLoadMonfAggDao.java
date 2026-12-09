package com.femsq.database.dao;

import com.femsq.database.model.ImpIpgLoadMonfAgg;
import java.util.List;
import java.util.Optional;

/**
 * DAO {@code ags.impIpgLoadMonfAgg} (C2 §6.6.9).
 */
public interface ImpIpgLoadMonfAggDao {

    /**
     * AGG-окна сессии Monf.
     */
    List<ImpIpgLoadMonfAgg> findByMonf(int monfKey);

    /**
     * По ключу.
     */
    Optional<ImpIpgLoadMonfAgg> findByKey(int iilmaKey);

    /**
     * Создать окно ({@code schemeKey} может быть {@code null} — общий блок).
     */
    ImpIpgLoadMonfAgg insert(
            int monfKey, Integer schemeKey, int num, int startRow, int endRow, String note);

    /**
     * Обновить окно.
     */
    ImpIpgLoadMonfAgg update(
            int iilmaKey, Integer schemeKey, int num, int startRow, int endRow, String note);

    /**
     * Удалить окно.
     */
    boolean delete(int iilmaKey);
}
