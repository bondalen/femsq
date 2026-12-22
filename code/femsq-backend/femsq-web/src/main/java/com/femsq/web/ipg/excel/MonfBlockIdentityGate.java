package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.util.AggAxisKind;
import com.femsq.database.util.AggYearMonthsResult;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * I-block gate: оси C+T внутри блока до G′ (C2 §6.6.9.13.0.3 / ADR 012).
 *
 * <p>Identified ROOT → групповые операции (G′ 2a). A-hard → {@code blockHard} пересчитывается
 * на каждый вызов (не sticky). Имя Excel не ключ.
 */
public final class MonfBlockIdentityGate {

    private MonfBlockIdentityGate() {
    }

    /**
     * Итог I-block.
     *
     * @param identifiedRootKeys ключи ROOT с I-block = +
     */
    public record Result(
            List<ImpIpgLoadMonfRow> rows,
            Set<Integer> identifiedRootKeys,
            int rootsChecked,
            int identified,
            int tQuantum,
            int tAuthor,
            int tBlocked,
            int tStruct,
            int tOk,
            int cQuantum,
            int cAuthor,
            int cBlocked,
            int cStruct,
            int cOk,
            int cSkipped,
            boolean sumCheckPerformed,
            List<String> logLines) {
    }

    /**
     * Проверяет каждый ROOT с границами блока: ось T; ось C к Σ COST∈filter при checkable.
     */
    public static Result evaluate(List<ImpIpgLoadMonfRow> input, MonfStcFilterProfile profile) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(profile, "profile");

        Map<Integer, ImpIpgLoadMonfRow> byKey = new LinkedHashMap<>();
        for (ImpIpgLoadMonfRow row : input) {
            byKey.put(row.iilmrKey(), row);
        }

        int rootsChecked = 0;
        int tQuantum = 0;
        int tAuthor = 0;
        int tBlocked = 0;
        int tStruct = 0;
        int tOk = 0;
        int cQuantum = 0;
        int cAuthor = 0;
        int cBlocked = 0;
        int cStruct = 0;
        int cOk = 0;
        int cSkipped = 0;
        List<String> log = new ArrayList<>();
        Set<Integer> identified = new HashSet<>();
        boolean sumCheck = profile.checkEnabled();
        if (!sumCheck) {
            log.add("Сверка суммы статей не выполнялась");
            if (profile.mode() == MonfStcFilterProfile.Mode.ALL) {
                log.add("Режим ALL без фильтра сложения");
            } else {
                log.add("Фильтр без ролей сложения — сверка суммы выключена");
            }
            log.add("Чтобы сверить, задайте фильтр: какие статьи складываются в «Всего», какие идут как «кроме того»");
        }

        for (ImpIpgLoadMonfRow root : input) {
            if (!MonfBlockClassify.isBlockRoot(root)
                    || root.iilmrBlockStart() == null
                    || root.iilmrBlockEnd() == null) {
                continue;
            }
            rootsChecked++;
            boolean tPass;
            boolean cPass;
            // Пересчёт на каждый Prep: не наследовать sticky blockHard с прошлого прогона
            // (иначе после ALL→TRIPLET / demote cost A-hard «залипает» и Apply пишет ~0).
            boolean blockHard = false;
            ImpIpgLoadMonfRow updated = root;

            AggYearMonthsResult axisT = MonfLdMAxisT.reconcileKeepYear(
                    root.iilmrLimYear(), monthsOf(root));
            switch (axisT.kind()) {
                case QUANTUM_FIX -> {
                    tQuantum++;
                    tPass = true;
                    log.add(line(root, "T", axisT.logCode(), axisT.deltaBefore()));
                }
                case AUTHOR_FIX -> {
                    tAuthor++;
                    tPass = false;
                    blockHard = true;
                    log.add(line(root, "T", axisT.logCode(), axisT.deltaBefore())
                            + " · год не менялся, чтобы сохранить сверку с пунктом ИП");
                }
                case BLOCK -> {
                    tBlocked++;
                    tPass = false;
                    blockHard = true;
                    log.add(line(root, "T", "AGG_BLOCK", axisT.deltaBefore()));
                }
                case STRUCT -> {
                    tStruct++;
                    tPass = false;
                    log.add(line(root, "T", "AGG_STRUCT", axisT.deltaBefore()));
                }
                case OK -> {
                    tOk++;
                    tPass = true;
                }
                default -> tPass = false;
            }
            BigDecimal[] quarters = deriveQuarters(axisT.months(), hadQuarters(root));
            updated = withMoney(updated, axisT.limYear(), quarters, axisT.months(), blockHard);

            List<Integer> dups = duplicateStcKeys(input, root);
            if (!dups.isEmpty()) {
                cBlocked++;
                cPass = false;
                blockHard = true;
                updated = withMoney(
                        updated,
                        updated.iilmrLimYear(),
                        quartersOf(updated),
                        monthsOf(updated),
                        true);
                log.add("Стройка " + (root.iilmrCode() == null ? "" : root.iilmrCode())
                        + " · строка Excel " + root.iilmrExcelRow()
                        + " · ключ статьи повторён в блоке: " + dups);
            } else if (!sumCheck) {
                cSkipped++;
                cPass = true;
            } else {
                Map<Integer, BigDecimal> amounts = firstRowAmounts(input, root);
                Map<Integer, String> names = firstRowNames(input, root);
                MonfStcAddCheck.Outcome outcome = MonfStcAddCheck.checkRoot(
                        profile, updated.iilmrLimYear(), amounts, names);
                AggAxisKind kind = outcome.kind();
                switch (kind) {
                    case QUANTUM_FIX -> {
                        cQuantum++;
                        cPass = true;
                        log.add(blockLine(root, outcome));
                    }
                    case AUTHOR_FIX -> {
                        // Год не пересчитываем: иначе сверка с пунктом ИП. Блок не identified.
                        cAuthor++;
                        cPass = false;
                        blockHard = true;
                        log.add(blockLine(root, outcome) + " · год не менялся");
                        for (String extra : outcome.lines()) {
                            log.add(extra);
                        }
                    }
                    case BLOCK -> {
                        cBlocked++;
                        cPass = false;
                        blockHard = true;
                        updated = withMoney(
                                updated,
                                updated.iilmrLimYear(),
                                quartersOf(updated),
                                monthsOf(updated),
                                true);
                        log.add(blockLine(root, outcome));
                        for (String extra : outcome.lines()) {
                            log.add(extra);
                        }
                    }
                    case STRUCT -> {
                        cStruct++;
                        cPass = false;
                        log.add(blockLine(root, outcome));
                    }
                    case OK -> {
                        cOk++;
                        cPass = true;
                    }
                    default -> cPass = false;
                }
            }

            if (blockHard != updated.iilmrBlockHard()) {
                updated = withMoney(
                        updated,
                        updated.iilmrLimYear(),
                        quartersOf(updated),
                        monthsOf(updated),
                        blockHard);
            }
            byKey.put(updated.iilmrKey(), updated);
            if (tPass && cPass && !blockHard) {
                identified.add(updated.iilmrKey());
            }
        }

        return new Result(
                List.copyOf(byKey.values()),
                Set.copyOf(identified),
                rootsChecked,
                identified.size(),
                tQuantum,
                tAuthor,
                tBlocked,
                tStruct,
                tOk,
                cQuantum,
                cAuthor,
                cBlocked,
                cStruct,
                cOk,
                cSkipped,
                sumCheck,
                List.copyOf(log));
    }

    /**
     * Первая строка каждой статьи блока по excelRow (вложенное «в том числе» не складывается).
     */
    static Map<Integer, BigDecimal> firstRowAmounts(
            List<ImpIpgLoadMonfRow> input, ImpIpgLoadMonfRow root) {
        Map<Integer, ImpIpgLoadMonfRow> first = firstRows(input, root);
        Map<Integer, BigDecimal> amounts = new LinkedHashMap<>();
        for (Map.Entry<Integer, ImpIpgLoadMonfRow> e : first.entrySet()) {
            amounts.put(e.getKey(), FemsqMoney.nz(FemsqMoney.roundMln(e.getValue().iilmrLimYear())));
        }
        return amounts;
    }

    private static Map<Integer, String> firstRowNames(
            List<ImpIpgLoadMonfRow> input, ImpIpgLoadMonfRow root) {
        Map<Integer, ImpIpgLoadMonfRow> first = firstRows(input, root);
        Map<Integer, String> names = new LinkedHashMap<>();
        for (Map.Entry<Integer, ImpIpgLoadMonfRow> e : first.entrySet()) {
            names.put(e.getKey(), e.getValue().iilmrName());
        }
        return names;
    }

    /**
     * Ключи статей, которые в блоке встречаются больше одного раза.
     */
    static List<Integer> duplicateStcKeys(List<ImpIpgLoadMonfRow> input, ImpIpgLoadMonfRow root) {
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        List<ImpIpgLoadMonfRow> ordered = new ArrayList<>(input);
        ordered.sort((a, b) -> Integer.compare(a.iilmrExcelRow(), b.iilmrExcelRow()));
        for (ImpIpgLoadMonfRow row : ordered) {
            if (!MonfBlockClassify.isPartCandidate(row) || row.iilmrStcKey() == null) {
                continue;
            }
            int er = row.iilmrExcelRow();
            if (root.iilmrBlockStart() == null || root.iilmrBlockEnd() == null) {
                continue;
            }
            if (er < root.iilmrBlockStart() || er > root.iilmrBlockEnd()) {
                continue;
            }
            counts.merge(row.iilmrStcKey(), 1, Integer::sum);
        }
        List<Integer> dups = new ArrayList<>();
        for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
            if (e.getValue() != null && e.getValue() > 1) {
                dups.add(e.getKey());
            }
        }
        return dups;
    }

    private static Map<Integer, ImpIpgLoadMonfRow> firstRows(
            List<ImpIpgLoadMonfRow> input, ImpIpgLoadMonfRow root) {
        Map<Integer, ImpIpgLoadMonfRow> first = new LinkedHashMap<>();
        List<ImpIpgLoadMonfRow> ordered = new ArrayList<>(input);
        ordered.sort((a, b) -> Integer.compare(a.iilmrExcelRow(), b.iilmrExcelRow()));
        for (ImpIpgLoadMonfRow row : ordered) {
            if (!MonfBlockClassify.isPartCandidate(row) || row.iilmrStcKey() == null) {
                continue;
            }
            int er = row.iilmrExcelRow();
            if (er < root.iilmrBlockStart() || er > root.iilmrBlockEnd()) {
                continue;
            }
            first.putIfAbsent(row.iilmrStcKey(), row);
        }
        return first;
    }

    private static String blockLine(ImpIpgLoadMonfRow root, MonfStcAddCheck.Outcome outcome) {
        String code = root.iilmrCode() == null ? "" : root.iilmrCode();
        return "Стройка " + code + " · строка Excel " + root.iilmrExcelRow()
                + " · сумма статей " + kindRu(outcome.kind())
                + " · Всего " + MonfStcAddCheck.fmt(outcome.parentAmt())
                + " · слагаемые " + MonfStcAddCheck.fmt(outcome.partsAmt());
    }

    private static String kindRu(AggAxisKind kind) {
        return switch (kind) {
            case OK -> "совпала";
            case QUANTUM_FIX -> "округление копейки";
            case AUTHOR_FIX -> "расхождение, год не менялся";
            case BLOCK -> "не сошлась";
            case STRUCT -> "нет разбивки";
        };
    }

    private static String line(
            ImpIpgLoadMonfRow root, String axis, String code, BigDecimal delta) {
        return "I-block row " + root.iilmrExcelRow()
                + " " + (root.iilmrCode() == null ? "" : root.iilmrCode())
                + " " + axis + " " + code
                + " δ=" + (delta == null ? "0" : delta.stripTrailingZeros().toPlainString());
    }

    private static boolean hadQuarters(ImpIpgLoadMonfRow row) {
        return nz(row.iilmrQ1()) || nz(row.iilmrQ2()) || nz(row.iilmrQ3()) || nz(row.iilmrQ4());
    }

    private static boolean nz(BigDecimal v) {
        return v != null && v.compareTo(BigDecimal.ZERO) != 0;
    }

    private static BigDecimal[] deriveQuarters(BigDecimal[] months, boolean keep) {
        BigDecimal[] q = new BigDecimal[4];
        if (!keep) {
            return q;
        }
        for (int i = 0; i < 4; i++) {
            BigDecimal sum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
            for (int m = 0; m < 3; m++) {
                sum = sum.add(FemsqMoney.nz(months[i * 3 + m]));
            }
            q[i] = sum.compareTo(BigDecimal.ZERO) == 0 ? null : FemsqMoney.roundMln(sum);
        }
        return q;
    }

    private static BigDecimal[] monthsOf(ImpIpgLoadMonfRow row) {
        return new BigDecimal[] {
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12()
        };
    }

    private static BigDecimal[] quartersOf(ImpIpgLoadMonfRow row) {
        return new BigDecimal[] {
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4()
        };
    }

    private static ImpIpgLoadMonfRow withMoney(
            ImpIpgLoadMonfRow row,
            BigDecimal limYear,
            BigDecimal[] q,
            BigDecimal[] m,
            boolean blockHard) {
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
                row.iilmrMergedInto(),
                blockHard,
                row.iilmrBlockStart(),
                row.iilmrBlockEnd(),
                row.iilmrNote(),
                row.iilmrCreated());
    }
}
