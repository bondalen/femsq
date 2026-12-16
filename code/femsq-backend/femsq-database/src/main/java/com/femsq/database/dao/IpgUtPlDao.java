package com.femsq.database.dao;

import com.femsq.database.model.IpgUtPl;
import com.femsq.database.model.IpgUtPlMonthSeriesWrite;
import com.femsq.database.model.IpgUtPlP;
import com.femsq.database.model.IpgUtPlPnLmMnCell;
import com.femsq.database.model.IpgUtPlPnLmMnStcSum;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * DAO планов UtPl / UtPlP / LmMn (C2 O2 §4.2).
 */
public interface IpgUtPlDao {

    /**
     * Планы агента текущей ИП ({@code iuplIpg = ?}).
     */
    List<IpgUtPl> findUtPlByIpg(int ipgKey);

    /**
     * План по ключу.
     */
    Optional<IpgUtPl> findUtPlByKey(int iuplKey);

    /**
     * Создать план агента на ИП.
     */
    IpgUtPl createUtPl(int ipgKey, int agKey, String name, LocalDate date);

    /**
     * Заголовки UtPlP плана.
     */
    List<IpgUtPlP> findUtPlPByPlan(int plKey);

    /**
     * Найти заголовок (pl, pn, SubAg IS NULL).
     */
    Optional<IpgUtPlP> findUtPlP(int plKey, int ipgpKey);

    /**
     * Создать заголовок без SubAg.
     */
    IpgUtPlP createUtPlP(int plKey, int ipgpKey);

    /**
     * Все ячейки LmMn заголовка.
     */
    List<IpgUtPlPnLmMnCell> findLmMnByPlPn(int plPnKey);

    /**
     * Σ месяцев LmMn по всем UtPlP плана, сгруппировано (plPn, stCost).
     *
     * <p>Compare hot path §6.10.6.4 — один SELECT вместо N×{@code findLmMnByPlPn}.
     */
    List<IpgUtPlPnLmMnStcSum> sumLmMnByPlanGrouped(int plKey);

    /**
     * Все ячейки LmMn плана (plPn×stCost×month) — gate §6.7.x месяц×PART.
     */
    List<IpgUtPlPnLmMnCell> listLmMnByPlan(int plKey);

    /**
     * Upsert/delete ячейки для (plPn, stCost, month). lim null/0 → delete.
     */
    void upsertLmMnCell(int plPnKey, int stCost, int month, BigDecimal lim);

    /**
     * Заменить все 12 месяцев LmMn для (plPn, stCost) на одной JDBC-сессии
     * (DELETE по паре + batch INSERT ненулевых). Hot path Apply §6.6.10.
     *
     * @param months12 длина 12; null/0 → месяц отсутствует
     */
    void replaceLmMnMonthSeries(int plPnKey, int stCost, BigDecimal[] months12);

    /**
     * Apply hot path: ensure UtPlP + replace LmMn@stCost (+ sync wide при 212) —
     * <strong>одно</strong> JDBC-соединение на вызов (§6.6.10).
     *
     * @param limYear   для stCost=212; иначе игнорируется
     * @param quarters  длина 4 для stCost=212; иначе игнорируется
     * @return заголовок UtPlP
     */
    IpgUtPlP writeMonthsAtStc(
            int plKey,
            int ipgpKey,
            int stCost,
            BigDecimal[] months12,
            BigDecimal limYear,
            BigDecimal[] quarters);

    /**
     * Синхронизация широких Mxx / Qx / Lim заголовка (семантика 212).
     */
    void syncWideMonthsAndLim(
            int plPnKey,
            BigDecimal[] months212,
            BigDecimal limYear,
            BigDecimal[] quarters);

    /**
     * Bulk Apply §6.6.11: ensure UtPlP + replace LmMn (+ wide@212) для списка серий
     * на <strong>одной</strong> JDBC-сессии (#tmp DELETE/INSERT, кэш plPn).
     *
     * @param plKey  план UtPl
     * @param writes нормализованные серии (порядок сохраняется)
     */
    void writeMonthSeriesBatch(int plKey, List<IpgUtPlMonthSeriesWrite> writes);

    /**
     * Удаляет LmMn затронутых пунктов вне keep-статей (после ALL→TRIPLET / CUSTOM).
     *
     * @param plKey    план UtPl
     * @param ipgpKeys пункты ИП, затронутые Apply
     * @param keepStc  допустимые stCost (обычно whitelist PART ∪ {212})
     * @return число удалённых ячеек
     */
    int deleteLmMnOutsideKeepStc(int plKey, Collection<Integer> ipgpKeys, Set<Integer> keepStc);
}
