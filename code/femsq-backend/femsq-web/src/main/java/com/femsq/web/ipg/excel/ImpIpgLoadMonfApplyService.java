package com.femsq.web.ipg.excel;

import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MERGE_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MERGE_ROW_ERR;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MERGE_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MERGE_STATS;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_END;
import static com.femsq.web.ipg.excel.ImpIpgMonfStageLog.Stage;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.ERROR;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.SUCCESS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.WARNING;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.MERGE;

import com.femsq.database.exception.DaoException;
import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.ipglog.ImpIpgLoadLogLevel;
import com.femsq.database.model.ImpIpgLoad;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgMonfApplyResult;
import com.femsq.database.model.IpgUtPlMonthSeriesWrite;
import com.femsq.database.model.IpgUtPlPnLmMnCell;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.IpgUtPlService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * Set-based MERGE Monf staging → {@code ipgUtPlP} / LmMn@212 (C2 §6.6.7 · §6.10.6.3 «Ход»).
 *
 * <p>Читает строки после ProgPrep G+H (не re-parse Excel). Кандидаты — через
 * {@link MonfStagingWriteSelector}; запись — {@link IpgUtPlService#applyTotalMonths212}.
 * Журнал каждого вызова (в т.ч. dry-run) <strong>перезаписывает</strong> этап 3 в
 * {@code iilmResults} (префикс L0 1–2 сохраняется).
 */
@Service
public class ImpIpgLoadMonfApplyService {

    private static final Logger log = Logger.getLogger(ImpIpgLoadMonfApplyService.class.getName());
    private static final int MAX_PROBLEMS = 40;
    private static final int TOP_N = 15;

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadService loadService;
    private final ImpIpgLoadMonfStagingService stagingService;
    private final IpgUtPlService utPlService;
    private final MonfStcFilterResolver filterResolver;

    public ImpIpgLoadMonfApplyService(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadService loadService,
            ImpIpgLoadMonfStagingService stagingService,
            IpgUtPlService utPlService,
            MonfStcFilterResolver filterResolver) {
        this.monfService = Objects.requireNonNull(monfService, "monfService");
        this.loadService = Objects.requireNonNull(loadService, "loadService");
        this.stagingService = Objects.requireNonNull(stagingService, "stagingService");
        this.utPlService = Objects.requireNonNull(utPlService, "utPlService");
        this.filterResolver = Objects.requireNonNull(filterResolver, "filterResolver");
    }

    /**
     * MERGE из staging (или dryRun).
     *
     * @param monfKey ключ Monf ({@code iilmUtPl} обязателен; staging после ProgPrep)
     * @param dryRun  true — только отбор (домен не пишет); журнал этапа 3 персистится
     */
    public ImpIpgMonfApplyResult apply(int monfKey, boolean dryRun) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        if (monf.iilmUtPl() == null) {
            throw new DaoException("У Monf=" + monfKey + " не задан план UtPl (iilmUtPl)");
        }
        int utPlKey = monf.iilmUtPl();
        ImpIpgLoad load = loadService.getLoad(monf.iilmLoad())
                .orElseThrow(() -> new DaoException("impIpgLoad не найден: " + monf.iilmLoad()));
        int ipgKey = load.iilIpg();

        List<ImpIpgLoadMonfRow> staging = stagingService.listRowsByMonf(monfKey);
        if (staging.isEmpty()) {
            throw new DaoException(
                    "Staging Monf=" + monfKey + " пуст — сначала progPrepImpIpgLoadMonf");
        }

        ImpIpgLoadLogContext logCtx = new ImpIpgLoadLogContext(monfKey);
        ImpIpgMonfStageLog.Frame frame = ImpIpgMonfStageLog.begin(
                logCtx,
                Stage.APPLY,
                monfLabel(monf),
                dryRun,
                monf.iilmResults());
        String root = frame.activeSpanId();

        log.info(() -> "mergeMonf monf=" + monfKey + " utPl=" + utPlKey
                + " ipg=" + ipgKey + " staging=" + staging.size() + " dryRun=" + dryRun);

        // L1 Режим (§6.10.6.3)
        String modeSpan = logCtx.beginSpan(INFO, MERGE, MERGE_START, "Режим");
        logCtx.append(INFO, MERGE, MERGE_STATS,
                "dryRun=" + dryRun + " · utPl=" + utPlKey + " · staging=" + staging.size());
        logCtx.endSpan(modeSpan, SUCCESS, MERGE, MERGE_END,
                dryRun ? "Проверка (без записи)" : "Запись в план");

        // L1 Отбор @212
        String selectSpan = logCtx.beginSpan(INFO, MERGE, MERGE_START, "Отбор @212");
        MonfStagingWriteSelector.Result selected = MonfStagingWriteSelector.select(staging);
        logCtx.append(INFO, MERGE, MERGE_STATS,
                "кандидаты=" + selected.candidateCount()
                        + " · к записи=" + selected.writers().size()
                        + " · блок=" + selected.blockedCount()
                        + " · dualSkip=" + selected.duplicateSkipCount()
                        + " · mergedSkip=" + selected.mergedSkipCount());
        List<String> selectNotes = selected.logLines() == null
                ? List.of()
                : selected.logLines();
        if (!selectNotes.isEmpty()) {
            String skipSpan = logCtx.beginSpan(INFO, MERGE, MERGE_START, "Блок / пропуск · top-N");
            appendTopN(logCtx, INFO, selectNotes, TOP_N);
            logCtx.endSpan(skipSpan, SUCCESS, MERGE, MERGE_END,
                    "строк " + Math.min(selectNotes.size(), TOP_N)
                            + (selectNotes.size() > TOP_N ? "+" : ""));
        }
        logCtx.endSpan(selectSpan, SUCCESS, MERGE, MERGE_END,
                "к записи " + selected.writers().size()
                        + " из " + selected.candidateCount());

        // L1 Нормализация @212 (dry: «к записи»; write — bulk §6.6.11 после PART)
        String writeTitle = dryRun ? "К записи @212" : "Нормализация @212";
        String writeSpan = logCtx.beginSpan(INFO, MERGE, MERGE_START, writeTitle);
        int applied = 0;
        int errors = 0;
        List<String> problems = new ArrayList<>();
        List<String> rowErrors = new ArrayList<>();
        List<IpgUtPlMonthSeriesWrite> bulk = new ArrayList<>();

        for (ImpIpgLoadMonfRow row : selected.writers()) {
            String label = "row " + row.iilmrExcelRow() + " " + row.iilmrCode()
                    + " pn=" + row.iilmrIpgPn();
            if (dryRun) {
                applied++;
                continue;
            }
            try {
                bulk.add(utPlService.normalizeApplySeries(
                        row.iilmrIpgPn(),
                        212,
                        monthsOf(row),
                        row.iilmrLimYear(),
                        quartersOf(row)));
                applied++;
                log.fine(() -> "mergeMonf normalize " + label);
            } catch (RuntimeException ex) {
                errors++;
                String msg = label + ": " + ex.getMessage();
                addProblem(problems, msg);
                rowErrors.add(msg);
                logCtx.append(ERROR, MERGE, MERGE_ROW_ERR, ImpIpgLoadLogContext.esc(msg));
                log.log(Level.WARNING, "mergeMonf row failed monf=" + monfKey
                        + " code=" + row.iilmrCode(), ex);
            }
        }
        logCtx.append(INFO, MERGE, MERGE_STATS,
                "normalized@212=" + applied + " · errors=" + errors);
        if (!rowErrors.isEmpty()) {
            String errSpan = logCtx.beginSpan(ERROR, MERGE, MERGE_START, "Ошибки строк · top-N");
            appendTopN(logCtx, ERROR, rowErrors, TOP_N);
            logCtx.endSpan(errSpan, ERROR, MERGE, MERGE_END, "ошибок " + rowErrors.size());
        }
        logCtx.endSpan(
                writeSpan,
                errors > 0 ? WARNING : SUCCESS,
                MERGE,
                MERGE_END,
                (dryRun ? "к записи " : "к bulk=") + applied
                        + (errors > 0 ? " · errors=" + errors : ""));

        // L1 PART
        String partSpan = logCtx.beginSpan(INFO, MERGE, MERGE_START, "PART");
        MonfStagingPartWriteSelector.Result parts = MonfStagingPartWriteSelector.select(staging);
        logCtx.append(INFO, MERGE, MERGE_STATS,
                "select: candidates=" + parts.candidateCount()
                        + " · writers=" + parts.writers().size()
                        + " · blocked=" + parts.blockedCount()
                        + " · dupSkip=" + parts.duplicateSkipCount());
        List<String> partNotes = parts.logLines() == null ? List.of() : parts.logLines();
        int partApplied = 0;
        List<String> partErrors = new ArrayList<>();
        for (ImpIpgLoadMonfRow row : parts.writers()) {
            String label = "PART row " + row.iilmrExcelRow()
                    + " stc=" + row.iilmrStcKey() + " pn=" + row.iilmrIpgPn();
            if (dryRun) {
                partApplied++;
                continue;
            }
            try {
                bulk.add(utPlService.normalizeApplySeries(
                        row.iilmrIpgPn(),
                        row.iilmrStcKey(),
                        monthsOf(row),
                        row.iilmrLimYear(),
                        quartersOf(row)));
                partApplied++;
            } catch (RuntimeException ex) {
                errors++;
                String msg = label + ": " + ex.getMessage();
                addProblem(problems, msg);
                partErrors.add(msg);
                logCtx.append(ERROR, MERGE, MERGE_ROW_ERR, ImpIpgLoadLogContext.esc(msg));
            }
        }
        logCtx.append(INFO, MERGE, MERGE_STATS, "PART normalized=" + partApplied);
        if (!partNotes.isEmpty() || !partErrors.isEmpty()) {
            String partDetail = logCtx.beginSpan(
                    partErrors.isEmpty() ? INFO : WARNING,
                    MERGE,
                    MERGE_START,
                    partErrors.isEmpty() ? "PART заметки · top-N" : "Ошибки PART · top-N");
            List<String> detail = new ArrayList<>(partNotes);
            detail.addAll(partErrors);
            appendTopN(logCtx, partErrors.isEmpty() ? INFO : ERROR, detail, TOP_N);
            logCtx.endSpan(
                    partDetail,
                    partErrors.isEmpty() ? SUCCESS : WARNING,
                    MERGE,
                    MERGE_END,
                    "строк " + Math.min(detail.size(), TOP_N));
        }
        logCtx.endSpan(partSpan, SUCCESS, MERGE, MERGE_END, "PART к bulk=" + partApplied);

        // L1 Bulk запись §6.6.11 — одна JDBC-сессия (#tmp)
        boolean bulkOk = false;
        if (!dryRun && !bulk.isEmpty()) {
            String bulkSpan = logCtx.beginSpan(INFO, MERGE, MERGE_START, "Bulk запись");
            try {
                utPlService.applyMonthSeriesBatch(utPlKey, bulk);
                bulkOk = true;
                logCtx.append(INFO, MERGE, MERGE_STATS,
                        "series=" + bulk.size()
                                + " · @212=" + applied
                                + " · PART=" + partApplied);
                logCtx.endSpan(bulkSpan, SUCCESS, MERGE, MERGE_END,
                        "записано series=" + bulk.size());
            } catch (RuntimeException ex) {
                errors++;
                String msg = "bulk write: " + ex.getMessage();
                addProblem(problems, msg);
                logCtx.append(ERROR, MERGE, MERGE_ROW_ERR, ImpIpgLoadLogContext.esc(msg));
                logCtx.endSpan(bulkSpan, ERROR, MERGE, MERGE_END, "ошибка bulk");
                log.log(Level.SEVERE, "applyMonthSeriesBatch failed monf=" + monfKey, ex);
            }
        }

        // L1 §6.7.x gate: ∀m ΣPART(m) == @212(m) после записи (диагностика, без rollback)
        if (bulkOk) {
            MonfStcFilterProfile filter = filterResolver.resolve(monf.iilmStcFilter());
            Set<Integer> partKeys = new HashSet<>(filter.effectivePartWhitelist());
            boolean scoped = !filter.loadAll();
            // CM: после ALL→TRIPLET/CUSTOM —
            // 1) снести LmMn вне whitelist ∪ {212};
            // 2) у пунктов с PART в bulk — снести whitelist-статьи, не писавшиеся в этом Apply
            //    (иначе stale 195 после смены фильтра, когда в Excel PART только 172/187).
            if (scoped && !partKeys.isEmpty()) {
                Set<Integer> keep = new HashSet<>(partKeys);
                keep.add(212);
                Set<Integer> touched = new HashSet<>();
                Map<Integer, Set<Integer>> writtenByPn = new HashMap<>();
                for (IpgUtPlMonthSeriesWrite w : bulk) {
                    touched.add(w.ipgpKey());
                    writtenByPn
                            .computeIfAbsent(w.ipgpKey(), ignored -> new HashSet<>())
                            .add(w.stCost());
                }
                int purged = utPlService.deleteLmMnOutsideKeepStc(utPlKey, touched, keep);
                int purgedStalePart = 0;
                for (Map.Entry<Integer, Set<Integer>> e : writtenByPn.entrySet()) {
                    boolean hasPart = e.getValue().stream().anyMatch(partKeys::contains);
                    if (!hasPart) {
                        continue;
                    }
                    Set<Integer> keepWritten = new HashSet<>(e.getValue());
                    keepWritten.add(212);
                    purgedStalePart += utPlService.deleteLmMnOutsideKeepStc(
                            utPlKey, Set.of(e.getKey()), keepWritten);
                }
                if (purged + purgedStalePart > 0) {
                    logCtx.append(INFO, MERGE, MERGE_STATS,
                            "CM purge · вне фильтра " + purged
                                    + " · stale PART " + purgedStalePart
                                    + " · пунктов " + touched.size());
                }
            }
            List<IpgUtPlPnLmMnCell> cells = utPlService.listLmMnByPlan(utPlKey);
            MonfMonthPartAxisGate.Result monthAxis = MonfMonthPartAxisGate.evaluate(
                    cells, partKeys, scoped);
            boolean monthWarn = monthAxis.mismatchMonths() > 0;
            String monthSpan = logCtx.beginSpan(
                    monthWarn ? WARNING : INFO, MERGE, MERGE_START, "Месяц×PART (C-m)");
            logCtx.append(INFO, MERGE, MERGE_STATS,
                    "ok=" + monthAxis.okPlPn() + "/" + monthAxis.checkedPlPn()
                            + " · δm=" + monthAxis.mismatchMonths());
            if (monthWarn) {
                List<String> lines = new ArrayList<>();
                for (MonfMonthPartAxisGate.MonthMismatch miss : monthAxis.mismatches()) {
                    lines.add(MonfMonthPartAxisGate.formatMismatch(miss));
                    if (lines.size() >= TOP_N) {
                        break;
                    }
                }
                appendTopN(logCtx, WARNING, lines, TOP_N);
                addProblem(problems, "monthC δm=" + monthAxis.mismatchMonths()
                        + " · ok=" + monthAxis.okPlPn() + "/" + monthAxis.checkedPlPn());
            }
            logCtx.endSpan(
                    monthSpan,
                    monthWarn ? WARNING : SUCCESS,
                    MERGE,
                    MERGE_END,
                    "C-m " + monthAxis.okPlPn() + "/" + monthAxis.checkedPlPn()
                            + (monthWarn ? " · δm=" + monthAxis.mismatchMonths() : ""));
        }

        // L1 Проблемы (только реальные; WARN → open через level)
        if (!problems.isEmpty()) {
            String probSpan = logCtx.beginSpan(WARNING, MERGE, MERGE_START,
                    "Проблемы · " + problems.size());
            appendTopN(logCtx, WARNING, problems, Math.min(MAX_PROBLEMS, TOP_N));
            logCtx.endSpan(probSpan, WARNING, MERGE, MERGE_END,
                    "проблем " + problems.size());
        }

        ImpIpgLoadLogLevel endLevel = errors > 0 ? WARNING : SUCCESS;
        ImpIpgMonfStageLog.endActive(
                logCtx,
                root,
                endLevel,
                MONF_END,
                (dryRun ? "Проверка: к записи " : "Записано ")
                        + applied + " из " + selected.candidateCount()
                        + (errors > 0 ? " · ошибок " + errors : ""),
                Stage.APPLY);

        String logHtml = ImpIpgMonfStageLog.persist(
                logCtx, frame, true, monfService::updateResults, monfKey, log);

        return new ImpIpgMonfApplyResult(
                monfKey,
                utPlKey,
                ipgKey,
                dryRun,
                selected.candidateCount(),
                applied,
                selected.mergedSkipCount(),
                selected.duplicateSkipCount() + selected.blockedCount(),
                errors,
                List.copyOf(problems),
                logHtml);
    }

    /** Подпись файла для шапки этапа лога. */
    private static String monfLabel(ImpIpgLoadMonf monf) {
        String nm = monf.iilmNm();
        if (nm != null && !nm.isBlank()) {
            return ImpIpgLoadLogContext.esc(nm.trim());
        }
        return "#" + monf.iilmKey();
    }

    private static void appendTopN(
            ImpIpgLoadLogContext logCtx,
            ImpIpgLoadLogLevel level,
            List<String> lines,
            int limit) {
        int shown = Math.min(lines.size(), limit);
        for (int i = 0; i < shown; i++) {
            logCtx.append(level, MERGE, MERGE_STATS, ImpIpgLoadLogContext.esc(lines.get(i)));
        }
        if (lines.size() > shown) {
            logCtx.append(level, MERGE, MERGE_STATS,
                    "… ещё " + (lines.size() - shown) + " строк");
        }
    }

    private static List<BigDecimal> monthsOf(ImpIpgLoadMonfRow row) {
        // ArrayList: List.of запрещает null (месяцы без сумм).
        List<BigDecimal> months = new ArrayList<>(12);
        months.add(row.iilmrM01());
        months.add(row.iilmrM02());
        months.add(row.iilmrM03());
        months.add(row.iilmrM04());
        months.add(row.iilmrM05());
        months.add(row.iilmrM06());
        months.add(row.iilmrM07());
        months.add(row.iilmrM08());
        months.add(row.iilmrM09());
        months.add(row.iilmrM10());
        months.add(row.iilmrM11());
        months.add(row.iilmrM12());
        return months;
    }

    private static List<BigDecimal> quartersOf(ImpIpgLoadMonfRow row) {
        if (row.iilmrQ1() == null && row.iilmrQ2() == null
                && row.iilmrQ3() == null && row.iilmrQ4() == null) {
            return List.of();
        }
        List<BigDecimal> quarters = new ArrayList<>(4);
        quarters.add(row.iilmrQ1());
        quarters.add(row.iilmrQ2());
        quarters.add(row.iilmrQ3());
        quarters.add(row.iilmrQ4());
        return quarters;
    }

    private static void addProblem(List<String> problems, String message) {
        if (problems.size() < MAX_PROBLEMS) {
            problems.add(message);
        }
    }
}
