package com.femsq.database.dao;

import com.femsq.database.model.RaPeriod;
import com.femsq.database.model.RaPeriodMonthLookup;
import com.femsq.database.model.RaPeriodSender;
import com.femsq.database.model.RaPeriodYearLookup;
import java.util.List;
import java.util.Optional;

/**
 * DAO периодов {@code ags.ra_period} (C2 §7.2).
 */
public interface RaPeriodDao {

    /**
     * Все периоды, новые сверху (enriched join yyyy/mmmm).
     */
    List<RaPeriod> findAll();

    /**
     * По ключу.
     */
    Optional<RaPeriod> findByKey(int key);

    /**
     * Есть ли другой период с тем же (y, m, p).
     *
     * @param excludeKey ключ, исключаемый при update ({@code null} = create)
     */
    boolean existsDuplicate(int y, int m, String p, Integer excludeKey);

    /**
     * Число {@code ags.ra} с данным периодом.
     */
    int countRaByPeriod(int periodKey);

    /**
     * Число {@code ags.ra_change} с данным периодом.
     */
    int countRaChangeByPeriod(int periodKey);

    /**
     * Вставка (identity). {@code rap_datePeriod} — computed, не пишется.
     */
    RaPeriod insert(int y, int m, String p);

    /**
     * Обновление y/m/p ({@code rap_datePeriod} пересчитывается функцией БД).
     */
    RaPeriod update(int key, int y, int m, String p);

    /**
     * Удаление по ключу.
     *
     * @return {@code true}, если строка удалена
     */
    boolean delete(int key);

    /**
     * Lookup годов.
     */
    List<RaPeriodYearLookup> findYearLookups();

    /**
     * Lookup месяцев.
     */
    List<RaPeriodMonthLookup> findMonthLookups();

    /**
     * Distinct отправители периода (Access {@code ra_period_sender}).
     */
    List<RaPeriodSender> findSendersByPeriod(int periodKey);
}
