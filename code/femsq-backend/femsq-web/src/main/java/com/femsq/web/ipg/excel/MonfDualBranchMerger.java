package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * ProgPrep G′ 2a: слияние multi-филиал <strong>identified</strong> ROOT → носитель
 * (ADR 013 / C2 §6.6.5 · §6.6.9.13.0.3); после I-block.
 *
 * <p>Группа: один {@code code} САК с ≥2 разными ненулевыми {@code ogKey} (lim может
 * различаться — иначе Σ не сойдётся с {@code ipgpSmTtl}). Носитель — max
 * {@code limYear} @212; tie-break — меньший excelRow. Доноры → {@code merged_into}.
 */
public final class MonfDualBranchMerger {

    /** Сколько excelRow доноров показывать в «Ход». */
    public static final int DONOR_EXCEL_TOP = 8;

    private MonfDualBranchMerger() {
    }

    /**
     * Сводка по одному филиалу внутри двоящура.
     *
     * @param ogKey    организация
     * @param label    подпись Excel (если есть)
     * @param rowCount строк с ненулевым лимитом
     * @param limSum   Σ limYear до слияния
     */
    public record BranchStat(
            int ogKey,
            String label,
            int rowCount,
            BigDecimal limSum) {
    }

    /**
     * Один двоящур (код + ≥2 филиала) для «Ход» L3.
     *
     * @param code             код САК
     * @param branches         филиалы (стабильный порядок)
     * @param carrierExcelRow  excelRow носителя
     * @param carrierOgKey     og носителя
     * @param carrierBranch    подпись филиала носителя
     * @param limAfterMerge    limYear носителя после Σ
     * @param donorCount       число доноров
     * @param donorsByBranch   доноров по ogKey
     * @param donorExcelTop    первые excelRow доноров
     * @param tieBreak         носитель выбран по меньшему excelRow
     */
    public record GroupDetail(
            String code,
            List<BranchStat> branches,
            int carrierExcelRow,
            int carrierOgKey,
            String carrierBranch,
            BigDecimal limAfterMerge,
            int donorCount,
            Map<Integer, Integer> donorsByBranch,
            List<Integer> donorExcelTop,
            boolean tieBreak) {
    }

    /**
     * Итог шага G′.
     *
     * @param rows           staging после слияния
     * @param groupCount     число двоящур
     * @param mergedRowCount доноров
     * @param groups         детали для «Ход» (по коду)
     * @param logLines       устар. совместимость; пусто при новой схеме
     */
    public record Result(
            List<ImpIpgLoadMonfRow> rows,
            int groupCount,
            int mergedRowCount,
            List<GroupDetail> groups,
            List<String> logLines) {
    }

    /**
     * Применяет слияние двоящур (G′) к staging-строкам до матча D.
     */
    public static Result merge(List<ImpIpgLoadMonfRow> input) {
        return merge(input, Map.of());
    }

    /**
     * @param branchByExcelRow excelRow → подпись филиала из Parse
     */
    public static Result merge(
            List<ImpIpgLoadMonfRow> input, Map<Integer, String> branchByExcelRow) {
        return merge(input, branchByExcelRow, null);
    }

    /**
     * G′ 2a: только identified ROOT (§6.6.9.13.0.3).
     *
     * @param identifiedRootKeys ключи I-block = +; {@code null} — все ROOT без blockHard (тесты)
     */
    public static Result merge(
            List<ImpIpgLoadMonfRow> input,
            Map<Integer, String> branchByExcelRow,
            Set<Integer> identifiedRootKeys) {
        Objects.requireNonNull(input, "input");
        Map<Integer, String> labels =
                branchByExcelRow == null ? Map.of() : branchByExcelRow;
        Map<Integer, ImpIpgLoadMonfRow> byKey = new LinkedHashMap<>();
        for (ImpIpgLoadMonfRow row : input) {
            byKey.put(row.iilmrKey(), row);
        }
        Map<String, List<ImpIpgLoadMonfRow>> groups = new HashMap<>();
        for (ImpIpgLoadMonfRow row : input) {
            if (!isGPrimeCandidate(row, identifiedRootKeys)) {
                continue;
            }
            String gk = groupKey(row);
            if (gk == null) {
                continue;
            }
            groups.computeIfAbsent(gk, ignored -> new ArrayList<>()).add(row);
        }

        int groupCount = 0;
        int mergedRowCount = 0;
        List<GroupDetail> details = new ArrayList<>();

        List<Map.Entry<String, List<ImpIpgLoadMonfRow>>> ordered = new ArrayList<>(groups.entrySet());
        ordered.sort(Comparator.comparing(Map.Entry::getKey));

        for (Map.Entry<String, List<ImpIpgLoadMonfRow>> entry : ordered) {
            List<ImpIpgLoadMonfRow> members = entry.getValue();
            Set<Integer> ogs = new HashSet<>();
            for (ImpIpgLoadMonfRow row : members) {
                if (row.iilmrOgKey() != null && hasNonZeroShare(row)) {
                    ogs.add(row.iilmrOgKey());
                }
            }
            if (ogs.size() < 2) {
                continue;
            }
            List<ImpIpgLoadMonfRow> active = new ArrayList<>();
            for (ImpIpgLoadMonfRow row : members) {
                if (row.iilmrOgKey() != null && ogs.contains(row.iilmrOgKey()) && hasNonZeroShare(row)) {
                    active.add(row);
                }
            }
            if (active.size() < 2) {
                continue;
            }
            groupCount++;
            active.sort(Comparator
                    .comparing((ImpIpgLoadMonfRow r) -> limOrZero(r), Comparator.reverseOrder())
                    .thenComparingInt(ImpIpgLoadMonfRow::iilmrExcelRow));
            ImpIpgLoadMonfRow carrier = active.get(0);
            boolean tie = active.size() > 1
                    && limOrZero(active.get(0)).compareTo(limOrZero(active.get(1))) == 0;

            Map<Integer, Integer> rowCountByOg = new LinkedHashMap<>();
            Map<Integer, BigDecimal> limByOg = new LinkedHashMap<>();
            Map<Integer, String> labelByOg = new LinkedHashMap<>();
            for (Integer og : ogs.stream().sorted().toList()) {
                rowCountByOg.put(og, 0);
                limByOg.put(og, BigDecimal.ZERO);
            }
            for (ImpIpgLoadMonfRow row : active) {
                int og = row.iilmrOgKey();
                rowCountByOg.merge(og, 1, Integer::sum);
                limByOg.put(og, add(limByOg.get(og), row.iilmrLimYear()));
                if (!labelByOg.containsKey(og) || labelByOg.get(og) == null) {
                    String lb = labels.get(row.iilmrExcelRow());
                    if (lb != null && !lb.isBlank()) {
                        labelByOg.put(og, lb.trim());
                    }
                }
            }

            BigDecimal lim = BigDecimal.ZERO;
            BigDecimal[] q = new BigDecimal[] {z(), z(), z(), z()};
            BigDecimal[] m = new BigDecimal[] {
                    z(), z(), z(), z(), z(), z(), z(), z(), z(), z(), z(), z()
            };
            for (ImpIpgLoadMonfRow row : active) {
                lim = add(lim, row.iilmrLimYear());
                q[0] = add(q[0], row.iilmrQ1());
                q[1] = add(q[1], row.iilmrQ2());
                q[2] = add(q[2], row.iilmrQ3());
                q[3] = add(q[3], row.iilmrQ4());
                m[0] = add(m[0], row.iilmrM01());
                m[1] = add(m[1], row.iilmrM02());
                m[2] = add(m[2], row.iilmrM03());
                m[3] = add(m[3], row.iilmrM04());
                m[4] = add(m[4], row.iilmrM05());
                m[5] = add(m[5], row.iilmrM06());
                m[6] = add(m[6], row.iilmrM07());
                m[7] = add(m[7], row.iilmrM08());
                m[8] = add(m[8], row.iilmrM09());
                m[9] = add(m[9], row.iilmrM10());
                m[10] = add(m[10], row.iilmrM11());
                m[11] = add(m[11], row.iilmrM12());
            }
            BigDecimal limRounded = FemsqMoney.roundMln(lim);
            ImpIpgLoadMonfRow mergedCarrier = withMeasures(
                    carrier,
                    limRounded,
                    roundAll(q),
                    roundAll(m),
                    null);
            byKey.put(mergedCarrier.iilmrKey(), mergedCarrier);

            List<Integer> donorExcel = new ArrayList<>();
            Map<Integer, Integer> donorsByOg = new LinkedHashMap<>();
            for (Integer og : ogs.stream().sorted().toList()) {
                donorsByOg.put(og, 0);
            }
            for (int i = 1; i < active.size(); i++) {
                ImpIpgLoadMonfRow donor = active.get(i);
                ImpIpgLoadMonfRow zeroed = withMeasures(
                        donor,
                        BigDecimal.ZERO,
                        new BigDecimal[] {z(), z(), z(), z()},
                        new BigDecimal[] {
                                z(), z(), z(), z(), z(), z(), z(), z(), z(), z(), z(), z()
                        },
                        carrier.iilmrKey());
                byKey.put(zeroed.iilmrKey(), zeroed);
                mergedRowCount++;
                donorsByOg.merge(donor.iilmrOgKey(), 1, Integer::sum);
                if (donorExcel.size() < DONOR_EXCEL_TOP) {
                    donorExcel.add(donor.iilmrExcelRow());
                }
            }

            List<BranchStat> branchStats = new ArrayList<>();
            for (Integer og : ogs.stream().sorted().toList()) {
                branchStats.add(new BranchStat(
                        og,
                        labelByOg.get(og),
                        rowCountByOg.getOrDefault(og, 0),
                        FemsqMoney.roundMln(limByOg.getOrDefault(og, BigDecimal.ZERO))));
            }
            String code = carrier.iilmrCode() == null ? entry.getKey() : carrier.iilmrCode().trim();
            details.add(new GroupDetail(
                    code,
                    List.copyOf(branchStats),
                    carrier.iilmrExcelRow(),
                    carrier.iilmrOgKey(),
                    labelByOg.get(carrier.iilmrOgKey()),
                    limRounded,
                    active.size() - 1,
                    Map.copyOf(donorsByOg),
                    List.copyOf(donorExcel),
                    tie));
        }

        return new Result(
                List.copyOf(byKey.values()),
                groupCount,
                mergedRowCount,
                List.copyOf(details),
                List.of());
    }

    /**
     * Кандидат G′ 2a: identified корень блока ({@link MonfBlockClassify#isBlockRoot}:
     * PENDING до D / ROOT после) без stc / blockHard (§6.6.9.13.0.3).
     */
    static boolean isGPrimeCandidate(
            ImpIpgLoadMonfRow row, Set<Integer> identifiedRootKeys) {
        if (!MonfBlockClassify.isBlockRoot(row)) {
            return false;
        }
        if (row.iilmrStcKey() != null || row.iilmrBlockHard()) {
            return false;
        }
        if (identifiedRootKeys != null && !identifiedRootKeys.contains(row.iilmrKey())) {
            return false;
        }
        return true;
    }

    /**
     * @deprecated см. {@link #isGPrimeCandidate}; оставлено для совместимости тестов.
     */
    static boolean isRootCandidate(ImpIpgLoadMonfRow row) {
        return isGPrimeCandidate(row, null);
    }

    private static String groupKey(ImpIpgLoadMonfRow row) {
        if (row.iilmrCode() == null || row.iilmrCode().isBlank()) {
            return null;
        }
        return "code:" + row.iilmrCode().trim();
    }

    private static boolean hasNonZeroShare(ImpIpgLoadMonfRow row) {
        return limOrZero(row).compareTo(BigDecimal.ZERO) != 0;
    }

    private static BigDecimal limOrZero(ImpIpgLoadMonfRow row) {
        BigDecimal lim = FemsqMoney.roundMln(row.iilmrLimYear());
        return lim == null ? BigDecimal.ZERO : lim;
    }

    private static BigDecimal z() {
        return BigDecimal.ZERO;
    }

    private static BigDecimal add(BigDecimal left, BigDecimal right) {
        BigDecimal a = left == null ? BigDecimal.ZERO : left;
        BigDecimal b = right == null ? BigDecimal.ZERO : right;
        return a.add(b);
    }

    private static BigDecimal[] roundAll(BigDecimal[] values) {
        BigDecimal[] out = new BigDecimal[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = FemsqMoney.roundMln(values[i]);
        }
        return out;
    }

    private static ImpIpgLoadMonfRow withMeasures(
            ImpIpgLoadMonfRow row,
            BigDecimal limYear,
            BigDecimal[] q,
            BigDecimal[] m,
            Integer mergedInto) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(),
                row.iilmrMonf(),
                row.iilmrSh(),
                row.iilmrExcelRow(),
                row.iilmrCode(),
                row.iilmrName(),
                limYear,
                q[0], q[1], q[2], q[3],
                m[0], m[1], m[2], m[3], m[4], m[5],
                m[6], m[7], m[8], m[9], m[10], m[11],
                row.iilmrCstAgPn(),
                row.iilmrStcKey(),
                row.iilmrIpgPn(),
                row.iilmrOgKey(),
                row.iilmrRole(),
                mergedInto,
                row.iilmrBlockHard(),
                row.iilmrBlockStart(),
                row.iilmrBlockEnd(),
                row.iilmrNote(),
                row.iilmrCreated());
    }
}
