package com.femsq.database.service;

import com.femsq.database.model.IpgUtPl;
import com.femsq.database.model.IpgUtPlMonthSeriesWrite;
import com.femsq.database.model.IpgUtPlP;
import com.femsq.database.model.IpgUtPlPnLmMnCell;
import com.femsq.database.model.IpgUtPlPnLmMnGrid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Сервис планов UtPl / LmMn (C2 O2 §4.2): list + upsert с AggAxis / G-agg.
 */
public interface IpgUtPlService {

    /**
     * Планы агента текущей ИП.
     */
    List<IpgUtPl> listUtPlByIpg(int ipgKey);

    /**
     * Создать план агента.
     */
    IpgUtPl createUtPl(int ipgKey, int agKey, String name, LocalDate date);

    /**
     * Заголовки UtPlP плана.
     */
    List<IpgUtPlP> listUtPlPByPlan(int plKey);

    /**
     * Найти или создать заголовок (pl, pn).
     */
    IpgUtPlP ensureUtPlP(int plKey, int ipgpKey);

    /**
     * Грид LmMn для (plan, point); создаёт заголовок при отсутствии.
     */
    IpgUtPlPnLmMnGrid loadLmMnGrid(int plKey, int ipgpKey);

    /**
     * Запись оси C месяца + sync wide Mxx/Lim (ось T AUTHOR) + G-agg.
     */
    IpgUtPlPnLmMnGrid upsertLmMnMonth(
            int plKey,
            int ipgpKey,
            int month,
            BigDecimal lim212,
            BigDecimal lim195,
            BigDecimal lim172,
            BigDecimal lim187);

    /**
     * LdM apply (§6.6 / §6.9.1): записать 12× LmMn@212, sync wide M/Q/Lim.
     *
     * <p>Не обнуляет PART (195/172/187) — иначе полная загрузка stCost невозможна.
     * {@code limYear} / {@code quarters} из Excel — авторитет для wide; иначе Σ месяцев.
     *
     * @param months12 ровно 12 элементов (nullable)
     * @param quarters4 Q1..Q4 или null
     */
    void applyTotalMonths212(
            int plKey,
            int ipgpKey,
            java.util.List<BigDecimal> months12,
            BigDecimal limYear,
            java.util.List<BigDecimal> quarters4);

    /**
     * LdM PART (§6.9.1): записать 12× LmMn@{@code stcKey}. Для {@code stcKey=212} также sync wide.
     *
     * @param months12 ровно 12 элементов (nullable)
     */
    void applyMonthsAtStc(
            int plKey,
            int ipgpKey,
            int stcKey,
            java.util.List<BigDecimal> months12,
            BigDecimal limYear,
            java.util.List<BigDecimal> quarters4);

    /**
     * Нормализация серии для Apply (AggAxis@212 / round PART) перед bulk.
     */
    IpgUtPlMonthSeriesWrite normalizeApplySeries(
            int ipgpKey,
            int stcKey,
            List<BigDecimal> months12,
            BigDecimal limYear,
            List<BigDecimal> quarters4);

    /**
     * Bulk Apply §6.6.11: нормализованные серии → одна JDBC-сессия (#tmp).
     */
    void applyMonthSeriesBatch(int plKey, List<IpgUtPlMonthSeriesWrite> writes);

    /**
     * Σ LmMn@212 для заголовка UtPlP (G-ip / ось T), без создания заголовка.
     */
    BigDecimal sumLmMn212(int plPnKey);

    /**
     * Σ LmMn@{@code stcKey} для заголовка UtPlP (§6.9.1.8 PART compare).
     */
    BigDecimal sumLmMnAtStc(int plPnKey, int stcKey);

    /**
     * Σ месяцев LmMn по плану: {@code plPn → (stCost → sum)}.
     *
     * <p>Compare §6.10.6.4 — один JDBC вместо N×{@code findLmMnByPlPn}.
     */
    Map<Integer, Map<Integer, BigDecimal>> sumLmMnByPlan(int plKey);

    /**
     * Все ячейки LmMn плана (для gate месяц×PART §6.7.x).
     */
    List<IpgUtPlPnLmMnCell> listLmMnByPlan(int plKey);

    /**
     * R-MONEY-AGG Q на оси C по месяцам: |212−ΣPART|≤ε_q → δ→187 (авторитет 212).
     *
     * <p>После bulk Apply (§6.6.11) — убирает ulp, мешающий year axisC / sitePass.
     *
     * @return число месяцев, где применено QUANTUM_FIX
     */
    int quantumFixLmMnAxisC(int plKey);

    /**
     * После scoped Apply (TRIPLET/CUSTOM): удалить LmMn вне keep-статей у затронутых пунктов.
     *
     * @return число удалённых ячеек
     */
    int deleteLmMnOutsideKeepStc(
            int plKey, java.util.Collection<Integer> ipgpKeys, java.util.Set<Integer> keepStc);
}
