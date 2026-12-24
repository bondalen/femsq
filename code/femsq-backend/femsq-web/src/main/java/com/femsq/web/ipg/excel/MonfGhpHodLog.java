package com.femsq.web.ipg.excel;

import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_STATS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.SUCCESS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.WARNING;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.PROGPREP;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.web.ipg.excel.MonfDualBranchMerger.BranchStat;
import com.femsq.web.ipg.excel.MonfDualBranchMerger.GroupDetail;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * L1 G′ / H / блоки ROOT / PART для «Ход» (C2 §6.6.9.12.4 / inventory G8–G11).
 *
 * <p>RU-формулировки; для согласования года и месяцев — счётчики без буквы H, даже нулевые.
 */
public final class MonfGhpHodLog {

    /** Сколько детальных leaf оставлять под сводкой. */
    public static final int DEFAULT_DETAIL_TOP = 10;

    /** Сколько рассогласованных строек показывать отдельными блоками. */
    public static final int IBLOCK_SITE_TOP = 10;

    private MonfGhpHodLog() {
    }

    /** L2 заголовок G′ (читаемость §6.10.6.9 / G1). */
    public static final String G_TITLE = "Слияние двоящур (код + несколько филиалов)";

    /** L2 I-block (§6.6.9.13.0.3). */
    public static final String IBLOCK_TITLE = "Проверка блоков строек";

    /** L2 согласования лимита года с месяцами (бывший H). */
    public static final String YEAR_MONTHS_TITLE = "Согласование лимита года с месяцами";

    /**
     * Автор оси T: сумма года оставлена как в файле, сумма месяцев другая.
     */
    public static final String YEAR_KEPT_MONTHS_DIFFER =
            "сумма года оставлена как в файле, сумма месяцев другая";

    /**
     * Сверка оси T: год не равен сумме месяцев (автор, блок или нет разбивки).
     */
    public static final String YEAR_MONTHS_MISMATCH = "год не равен сумме месяцев";

    /**
     * Автор оси C: итог оставлен как в файле, сумма статей другая.
     */
    public static final String COST_KEPT_PARTS_DIFFER =
            "Всего оставлено как в файле, сумма статей другая";

    /**
     * Листья I-block.
     */
    public static List<String> iBlockSummaryLines(MonfBlockIdentityGate.Result gate) {
        Objects.requireNonNull(gate, "gate");
        List<String> lines = new ArrayList<>(4);
        lines.add("Строек с границами блока: " + gate.rootsChecked()
                + " · прошли проверку: " + gate.identified());
        lines.add("Год и месяцы: совпало " + gate.tOk()
                + " · округление " + gate.tQuantum()
                + " · " + YEAR_KEPT_MONTHS_DIFFER + " " + gate.tAuthor()
                + " · большое расхождение " + gate.tBlocked()
                + " · нет разбивки " + gate.tStruct());
        if (!gate.sumCheckPerformed()) {
            lines.add("Сверка суммы статей не выполнялась");
            for (String line : gate.logLines()) {
                if ("Режим ALL без фильтра сложения".equals(line)
                        || (line != null && line.startsWith("Фильтр без ролей"))) {
                    lines.add(line);
                    break;
                }
            }
            lines.add("Чтобы сверить, задайте фильтр: какие статьи складываются в «Всего», какие идут как «кроме того»");
        } else {
            lines.add("Сумма статей: совпало " + gate.cOk()
                    + " · округление " + gate.cQuantum()
                    + " · " + COST_KEPT_PARTS_DIFFER + " " + gate.cAuthor()
                    + " · сумма статей не сошлась " + gate.cBlocked()
                    + " · нет разбивки " + gate.cStruct());
        }
        return List.copyOf(lines);
    }

    /**
     * Closing I-block.
     *
     * <p>«Год не равен сумме месяцев» считает все отказы оси T: год оставлен
     * при другой сумме месяцев, большое расхождение и отсутствие разбивки —
     * как в «Проблемах» {@code 2.2.4}.
     */
    public static String iBlockClosing(MonfBlockIdentityGate.Result gate) {
        Objects.requireNonNull(gate, "gate");
        String counts = "Проверено " + gate.rootsChecked()
                + " · прошли проверку " + gate.identified()
                + " · " + YEAR_MONTHS_MISMATCH + " " + yearMismatchCount(gate)
                + " · сумма статей не сошлась " + (gate.cBlocked() + gate.cAuthor());
        if (mismatchedBlocks(gate) > 0) {
            return "Подготовка не завершена · рассогласованных блоков строек "
                    + mismatchedBlocks(gate) + " · " + counts;
        }
        return counts;
    }

    /**
     * Отказы оси «год и месяцы»: автор (год оставлен, месяцы другие), блок и нет разбивки.
     *
     * @param gate итог проверки блоков
     */
    public static int yearMismatchCount(MonfBlockIdentityGate.Result gate) {
        Objects.requireNonNull(gate, "gate");
        return gate.tBlocked() + gate.tAuthor() + gate.tStruct();
    }

    /**
     * Стройки, которые не прошли проверку блока (не identified).
     */
    public static int mismatchedBlocks(MonfBlockIdentityGate.Result gate) {
        Objects.requireNonNull(gate, "gate");
        return Math.max(0, gate.rootsChecked() - gate.identified());
    }

    /**
     * Вложенные блоки отказа: одна стройка — один span, не больше {@link #IBLOCK_SITE_TOP}.
     */
    public static void appendFailCardSpans(
            ImpIpgLoadLogContext logCtx, List<MonfBlockIdentityGate.FailCard> cards) {
        Objects.requireNonNull(logCtx, "logCtx");
        if (cards == null || cards.isEmpty()) {
            return;
        }
        int shown = Math.min(cards.size(), IBLOCK_SITE_TOP);
        for (int i = 0; i < shown; i++) {
            MonfBlockIdentityGate.FailCard card = cards.get(i);
            String span = logCtx.beginSpan(
                    WARNING, PROGPREP, PROGPREP_START, ImpIpgLoadLogContext.esc(card.title()));
            for (String line : card.lines()) {
                logCtx.append(WARNING, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            logCtx.endSpan(span, WARNING, PROGPREP, PROGPREP_END, "Блок в запись не идёт");
        }
        if (cards.size() > shown) {
            logCtx.append(WARNING, PROGPREP, PROGPREP_STATS,
                    "ещё " + (cards.size() - shown)
                            + " строек с рассогласованностью сумм");
        }
    }

    /**
     * Вводная к списку округления копейки оси «год и месяцы».
     *
     * @param n сколько строек поправлено квантом
     * @return фраза для «Хода»; {@code null}, если округлений нет
     */
    public static String quantumYearMonthsIntro(int n) {
        if (n <= 0) {
            return null;
        }
        return "Округление копейки: год и месяцы, " + n + " " + siteWord(n)
                + ". Лимит года не менялся, разница ушла в декабрь.";
    }

    /**
     * Склонение «стройка» для вводной округления.
     */
    static String siteWord(int n) {
        int abs = Math.abs(n);
        int mod100 = abs % 100;
        int mod10 = abs % 10;
        if (mod100 >= 11 && mod100 <= 14) {
            return "строек";
        }
        if (mod10 == 1) {
            return "стройка";
        }
        if (mod10 >= 2 && mod10 <= 4) {
            return "стройки";
        }
        return "строек";
    }

    /**
     * Строки I-block, которые не входят в карточки строек (округление, служебные).
     */
    public static List<String> iBlockOtherLines(MonfBlockIdentityGate.Result gate) {
        Objects.requireNonNull(gate, "gate");
        java.util.HashSet<String> cardLines = new java.util.HashSet<>();
        if (gate.failCards() != null) {
            for (MonfBlockIdentityGate.FailCard card : gate.failCards()) {
                cardLines.addAll(card.lines());
            }
        }
        List<String> out = new ArrayList<>();
        String intro = quantumYearMonthsIntro(gate.tQuantum());
        if (intro != null) {
            out.add(intro);
        }
        if (gate.logLines() != null) {
            for (String line : gate.logLines()) {
                if (line != null && !cardLines.contains(line)) {
                    out.add(line);
                }
            }
        }
        return List.copyOf(out);
    }

    /**
     * Детали согласования года и месяцев после привязки ИП: вводная округления, затем строки.
     *
     * @param quantum сколько строек поправлено квантом
     * @param lines   листья нормализатора
     */
    public static List<String> hDetailLines(int quantum, List<String> lines) {
        List<String> out = new ArrayList<>();
        String intro = quantumYearMonthsIntro(quantum);
        if (intro != null) {
            out.add(intro);
        }
        if (lines != null) {
            out.addAll(lines);
        }
        return List.copyOf(out);
    }

    /**
     * Листья слияния двоящур (код + ≥2 филиала до D).
     *
     * <p>«Слитые строки» = excel-строки с lim≠0, не носитель ({@code merged_into});
     * не статьи stCost и не пересечение имён (I-block note 26-1215).
     *
     * @param alreadyMergedCount сколько строк staging уже с {@code merged_into} до этого прогона
     */
    public static List<String> gSummaryLines(
            int groups, int mergedRows, int persisted, int alreadyMergedCount) {
        List<String> lines = new ArrayList<>(4);
        lines.add("Групп с ≥2 филиалами на один код: " + groups);
        if (groups == 0) {
            if (alreadyMergedCount > 0) {
                lines.add("Уже слито ранее · excel-строк с mergedInto = " + alreadyMergedCount);
                lines.add("Повторное слияние не требуется (для прогона G′ с нуля — сначала «Разобрать»)");
            } else {
                lines.add("На текущем листе Excel таких сочетаний нет");
                lines.add("(если двоящуры вынесены на другой лист или сведены к одному филиалу — это ожидаемо)");
            }
        } else {
            lines.add("Слито excel-строк (не носитель): " + mergedRows);
            lines.add("Записано изменений: " + persisted);
            lines.add("Правило: носитель — большая сумма лимита; при равенстве — меньший excelRow");
        }
        return List.copyOf(lines);
    }

    /**
     * Сводка G′ без учёта уже слитых (удобно в unit-тестах).
     */
    public static List<String> gSummaryLines(int groups, int mergedRows, int persisted) {
        return gSummaryLines(groups, mergedRows, persisted, 0);
    }

    /**
     * L3 на каждый двоящур (§6.10.6.12) — без простыни {@code merged=[…]}.
     */
    public static void appendGroupSpans(
            ImpIpgLoadLogContext logCtx, List<GroupDetail> groups) {
        Objects.requireNonNull(logCtx, "logCtx");
        if (groups == null || groups.isEmpty()) {
            return;
        }
        int n = 0;
        for (GroupDetail g : groups) {
            n++;
            String title = "Двоящур " + n + " · код " + ImpIpgLoadLogContext.esc(g.code());
            String span = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, title);
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "Филиалы: " + g.branches().size()
                            + " · " + branchNamesRu(g.branches()));
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS, perBranchLine(g));
            String carrierBranch = branchLabelRu(g.carrierBranch(), g.carrierOgKey());
            String carrierLine = "Носитель: excelRow " + g.carrierExcelRow()
                    + " · филиал " + carrierBranch
                    + " · лимит после слияния " + limRu(g.limAfterMerge());
            if (g.tieBreak()) {
                carrierLine += " · выбор по меньшему excelRow";
            }
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS, carrierLine);
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "Слито excel-строк (не носитель): " + g.donorCount()
                            + " (" + donorsByBranchRu(g) + ")"
                            + donorExcelTopRu(g.donorExcelTop()));
            logCtx.endSpan(span, SUCCESS, PROGPREP, PROGPREP_END,
                    "Слито · код " + ImpIpgLoadLogContext.esc(g.code())
                            + " · строк " + g.donorCount());
        }
    }

    /**
     * Closing слияния двоящур.
     */
    public static String gClosing(int groups, int mergedRows) {
        return "Готово · слияний " + groups + " · слито строк " + mergedRows;
    }

    static String branchNamesRu(List<BranchStat> branches) {
        if (branches == null || branches.isEmpty()) {
            return "—";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < branches.size(); i++) {
            if (i > 0) {
                sb.append(" · ");
            }
            sb.append(branchLabelRu(branches.get(i).label(), branches.get(i).ogKey()));
        }
        return sb.toString();
    }

    static String perBranchLine(GroupDetail g) {
        StringBuilder sb = new StringBuilder("По филиалам:");
        List<BranchStat> branches = g.branches();
        for (int i = 0; i < branches.size(); i++) {
            BranchStat b = branches.get(i);
            if (i > 0) {
                sb.append(" ·");
            }
            sb.append(' ')
                    .append(branchLabelRu(b.label(), b.ogKey()))
                    .append(" строк ")
                    .append(b.rowCount())
                    .append(" / лимит Σ ")
                    .append(limRu(b.limSum()));
        }
        return sb.toString();
    }

    static String donorsByBranchRu(GroupDetail g) {
        StringBuilder sb = new StringBuilder("по филиалам: ");
        List<BranchStat> branches = g.branches();
        Map<Integer, Integer> byOg = g.donorsByBranch();
        for (int i = 0; i < branches.size(); i++) {
            if (i > 0) {
                sb.append(" + ");
            }
            int og = branches.get(i).ogKey();
            sb.append(byOg.getOrDefault(og, 0));
        }
        return sb.toString();
    }

    static String donorExcelTopRu(List<Integer> excelRows) {
        if (excelRows == null || excelRows.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(" · excelRow доноров (первые ");
        sb.append(excelRows.size()).append("): ");
        for (int i = 0; i < excelRows.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(excelRows.get(i));
        }
        return sb.toString();
    }

    static String branchLabelRu(String label, int ogKey) {
        if (label != null && !label.isBlank()) {
            return "«" + ImpIpgLoadLogContext.esc(label.trim()) + "»";
        }
        return "организация #" + ogKey;
    }

    static String limRu(BigDecimal lim) {
        if (lim == null) {
            return "0";
        }
        return lim.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    /**
     * Листья согласования года и месяцев (всегда, в т.ч. нули).
     *
     * @param withIpg    стройки с пунктом ИП (год и месяцы сверяются и для отказных блоков)
     * @param writable   стройки к записи: пункт ИП есть, блок не закрыт
     * @param quantum    округление копейки
     * @param author     год совпал с пунктом, месяцы другие — сумма года оставлена как в файле
     * @param blocked    большое расхождение
     * @param struct     нет помесячной разбивки
     * @param ok         год совпал с суммой месяцев
     */
    public static List<String> hSummaryLines(
            int withIpg,
            int writable,
            int quantum,
            int author,
            int blocked,
            int struct,
            int ok) {
        List<String> lines = new ArrayList<>(7);
        lines.add("С пунктом ИП: " + withIpg + " · к записи: " + writable);
        lines.add("Год совпал с суммой месяцев: " + ok);
        lines.add("Исправлено округлением копейки: " + quantum);
        lines.add("Год совпал с пунктом ИП, сумма месяцев другая: " + author);
        lines.add("Заблокировано (большое расхождение): " + blocked);
        lines.add("Нет помесячной разбивки: " + struct);
        if (author > 0) {
            lines.add("Лимит года не менялся, чтобы не потерять привязку к пункту ИП");
        }
        return List.copyOf(lines);
    }

    /**
     * Closing согласования года и месяцев.
     */
    public static String hClosing(int processed, int ok, int quantum, int author, int blocked, int struct) {
        int settled = ok + quantum;
        if (author + blocked + struct <= 0) {
            if (quantum > 0) {
                return "Готово · согласовано " + settled + " из " + processed
                        + " · исправлено округлением " + quantum;
            }
            return "Готово · согласовано " + settled + " из " + processed;
        }
        return "Есть расхождения: " + YEAR_MONTHS_MISMATCH + " · не пойдут в запись "
                + (author + blocked + struct);
    }

    /**
     * Строка после привязки: пункт ИП со стройки на статьи блока.
     *
     * @param persisted сколько строк реально обновлено
     */
    public static String partIpgBindLine(int persisted) {
        if (persisted <= 0) {
            return "Пункт ИП на статьи блока: все статьи уже имели пункт стройки";
        }
        return "Пункт ИП на статьи блока: проставлено " + persisted;
    }

    /**
     * Стройки с пунктом ИП, которые могут пойти в запись: корень, не слиты, блок не закрыт.
     *
     * @param rows строки staging после согласования года
     */
    public static int writableRootCount(List<ImpIpgLoadMonfRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (ImpIpgLoadMonfRow row : rows) {
            if (row == null) {
                continue;
            }
            if ("ROOT".equals(row.iilmrRole())
                    && row.iilmrIpgPn() != null
                    && row.iilmrMergedInto() == null
                    && row.iilmrStcKey() == null
                    && !row.iilmrBlockHard()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Closing L1 сопоставления с пунктами ИП.
     *
     * @param stamped     привязано строек
     * @param candidates  строек к привязке
     * @param articles    статей с пунктом
     * @param queue       очередь сверки
     */
    public static String afterIpgpClosing(int stamped, int candidates, int articles, int queue) {
        return "Сопоставление с пунктами ИП: привязано " + stamped
                + " из " + candidates
                + " · статей с пунктом " + articles
                + " · очередь сверки " + queue;
    }

    /**
     * Closing L0 «Подготовка».
     *
     * @param filterLabel подпись фильтра
     * @param sites       строек
     * @param ipgPoints   пунктов ИП
     * @param moneyFixed  правок суммы
     * @param yearBlocked строк с блоком года
     * @param mismatched  рассогласованных блоков строек
     */
    public static String prepClosing(
            String filterLabel,
            int sites,
            int ipgPoints,
            int moneyFixed,
            int yearBlocked,
            int mismatched) {
        return prepClosing(filterLabel, sites, ipgPoints, moneyFixed, yearBlocked, mismatched, false);
    }

    /**
     * Closing L0 «Подготовка» с учётом отказа блока итогов агента (§6.11.9.2).
     *
     * @param totalsRefused противоречие блока итогов агента
     */
    public static String prepClosing(
            String filterLabel,
            int sites,
            int ipgPoints,
            int moneyFixed,
            int yearBlocked,
            int mismatched,
            boolean totalsRefused) {
        Objects.requireNonNull(filterLabel, "filterLabel");
        String counts = "строек " + sites
                + " · пунктов ИП " + ipgPoints
                + " · сумм±" + moneyFixed
                + (yearBlocked > 0 ? " · блок " + yearBlocked : "");
        if (mismatched > 0 || totalsRefused) {
            StringBuilder sb = new StringBuilder("Подготовка не завершена · ").append(filterLabel);
            if (totalsRefused) {
                sb.append(" · ").append(MonfAgentTotalsHodLog.BLOCK_CONTRADICTION);
            }
            if (mismatched > 0) {
                sb.append(" · рассогласованных блоков строек ").append(mismatched);
            }
            sb.append(" · ").append(counts);
            return sb.toString();
        }
        return "Подготовка завершена · " + counts;
    }

    /** L2 границы блоков строек. */
    public static final String BLOCKS_TITLE = "Границы блоков строек";

    /** L2 статьи фильтра на стройках. */
    public static final String PART_TITLE = "Статьи к записи по фильтру";

    /**
     * Листья «Границы блоков строек».
     *
     * @param rootsWithBounds ROOT с blockStart/End
     * @param rowsChanged     сколько строк реально обновлено
     */
    public static List<String> blocksSummaryLines(int rootsWithBounds, int rowsChanged) {
        List<String> lines = new ArrayList<>(2);
        lines.add("Строек с границами блока: " + rootsWithBounds);
        if (rowsChanged <= 0) {
            lines.add("Границы уже были или совпали с расчётом");
        } else {
            lines.add("Обновлены границы: " + rowsChanged);
        }
        return List.copyOf(lines);
    }

    /**
     * Closing блоки.
     */
    public static String blocksClosing(int rootsWithBounds) {
        return "Готово · строек с границами " + rootsWithBounds;
    }

    /**
     * Листья статей к записи по фильтру.
     *
     * @param filterLabel  подпись фильтра для оператора
     * @param bound        COST привязан к ROOT (∪∩filter)
     * @param filtered     COST_FILTERED вне фильтра
     * @param orphan       COST без блока/stc
     */
    public static List<String> partSummaryLines(
            String filterLabel,
            int bound,
            int filtered,
            int orphan) {
        Objects.requireNonNull(filterLabel, "filterLabel");
        List<String> lines = new ArrayList<>(3);
        lines.add("Фильтр статей: " + filterLabel);
        lines.add("К записи: " + bound + " · вне фильтра: " + filtered);
        if (orphan > 0) {
            lines.add("Без блока или статьи: " + orphan);
        }
        return List.copyOf(lines);
    }

    /**
     * Closing PART.
     */
    public static String partClosing(int bound, int filtered) {
        return "Готово · к записи " + bound + " · вне фильтра " + filtered;
    }

    /**
     * Closing L1 до сопоставления с пунктами ИП.
     */
    public static String beforeIpgpClosing(
            int sites,
            int uniqueCodes,
            int branches,
            int identified,
            int rootsChecked,
            int merges,
            int mismatched) {
        return beforeIpgpClosing(
                sites, uniqueCodes, branches, identified, rootsChecked, merges, mismatched, false);
    }

    /**
     * Closing L1 до сопоставления с учётом отказа блока итогов агента (§6.11.9.2).
     */
    public static String beforeIpgpClosing(
            int sites,
            int uniqueCodes,
            int branches,
            int identified,
            int rootsChecked,
            int merges,
            int mismatched,
            boolean totalsRefused) {
        String counts = "строек " + sites
                + " · кодов " + uniqueCodes
                + " · филиалов " + branches
                + " · проверка блоков " + identified + "/" + rootsChecked
                + " · слияний " + merges;
        if (mismatched > 0 || totalsRefused) {
            StringBuilder sb = new StringBuilder("Подготовка не завершена");
            if (totalsRefused) {
                sb.append(" · ").append(MonfAgentTotalsHodLog.BLOCK_CONTRADICTION);
            }
            if (mismatched > 0) {
                sb.append(" · рассогласованных блоков строек ").append(mismatched);
            }
            sb.append(" · ").append(counts);
            return sb.toString();
        }
        return counts;
    }

    /**
     * Агрегат orphan PART в «Проблемы».
     */
    public static String partOrphanProblemLine(int orphanCount) {
        if (orphanCount <= 0) {
            return null;
        }
        return "PART · COST без блока/stc ≈ " + orphanCount
                + " (детали — L1 PART)";
    }

    /**
     * Обрезает детальный список leaf до topN.
     */
    public static List<String> takeDetails(List<String> detailLines, int topN) {
        if (detailLines == null || detailLines.isEmpty()) {
            return List.of();
        }
        int limit = Math.max(0, topN);
        if (detailLines.size() <= limit) {
            return List.copyOf(detailLines);
        }
        List<String> out = new ArrayList<>(limit + 1);
        out.addAll(detailLines.subList(0, limit));
        out.add("… ещё " + (detailLines.size() - limit) + " строк");
        return List.copyOf(out);
    }
}
