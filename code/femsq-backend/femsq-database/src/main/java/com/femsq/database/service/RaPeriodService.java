package com.femsq.database.service;

import com.femsq.database.model.RaPeriod;
import com.femsq.database.model.RaPeriodMonthLookup;
import com.femsq.database.model.RaPeriodSender;
import com.femsq.database.model.RaPeriodYearLookup;
import java.util.List;
import java.util.Optional;

/**
 * Сервис периодов {@code ags.ra_period} (C2 §7.2).
 */
public interface RaPeriodService {

    /**
     * Все периоды (enriched), новые сверху.
     */
    List<RaPeriod> list();

    /**
     * Lookup (= {@link #list()}).
     */
    List<RaPeriod> getLookups();

    /**
     * По ключу.
     */
    Optional<RaPeriod> get(int key);

    /**
     * Создать период (дубль y/m/p → отказ). Дата — computed {@code fnRaPeriodDate}.
     */
    RaPeriod create(int y, int m, String p);

    /**
     * Обновить период (y/m/p).
     */
    RaPeriod update(int key, int y, int m, String p);

    /**
     * Удалить; отказ при ссылках из {@code ra} / {@code ra_change}.
     */
    boolean delete(int key);

    /**
     * Lookup годов.
     */
    List<RaPeriodYearLookup> yearLookups();

    /**
     * Lookup месяцев.
     */
    List<RaPeriodMonthLookup> monthLookups();

    /**
     * Distinct отправители периода (read-only).
     */
    List<RaPeriodSender> senders(int periodKey);
}
