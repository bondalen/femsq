package com.femsq.web.ipg.excel;

import com.femsq.database.util.AggAxis;
import com.femsq.database.util.AggAxisKind;
import com.femsq.database.util.AggAxisResult;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Сверка закрытого фильтра сложения: родитель ≟ Σ слагаемых (C2 §6.10.9.3.2c / .3.2.8).
 */
public final class MonfStcAddCheck {

    private MonfStcAddCheck() {
    }

    /** Вид рассогласования суммы статей. */
    public enum FailKind {
        /** Слагаемые не равны родителю. */
        SUM,
        /** «Кроме того» больше родителя. */
        INCLUSIVE
    }

    /**
     * Одно рассогласование внутри блока.
     *
     * @param kind      SUM или INCLUSIVE
     * @param parentStc родитель
     * @param childStc  слагаемое / «кроме того»; 0 для SUM
     * @param parentAmt сумма родителя
     * @param otherAmt  сумма слагаемых или «кроме того»
     */
    public record Fail(
            FailKind kind,
            int parentStc,
            int childStc,
            BigDecimal parentAmt,
            BigDecimal otherAmt) {
    }

    /**
     * Итог одной оси C.
     *
     * @param ok        проход (включая Q)
     * @param hard      A-hard
     * @param kind      класс AggAxis
     * @param parentAmt сумма родителя корня (не подменяется inclusive)
     * @param partsAmt  сумма слагаемых корня
     * @param delta     δ до согласования
     * @param lines     пояснения
     * @param fails     структурированные отказы для карточки
     */
    public record Outcome(
            boolean ok,
            boolean hard,
            AggAxisKind kind,
            BigDecimal parentAmt,
            BigDecimal partsAmt,
            BigDecimal delta,
            List<String> lines,
            List<Fail> fails) {
    }

    /**
     * Сверка корня 212 и вложенных закрытых родителей по карте сумм статей.
     *
     * @param amounts   stcKey → сумма (первая строка блока или LmMn)
     * @param extraKeys статьи блока вне слагаемых корня (для текста ошибки)
     */
    public static Outcome checkRoot(
            MonfStcFilterProfile filter,
            BigDecimal rootAmt,
            Map<Integer, BigDecimal> amounts,
            Map<Integer, String> names) {
        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(amounts, "amounts");
        List<String> lines = new ArrayList<>();
        List<Fail> fails = new ArrayList<>();
        Outcome worst = checkParent(
                filter, MonfStcFilterProfile.ROOT_STC, rootAmt, amounts, names, lines, fails);
        for (Integer parent : filter.closedParents()) {
            if (parent == null || parent == MonfStcFilterProfile.ROOT_STC) {
                continue;
            }
            Outcome nested = checkParent(
                    filter, parent, amounts.get(parent), amounts, names, lines, fails);
            worst = worse(worst, nested);
        }
        BigDecimal rootParent = nz(rootAmt);
        BigDecimal rootParts = sumSummands(filter, MonfStcFilterProfile.ROOT_STC, amounts);
        for (Integer parent : parentsWithInclusive(filter)) {
            for (MonfStcFilterProfile.Member inc : filter.inclusiveOf(parent)) {
                BigDecimal child = nz(amounts.get(inc.stcKey()));
                BigDecimal parentAmt = parent == MonfStcFilterProfile.ROOT_STC
                        ? rootParent
                        : nz(amounts.get(parent));
                if (child.compareTo(parentAmt) > 0
                        && child.subtract(parentAmt).compareTo(FemsqMoney.EPS_Q_MLN) > 0) {
                    lines.add("«Кроме того» " + label(inc.stcKey(), names) + " " + fmt(child)
                            + " больше родителя " + label(parent, names) + " " + fmt(parentAmt));
                    fails.add(new Fail(
                            FailKind.INCLUSIVE, parent, inc.stcKey(), parentAmt, child));
                    worst = new Outcome(
                            false,
                            true,
                            AggAxisKind.BLOCK,
                            rootParent,
                            rootParts,
                            child.subtract(parentAmt),
                            List.copyOf(lines),
                            List.copyOf(fails));
                }
            }
        }
        boolean inclusiveFail = fails.stream().anyMatch(f -> f.kind() == FailKind.INCLUSIVE);
        return new Outcome(
                worst.ok() && !inclusiveFail,
                worst.hard() || inclusiveFail,
                inclusiveFail ? AggAxisKind.BLOCK : worst.kind(),
                rootParent,
                rootParts,
                inclusiveFail
                        ? fails.stream()
                                .filter(f -> f.kind() == FailKind.INCLUSIVE)
                                .map(f -> f.otherAmt().subtract(f.parentAmt()))
                                .findFirst()
                                .orElse(worst.delta())
                        : worst.delta(),
                List.copyOf(lines),
                List.copyOf(fails));
    }

    /**
     * Сумма слагаемых родителя по карте статей.
     */
    public static BigDecimal sumSummands(
            MonfStcFilterProfile filter, int parentStc, Map<Integer, BigDecimal> amounts) {
        BigDecimal sum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        for (MonfStcFilterProfile.Member m : filter.summandsOf(parentStc)) {
            sum = sum.add(nz(amounts.get(m.stcKey())));
        }
        return FemsqMoney.roundMln(sum);
    }

    private static Outcome checkParent(
            MonfStcFilterProfile filter,
            int parentStc,
            BigDecimal parentAmt,
            Map<Integer, BigDecimal> amounts,
            Map<Integer, String> names,
            List<String> lines,
            List<Fail> fails) {
        List<MonfStcFilterProfile.Member> sums = filter.summandsOf(parentStc);
        if (sums.isEmpty()) {
            return new Outcome(
                    true, false, AggAxisKind.OK, nz(parentAmt), BigDecimal.ZERO, BigDecimal.ZERO,
                    List.of(), List.of());
        }
        BigDecimal parts = sumSummands(filter, parentStc, amounts);
        AggAxisResult axis = AggAxis.reconcileMln(
                parentAmt, parts, BigDecimal.ZERO, BigDecimal.ZERO);
        boolean ok = axis.kind() != AggAxisKind.BLOCK && axis.kind() != AggAxisKind.STRUCT;
        boolean hard = axis.kind() == AggAxisKind.BLOCK;
        if (!ok) {
            String parentLabel = parentStc == MonfStcFilterProfile.ROOT_STC
                    ? "Всего"
                    : label(parentStc, names);
            lines.add(parentLabel + " " + fmt(parentAmt) + " ≠ сумма слагаемых фильтра " + fmt(parts));
            fails.add(new Fail(FailKind.SUM, parentStc, 0, nz(parentAmt), parts));
            if (parentStc == MonfStcFilterProfile.ROOT_STC) {
                MonfStcFilterProfile.Member work = workSummand(filter);
                if (work != null) {
                    lines.add("В фильтре слот работ: " + work.stcKey()
                            + ", сумма " + fmt(nz(amounts.get(work.stcKey()))));
                }
                for (Map.Entry<Integer, BigDecimal> e : amounts.entrySet()) {
                    Integer stc = e.getKey();
                    if (stc == null || stc == MonfStcFilterProfile.ROOT_STC) {
                        continue;
                    }
                    if (isSummandOrInclusive(filter, stc)) {
                        continue;
                    }
                    if (nz(e.getValue()).compareTo(BigDecimal.ZERO) == 0) {
                        continue;
                    }
                    lines.add("В блоке есть статья вне слагаемых: " + label(stc, names)
                            + " " + fmt(e.getValue()));
                }
                lines.add("Смените фильтр на закрытый набор под файл либо исправьте файл");
            }
        }
        return new Outcome(
                ok, hard, axis.kind(), nz(parentAmt), parts, axis.deltaBefore(),
                List.copyOf(lines), List.copyOf(fails));
    }

    private static Outcome worse(Outcome a, Outcome b) {
        if (b.hard() && !a.hard()) {
            return b;
        }
        if (!b.ok() && a.ok()) {
            return b;
        }
        return a;
    }

    private static MonfStcFilterProfile.Member workSummand(MonfStcFilterProfile filter) {
        for (MonfStcFilterProfile.Member m : filter.summandsOf(MonfStcFilterProfile.ROOT_STC)) {
            if (m.stcKey() == 195 || m.stcKey() == 182) {
                return m;
            }
        }
        return null;
    }

    private static boolean isSummandOrInclusive(MonfStcFilterProfile filter, int stc) {
        for (MonfStcFilterProfile.Member m : filter.members()) {
            if (m.stcKey() == stc && (m.sum() || m.inclusive())) {
                return true;
            }
        }
        return filter.mode() == MonfStcFilterProfile.Mode.TRIPLET
                && MonfStcFilterProfile.TRIPLET_KEYS.contains(stc);
    }

    private static List<Integer> parentsWithInclusive(MonfStcFilterProfile filter) {
        List<Integer> parents = new ArrayList<>();
        for (MonfStcFilterProfile.Member m : filter.members()) {
            if (m.inclusive() && m.parentStc() != null && !parents.contains(m.parentStc())) {
                parents.add(m.parentStc());
            }
        }
        return parents;
    }

    static String label(int stc, Map<Integer, String> names) {
        String nm = names == null ? null : names.get(stc);
        if (nm == null || nm.isBlank()) {
            return String.valueOf(stc);
        }
        return stc + " «" + nm.trim() + "»";
    }

    static String fmt(BigDecimal v) {
        if (v == null) {
            return "0";
        }
        return FemsqMoney.roundMln(v).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static BigDecimal nz(BigDecimal v) {
        return FemsqMoney.nz(FemsqMoney.roundMln(v));
    }
}
