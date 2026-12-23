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
            List<String> logLines,
            List<FailCard> failCards) {
    }

    /**
     * Карточка отказа одной стройки для вложенного блока «Хода».
     *
     * @param title заголовок: код · схема · строка Excel · вид
     * @param lines тело карточки
     */
    public record FailCard(String title, List<String> lines) {
    }

    /**
     * Проверяет каждый ROOT с границами блока: ось T; ось C к Σ COST∈filter при checkable.
     */
    public static Result evaluate(List<ImpIpgLoadMonfRow> input, MonfStcFilterProfile profile) {
        return evaluate(input, profile, MonfBlockHodContext.empty());
    }

    /**
     * Как {@link #evaluate(List, MonfStcFilterProfile)} с контекстом карточки оператора.
     */
    public static Result evaluate(
            List<ImpIpgLoadMonfRow> input,
            MonfStcFilterProfile profile,
            MonfBlockHodContext hod) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(profile, "profile");
        MonfBlockHodContext ctx = hod == null ? MonfBlockHodContext.empty() : hod;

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
        List<FailCard> failCards = new ArrayList<>();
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
                    log.add(quantumYearMonthsLine(root, axisT.deltaBefore()));
                }
                case AUTHOR_FIX -> {
                    tAuthor++;
                    tPass = false;
                    blockHard = true;
                    appendCard(log, failCards, root, ctx, "год не равен сумме месяцев",
                            yearMonthsDetail(root, axisT),
                            "Согласуйте лимит года с суммой месяцев в файле. Год не менялся, чтобы сохранить сверку с пунктом ИП.");
                }
                case BLOCK -> {
                    tBlocked++;
                    tPass = false;
                    blockHard = true;
                    appendCard(log, failCards, root, ctx, "год не равен сумме месяцев",
                            yearMonthsDetail(root, axisT),
                            "Согласуйте лимит года с суммой месяцев в файле.");
                }
                case STRUCT -> {
                    tStruct++;
                    tPass = false;
                    appendCard(log, failCards, root, ctx, "год не равен сумме месяцев",
                            List.of("Нет разбивки месяцев при заданном годе"),
                            "Заполните месяцы в файле либо обнулите год.");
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
                appendCard(log, failCards, root, ctx, "повтор ключа статьи",
                        dupDetails(input, root, dups, ctx),
                        "Оставьте в блоке одну строку каждой статьи.");
            } else if (!sumCheck) {
                cSkipped++;
                cPass = true;
            } else {
                Map<Integer, BigDecimal> amounts = firstRowAmounts(input, root);
                Map<Integer, String> names = articleNames(input, root, ctx);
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
                        appendCard(log, failCards, root, ctx, failKindRu(outcome),
                                failDetails(input, root, profile, outcome, names, ctx),
                                "Исправьте суммы в файле. Год не менялся. Приложение суммы не подставляет.");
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
                        appendCard(log, failCards, root, ctx, failKindRu(outcome),
                                failDetails(input, root, profile, outcome, names, ctx),
                                operatorAction(outcome));
                    }
                    case STRUCT -> {
                        cStruct++;
                        cPass = false;
                        appendCard(log, failCards, root, ctx, "нет разбивки сумм",
                                failDetails(input, root, profile, outcome, names, ctx),
                                "Заполните суммы статей в файле. Приложение суммы не подставляет.");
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
                List.copyOf(log),
                List.copyOf(failCards));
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
     * Имена статей: staging, пустые строки Excel, справочник.
     */
    static Map<Integer, String> articleNames(
            List<ImpIpgLoadMonfRow> input, ImpIpgLoadMonfRow root, MonfBlockHodContext ctx) {
        Map<Integer, String> names = firstRowNames(input, root);
        if (ctx != null) {
            for (MonfSkippedCostRow skip : skippedInBlock(root, ctx)) {
                names.putIfAbsent(skip.stcKey(), skip.name());
            }
            for (Map.Entry<Integer, String> e : ctx.catalogNames().entrySet()) {
                names.putIfAbsent(e.getKey(), e.getValue());
            }
        }
        return names;
    }

    private static List<MonfSkippedCostRow> skippedInBlock(
            ImpIpgLoadMonfRow root, MonfBlockHodContext ctx) {
        if (ctx == null || root.iilmrBlockStart() == null || root.iilmrBlockEnd() == null) {
            return List.of();
        }
        List<MonfSkippedCostRow> out = new ArrayList<>();
        for (MonfSkippedCostRow skip : ctx.skipped()) {
            if (skip.excelRow() >= root.iilmrBlockStart() && skip.excelRow() <= root.iilmrBlockEnd()) {
                out.add(skip);
            }
        }
        return out;
    }

    /**
     * Строка Excel статьи: staging, иначе пустая строка того же блока.
     */
    static Integer articleExcelRow(
            List<ImpIpgLoadMonfRow> input,
            ImpIpgLoadMonfRow root,
            int stcKey,
            MonfBlockHodContext ctx) {
        ImpIpgLoadMonfRow row = firstRows(input, root).get(stcKey);
        if (row != null) {
            return row.iilmrExcelRow();
        }
        for (MonfSkippedCostRow skip : skippedInBlock(root, ctx)) {
            if (skip.stcKey() == stcKey) {
                return skip.excelRow();
            }
        }
        return null;
    }

    private static void appendCard(
            List<String> log,
            List<FailCard> failCards,
            ImpIpgLoadMonfRow root,
            MonfBlockHodContext ctx,
            String kind,
            List<String> details,
            String action) {
        String code = root.iilmrCode() == null ? "" : root.iilmrCode();
        String scheme = "—";
        if (ctx != null) {
            String nm = ctx.schemeBySh().get(root.iilmrSh());
            if (nm != null && !nm.isBlank()) {
                scheme = nm.trim();
            }
        }
        List<String> lines = new ArrayList<>();
        lines.add("Рассогласованность сумм в блоке стройки");
        lines.add("Стройка " + code + " · схема " + scheme + " · строка Excel " + root.iilmrExcelRow());
        lines.add("Вид: " + kind);
        if (details != null) {
            lines.addAll(details);
        }
        lines.add("Блок в запись не идёт.");
        lines.add("Действие: " + action);
        log.addAll(lines);
        String title = code + " · схема " + scheme
                + " · строка Excel " + root.iilmrExcelRow()
                + " · " + kind;
        failCards.add(new FailCard(title, List.copyOf(lines)));
    }

    private static String failKindRu(MonfStcAddCheck.Outcome outcome) {
        boolean sum = false;
        boolean inc = false;
        if (outcome.fails() != null) {
            for (MonfStcAddCheck.Fail f : outcome.fails()) {
                if (f.kind() == MonfStcAddCheck.FailKind.SUM) {
                    sum = true;
                } else if (f.kind() == MonfStcAddCheck.FailKind.INCLUSIVE) {
                    inc = true;
                }
            }
        }
        if (inc && sum) {
            return "слагаемые не равны родителю и «кроме того» больше родителя";
        }
        if (inc) {
            return "«кроме того» больше родителя";
        }
        if (sum) {
            return "слагаемые не равны родителю";
        }
        return "сумма статей не сошлась";
    }

    private static String operatorAction(MonfStcAddCheck.Outcome outcome) {
        boolean inc = outcome.fails() != null && outcome.fails().stream()
                .anyMatch(f -> f.kind() == MonfStcAddCheck.FailKind.INCLUSIVE);
        boolean sum = outcome.fails() != null && outcome.fails().stream()
                .anyMatch(f -> f.kind() == MonfStcAddCheck.FailKind.SUM);
        if (inc && !sum) {
            return "Внесите сумму родителя и месяцы либо согласуйте «кроме того» с родителем. "
                    + "Приложение суммы не подставляет.";
        }
        return "Исправьте суммы в файле так, чтобы слагаемые сошлись с родителем. "
                + "Приложение суммы не подставляет.";
    }

    private static List<String> failDetails(
            List<ImpIpgLoadMonfRow> input,
            ImpIpgLoadMonfRow root,
            MonfStcFilterProfile profile,
            MonfStcAddCheck.Outcome outcome,
            Map<Integer, String> names,
            MonfBlockHodContext ctx) {
        List<String> details = new ArrayList<>();
        details.add("Всего " + MonfStcAddCheck.fmt(root.iilmrLimYear())
                + " · слагаемые корня " + MonfStcAddCheck.fmt(outcome.partsAmt()));
        if (outcome.fails() == null) {
            return details;
        }
        for (MonfStcAddCheck.Fail fail : outcome.fails()) {
            if (fail.kind() == MonfStcAddCheck.FailKind.SUM) {
                details.add(articleLine(
                        input, root, fail.parentStc(), fail.parentAmt(), names, ctx, "Родитель"));
                for (MonfStcFilterProfile.Member m : profile.summandsOf(fail.parentStc())) {
                    BigDecimal amt = firstRowAmounts(input, root).get(m.stcKey());
                    details.add(articleLine(
                            input, root, m.stcKey(), amt, names, ctx, "Слагаемое"));
                }
                details.add("Сумма слагаемых " + MonfStcAddCheck.fmt(fail.otherAmt()));
            } else {
                details.add(articleLine(
                        input, root, fail.parentStc(), fail.parentAmt(), names, ctx, "Родитель"));
                details.add(articleLine(
                        input, root, fail.childStc(), fail.otherAmt(), names, ctx, "Кроме того"));
            }
        }
        return details;
    }

    private static String articleLine(
            List<ImpIpgLoadMonfRow> input,
            ImpIpgLoadMonfRow root,
            int stc,
            BigDecimal amt,
            Map<Integer, String> names,
            MonfBlockHodContext ctx,
            String role) {
        Integer excel;
        if (stc == MonfStcFilterProfile.ROOT_STC) {
            excel = root.iilmrExcelRow();
        } else {
            excel = articleExcelRow(input, root, stc, ctx);
        }
        BigDecimal shown = stc == MonfStcFilterProfile.ROOT_STC ? root.iilmrLimYear() : amt;
        String rowPart = excel == null ? "строка Excel не найдена" : "строка Excel " + excel;
        String empty = "";
        if (stc != MonfStcFilterProfile.ROOT_STC
                && excel != null
                && (shown == null || shown.compareTo(BigDecimal.ZERO) == 0)
                && firstRows(input, root).get(stc) == null) {
            empty = " · ячейка года пустая";
        }
        return role + " " + (stc == MonfStcFilterProfile.ROOT_STC
                ? "212 «Всего»"
                : MonfStcAddCheck.label(stc, names))
                + " · " + rowPart
                + " · сумма " + MonfStcAddCheck.fmt(shown)
                + empty;
    }

    private static List<String> dupDetails(
            List<ImpIpgLoadMonfRow> input,
            ImpIpgLoadMonfRow root,
            List<Integer> dups,
            MonfBlockHodContext ctx) {
        List<String> details = new ArrayList<>();
        Map<Integer, String> names = articleNames(input, root, ctx);
        for (Integer stc : dups) {
            List<Integer> rows = new ArrayList<>();
            for (ImpIpgLoadMonfRow row : input) {
                if (!MonfBlockClassify.isPartCandidate(row) || row.iilmrStcKey() == null) {
                    continue;
                }
                if (row.iilmrStcKey() != stc) {
                    continue;
                }
                int er = row.iilmrExcelRow();
                if (root.iilmrBlockStart() != null && root.iilmrBlockEnd() != null
                        && er >= root.iilmrBlockStart() && er <= root.iilmrBlockEnd()) {
                    rows.add(er);
                }
            }
            details.add("Статья " + MonfStcAddCheck.label(stc, names) + " · строки Excel " + rows);
        }
        return details;
    }

    private static List<String> yearMonthsDetail(ImpIpgLoadMonfRow root, AggYearMonthsResult axisT) {
        BigDecimal months = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        for (BigDecimal m : monthsOf(root)) {
            months = months.add(FemsqMoney.nz(m));
        }
        return List.of(
                "Год " + MonfStcAddCheck.fmt(root.iilmrLimYear())
                        + " · сумма месяцев " + MonfStcAddCheck.fmt(months)
                        + (axisT == null || axisT.deltaBefore() == null
                                ? ""
                                : " · δ " + MonfStcAddCheck.fmt(axisT.deltaBefore())));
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
            case AUTHOR_FIX -> "расхождение, Всего оставлено как в файле";
            case BLOCK -> "не сошлась";
            case STRUCT -> "нет разбивки";
        };
    }

    /**
     * Строка округления копейки оси T для оператора: код, строка Excel, разница млн.
     *
     * @param root  корень блока
     * @param delta разница года и суммы месяцев до правки декабря
     */
    static String quantumYearMonthsLine(ImpIpgLoadMonfRow root, BigDecimal delta) {
        String code = root.iilmrCode() == null || root.iilmrCode().isBlank()
                ? "без кода"
                : root.iilmrCode().trim();
        return code
                + " · строка Excel " + root.iilmrExcelRow()
                + " · разница " + MonfCdHodLog.formatMlnLog(delta);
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
