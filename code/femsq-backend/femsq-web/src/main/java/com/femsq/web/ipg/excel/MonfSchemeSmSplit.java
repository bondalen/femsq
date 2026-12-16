package com.femsq.web.ipg.excel;

import com.femsq.database.util.AggAxis;
import com.femsq.database.util.AggAxisResult;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Разнесение Sm пункта ИП по схемам пропорционально lim окон LdM (§6.11.7 / ADR 015).
 *
 * <p>Правило spike: веса = {@code limYear} ROOT по схеме; последняя схема забирает
 * остаток по каждой оси, затем {@link AggAxis#reconcileMln} (Ttl авторитет, δ→Oth).
 */
public final class MonfSchemeSmSplit {

    private MonfSchemeSmSplit() {
    }

    /**
     * Ось Sm пункта (млн ₽).
     */
    public record SmAxis(
            BigDecimal ttl,
            BigDecimal wrk,
            BigDecimal equ,
            BigDecimal oth,
            BigDecimal agFee,
            BigDecimal costAdjust,
            BigDecimal reserv) {

        /**
         * Нормализует null→0 и scale 8.
         */
        public SmAxis rounded() {
            return new SmAxis(
                    FemsqMoney.roundMln(FemsqMoney.nz(ttl)),
                    FemsqMoney.roundMln(FemsqMoney.nz(wrk)),
                    FemsqMoney.roundMln(FemsqMoney.nz(equ)),
                    FemsqMoney.roundMln(FemsqMoney.nz(oth)),
                    FemsqMoney.roundMln(FemsqMoney.nz(agFee)),
                    FemsqMoney.roundMln(FemsqMoney.nz(costAdjust)),
                    FemsqMoney.roundMln(FemsqMoney.nz(reserv)));
        }
    }

    /**
     * Доля одной схемы после split.
     */
    public record Share(int schemeKey, BigDecimal limWeight, SmAxis sm) {
    }

    /**
     * Делит Sm донора по весам lim схем (порядок map = порядок остатка на последней).
     *
     * @param donor       Sm исходного пункта (stub / схлопнутый носитель)
     * @param limByScheme схема → Σ limYear ROOT (null/≤0 → 0)
     * @return доли в порядке обхода {@code limByScheme}; пусто если весов нет
     */
    public static List<Share> allocate(SmAxis donor, Map<Integer, BigDecimal> limByScheme) {
        Objects.requireNonNull(donor, "donor");
        Objects.requireNonNull(limByScheme, "limByScheme");
        if (limByScheme.isEmpty()) {
            return List.of();
        }
        SmAxis src = donor.rounded();
        LinkedHashMap<Integer, BigDecimal> weights = new LinkedHashMap<>();
        BigDecimal weightSum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN, RoundingMode.HALF_UP);
        for (Map.Entry<Integer, BigDecimal> e : limByScheme.entrySet()) {
            BigDecimal w = FemsqMoney.roundMln(FemsqMoney.nz(e.getValue()));
            if (w.compareTo(BigDecimal.ZERO) < 0) {
                w = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN, RoundingMode.HALF_UP);
            }
            weights.put(e.getKey(), w);
            weightSum = weightSum.add(w);
        }
        if (weightSum.compareTo(BigDecimal.ZERO) == 0) {
            // Нет lim — всё на первую схему, остальные нули (S-класс: не выдумываем).
            List<Share> zeroed = new ArrayList<>(weights.size());
            boolean first = true;
            for (Integer scheme : weights.keySet()) {
                zeroed.add(new Share(scheme, BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN),
                        first ? src : zeroAxis()));
                first = false;
            }
            return List.copyOf(zeroed);
        }

        List<Integer> schemes = new ArrayList<>(weights.keySet());
        BigDecimal[] ttl = splitResidual(src.ttl(), weights, weightSum, schemes);
        BigDecimal[] wrk = splitResidual(src.wrk(), weights, weightSum, schemes);
        BigDecimal[] equ = splitResidual(src.equ(), weights, weightSum, schemes);
        BigDecimal[] oth = splitResidual(src.oth(), weights, weightSum, schemes);
        BigDecimal[] fee = splitResidual(src.agFee(), weights, weightSum, schemes);
        BigDecimal[] adj = splitResidual(src.costAdjust(), weights, weightSum, schemes);
        BigDecimal[] res = splitResidual(src.reserv(), weights, weightSum, schemes);

        List<Share> out = new ArrayList<>(schemes.size());
        for (int i = 0; i < schemes.size(); i++) {
            AggAxisResult axis = AggAxis.reconcileMln(ttl[i], wrk[i], equ[i], oth[i]);
            SmAxis sm = new SmAxis(
                    axis.ttl(), axis.wrk(), axis.equ(), axis.oth(),
                    fee[i], adj[i], res[i]);
            out.add(new Share(schemes.get(i), weights.get(schemes.get(i)), sm));
        }
        return List.copyOf(out);
    }

    private static SmAxis zeroAxis() {
        BigDecimal z = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN, RoundingMode.HALF_UP);
        return new SmAxis(z, z, z, z, z, z, z);
    }

    /**
     * Пропорция с остатком на последней схеме (Σ долей = total).
     */
    private static BigDecimal[] splitResidual(
            BigDecimal total,
            Map<Integer, BigDecimal> weights,
            BigDecimal weightSum,
            List<Integer> schemes) {
        BigDecimal t = FemsqMoney.roundMln(FemsqMoney.nz(total));
        BigDecimal[] parts = new BigDecimal[schemes.size()];
        BigDecimal allocated = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN, RoundingMode.HALF_UP);
        for (int i = 0; i < schemes.size(); i++) {
            if (i == schemes.size() - 1) {
                parts[i] = FemsqMoney.roundMln(t.subtract(allocated));
                break;
            }
            BigDecimal w = weights.get(schemes.get(i));
            BigDecimal part = t.multiply(w)
                    .divide(weightSum, FemsqMoney.SCALE_MLN, RoundingMode.HALF_UP);
            parts[i] = FemsqMoney.roundMln(part);
            allocated = allocated.add(parts[i]);
        }
        return parts;
    }
}
