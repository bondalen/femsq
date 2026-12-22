package com.femsq.web.ipg.excel;

import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_STATS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.SUCCESS;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.PROGPREP;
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

    private MonfGhpHodLog() {
    }

    /** L2 заголовок G′ (читаемость §6.10.6.9 / G1). */
    public static final String G_TITLE = "Слияние двоящур (код + несколько филиалов)";

    /** L2 I-block (§6.6.9.13.0.3). */
    public static final String IBLOCK_TITLE = "Проверка блоков строек";

    /** L2 согласования лимита года с месяцами (бывший H). */
    public static final String YEAR_MONTHS_TITLE = "Согласование лимита года с месяцами";

    /**
     * Листья I-block.
     */
    public static List<String> iBlockSummaryLines(MonfBlockIdentityGate.Result gate) {
        Objects.requireNonNull(gate, "gate");
        List<String> lines = new ArrayList<>(4);
        lines.add("Строек с границами блока: " + gate.rootsChecked()
                + " · к групповым операциям: " + gate.identified());
        lines.add("Год и месяцы: совпало " + gate.tOk()
                + " · округление " + gate.tQuantum()
                + " · год не менялся " + gate.tAuthor()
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
                    + " · год не менялся " + gate.cAuthor()
                    + " · не сошлась " + gate.cBlocked()
                    + " · нет разбивки " + gate.cStruct());
        }
        return List.copyOf(lines);
    }

    /**
     * Closing I-block.
     */
    public static String iBlockClosing(MonfBlockIdentityGate.Result gate) {
        Objects.requireNonNull(gate, "gate");
        return "Проверено " + gate.rootsChecked()
                + " · к групповым операциям " + gate.identified()
                + " · год не сошёлся " + gate.tBlocked()
                + " · сумма статей не сошлась " + (gate.cBlocked() + gate.cAuthor());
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
     * @param processed  стройки к записи с пунктом ИП
     * @param quantum    округление копейки
     * @param author     год совпал с пунктом, месяцы другие — год не менялся
     * @param blocked    большое расхождение
     * @param struct     нет помесячной разбивки
     * @param ok         год совпал с суммой месяцев
     */
    public static List<String> hSummaryLines(
            int processed,
            int quantum,
            int author,
            int blocked,
            int struct,
            int ok) {
        List<String> lines = new ArrayList<>(6);
        lines.add("Строек к записи (с пунктом ИП): " + processed);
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
        return "Есть расхождения: год не менялся · не пойдут в запись "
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
     * Листья «Блоки ROOT».
     *
     * @param rootsWithBounds ROOT с blockStart/End
     * @param rowsChanged     сколько строк реально обновлено
     */
    public static List<String> blocksSummaryLines(int rootsWithBounds, int rowsChanged) {
        List<String> lines = new ArrayList<>(2);
        lines.add("ROOT с границами блока = " + rootsWithBounds
                + " (excelRow start…end для PART)");
        lines.add("изменено строк = " + rowsChanged
                + (rowsChanged == 0
                ? " — границы уже были или совпали с расчётом"
                : " — записаны blockStart/blockEnd"));
        return List.copyOf(lines);
    }

    /**
     * Closing блоки.
     */
    public static String blocksClosing(int rootsWithBounds) {
        return "блоки ROOT=" + rootsWithBounds;
    }

    /**
     * Листья PART.
     *
     * @param filterLabel  сериализованный фильтр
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
        lines.add("фильтр stCost = " + filterLabel);
        lines.add("COST в блоках ROOT (к записи) = " + bound
                + " · вне фильтра = " + filtered
                + " · без блока/stc ≈ " + orphan);
        lines.add("bound ≈ COST из ∪ на стройках после фильтра; filtered → корзина 4");
        return List.copyOf(lines);
    }

    /**
     * Closing PART.
     */
    public static String partClosing(int bound, int filtered) {
        return "PART к записи=" + bound + " · вне фильтра=" + filtered;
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
