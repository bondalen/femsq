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
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.LOAD;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.MERGE;

import com.femsq.database.exception.DaoException;
import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.ipglog.ImpIpgLoadLogLevel;
import com.femsq.database.model.ImpIpgLoad;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgMonfApplyResult;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.IpgUtPlService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * Set-based MERGE Monf staging → {@code ipgUtPlP} / LmMn@212 (C2 §6.6.7 · §6.8 HTML-лог).
 *
 * <p>Читает строки после ProgPrep G+H (не re-parse Excel). Кандидаты — через
 * {@link MonfStagingWriteSelector}; запись — {@link IpgUtPlService#applyTotalMonths212}.
 * Журнал каждого вызова (в т.ч. dry-run) <strong>перезаписывает</strong> {@code iilmResults}.
 */
@Service
public class ImpIpgLoadMonfApplyService {

    private static final Logger log = Logger.getLogger(ImpIpgLoadMonfApplyService.class.getName());
    private static final int MAX_PROBLEMS = 40;

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadService loadService;
    private final ImpIpgLoadMonfStagingService stagingService;
    private final IpgUtPlService utPlService;

    public ImpIpgLoadMonfApplyService(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadService loadService,
            ImpIpgLoadMonfStagingService stagingService,
            IpgUtPlService utPlService) {
        this.monfService = Objects.requireNonNull(monfService, "monfService");
        this.loadService = Objects.requireNonNull(loadService, "loadService");
        this.stagingService = Objects.requireNonNull(stagingService, "stagingService");
        this.utPlService = Objects.requireNonNull(utPlService, "utPlService");
    }

    /**
     * MERGE из staging (или dryRun).
     *
     * @param monfKey ключ Monf ({@code iilmUtPl} обязателен; staging после ProgPrep)
     * @param dryRun  true — только отбор, без записи и без persist лога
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
                monfLabel(monf) + " · строк " + staging.size(),
                dryRun,
                monf.iilmResults());
        String root = frame.activeSpanId();

        log.info(() -> "mergeMonf monf=" + monfKey + " utPl=" + utPlKey
                + " ipg=" + ipgKey + " staging=" + staging.size() + " dryRun=" + dryRun);

        String mergeSpan = logCtx.beginSpan(INFO, MERGE, MERGE_START,
                dryRun ? "Отбор строк к записи" : "Запись строк плана");
        MonfStagingWriteSelector.Result selected = MonfStagingWriteSelector.select(staging);
        logCtx.append(INFO, MERGE, MERGE_STATS,
                "кандидаты=" + selected.candidateCount()
                        + " · к записи=" + selected.writers().size()
                        + " · блок=" + selected.blockedCount()
                        + " · пропуск (слияние)=" + selected.mergedSkipCount()
                        + " · пропуск (дубль)=" + selected.duplicateSkipCount());

        int applied = 0;
        int errors = 0;
        List<String> problems = new ArrayList<>();
        for (String line : selected.logLines()) {
            addProblem(problems, line);
            logCtx.append(INFO, MERGE, MERGE_STATS, ImpIpgLoadLogContext.esc(line));
        }

        for (ImpIpgLoadMonfRow row : selected.writers()) {
            String label = "row " + row.iilmrExcelRow() + " " + row.iilmrCode()
                    + " pn=" + row.iilmrIpgPn();
            if (dryRun) {
                applied++;
                if (problems.size() < 8) {
                    addProblem(problems, "ok " + label);
                }
                continue;
            }
            try {
                utPlService.applyTotalMonths212(
                        utPlKey,
                        row.iilmrIpgPn(),
                        monthsOf(row),
                        row.iilmrLimYear(),
                        quartersOf(row));
                applied++;
                log.fine(() -> "mergeMonf " + label);
            } catch (RuntimeException ex) {
                errors++;
                addProblem(problems, label + ": " + ex.getMessage());
                logCtx.append(ERROR, MERGE, MERGE_ROW_ERR,
                        ImpIpgLoadLogContext.esc(label + ": " + ex.getMessage()));
                log.log(Level.WARNING, "mergeMonf row failed monf=" + monfKey
                        + " code=" + row.iilmrCode(), ex);
            }
        }

        MonfStagingPartWriteSelector.Result parts = MonfStagingPartWriteSelector.select(staging);
        logCtx.append(INFO, MERGE, MERGE_STATS,
                "PART select: candidates=" + parts.candidateCount()
                        + " · writers=" + parts.writers().size()
                        + " · blocked=" + parts.blockedCount()
                        + " · dupSkip=" + parts.duplicateSkipCount());
        for (String line : parts.logLines()) {
            addProblem(problems, line);
            logCtx.append(INFO, MERGE, MERGE_STATS, ImpIpgLoadLogContext.esc(line));
        }
        int partApplied = 0;
        for (ImpIpgLoadMonfRow row : parts.writers()) {
            String label = "PART row " + row.iilmrExcelRow()
                    + " stc=" + row.iilmrStcKey() + " pn=" + row.iilmrIpgPn();
            if (dryRun) {
                partApplied++;
                continue;
            }
            try {
                utPlService.applyMonthsAtStc(
                        utPlKey,
                        row.iilmrIpgPn(),
                        row.iilmrStcKey(),
                        monthsOf(row),
                        row.iilmrLimYear(),
                        quartersOf(row));
                partApplied++;
            } catch (RuntimeException ex) {
                errors++;
                addProblem(problems, label + ": " + ex.getMessage());
                logCtx.append(ERROR, MERGE, MERGE_ROW_ERR,
                        ImpIpgLoadLogContext.esc(label + ": " + ex.getMessage()));
            }
        }
        logCtx.append(INFO, MERGE, MERGE_STATS, "PART applied=" + partApplied);

        ImpIpgLoadLogLevel endLevel = errors > 0 ? WARNING : SUCCESS;
        logCtx.append(endLevel, MERGE, MERGE_STATS,
                "applied=" + applied
                        + " · blocked=" + selected.blockedCount()
                        + " · dualSkip=" + selected.duplicateSkipCount()
                        + " · mergedSkip=" + selected.mergedSkipCount()
                        + " · errors=" + errors);
        int shown = Math.min(problems.size(), MAX_PROBLEMS);
        for (int i = 0; i < shown; i++) {
            logCtx.append(INFO, MERGE, MERGE_STATS,
                    ImpIpgLoadLogContext.esc(problems.get(i)));
        }
        if (problems.size() > shown) {
            logCtx.append(INFO, MERGE, MERGE_STATS,
                    "… ещё " + (problems.size() - shown) + " строк");
        }
        logCtx.endSpan(mergeSpan, endLevel, MERGE, MERGE_END,
                dryRun ? "Проверка завершена" : "Запись строк завершена");
        ImpIpgMonfStageLog.endActive(
                logCtx,
                root,
                endLevel,
                MONF_END,
                (dryRun ? "Проверка: к записи " : "Записано ")
                        + applied + " из " + selected.candidateCount()
                        + (errors > 0 ? " · ошибок " + errors : ""),
                Stage.APPLY);

        // Префикс 1..2 сохранён; этап 3 новый; этап 4 — заглушка (в т.ч. dry-run пишет iilmResults).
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
