package com.femsq.web.ipg.excel;

import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.FILE_MISSING;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.FILE_RESOLVE_OK;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_ERROR;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PARSE_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PARSE_PROGRESS;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PARSE_SHEET;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PARSE_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PARSE_STATS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.ERROR;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.SUCCESS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.WARNING;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.FILE;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.PARSE;
import static com.femsq.web.ipg.excel.ImpIpgMonfStageLog.Stage;

import com.femsq.database.exception.DaoException;
import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgLoadMonfRowInsert;
import com.femsq.database.model.ImpIpgLoadMonfRowRevInsert;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import com.femsq.database.model.ImpIpgMonfParseResult;
import com.femsq.database.model.IpgSh;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.IpgLeavesService;
import com.femsq.web.ipg.excel.IpgMonfExcelParser.StagingLine;
import com.femsq.web.ipg.excel.IpgMonfExcelParser.StagingOutcome;
import com.femsq.web.ipg.excel.IpgMonfExcelParser.WindowStagingCallbacks;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * Оркестрация «Разобрать» Monf: gate fSh → staging Row + RowRev → журнал (C2 §6.10 §4.4–4.6).
 */
@Service
public class ImpIpgLoadMonfParseService {

    private static final Logger log = Logger.getLogger(ImpIpgLoadMonfParseService.class.getName());

    /** Минимальный интервал heartbeat в {@code iilmResults}. */
    private static final long HEARTBEAT_MS = 2000L;

    private static final String LOG_DOTS = "<span class=\"femsq-log-dots\" aria-hidden=\"true\"></span>";

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadMonfStagingService stagingService;
    private final IpgLeavesService leavesService;
    private final IpgMonfExcelParser parser;

    public ImpIpgLoadMonfParseService(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadMonfStagingService stagingService,
            IpgLeavesService leavesService,
            IpgMonfExcelParser parser) {
        this.monfService = Objects.requireNonNull(monfService, "monfService");
        this.stagingService = Objects.requireNonNull(stagingService, "stagingService");
        this.leavesService = Objects.requireNonNull(leavesService, "leavesService");
        this.parser = Objects.requireNonNull(parser, "parser");
    }

    /**
     * Разбирает Excel ∈ окон схем; пишет {@code impIpgLoadMonfRow} / {@code RowRev}; журнал.
     *
     * @param monfKey  ключ строки Monf
     * @param filePath путь или null → {@code iilmFilePath}
     */
    public ImpIpgMonfParseResult parse(int monfKey, String filePath) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        ImpIpgLoadLogContext logCtx = new ImpIpgLoadLogContext(monfKey);
        String monfLabel = monfLabel(monf);
        ImpIpgMonfStageLog.Frame frame = ImpIpgMonfStageLog.begin(
                logCtx, Stage.PARSE, monfLabel, false, monf.iilmResults());
        String root = frame.activeSpanId();
        long startedAt = System.currentTimeMillis();
        long[] lastBeat = {0L};

        String resolvedPath = (filePath != null && !filePath.isBlank())
                ? filePath.trim()
                : monf.iilmFilePath();
        try {
            if (resolvedPath == null || resolvedPath.isBlank()) {
                logCtx.append(ERROR, FILE, FILE_MISSING, "Не задан путь к Excel (filePath / iilmFilePath)");
                ImpIpgMonfStageLog.endActive(logCtx, root, ERROR, MONF_ERROR, "Разбор прерван", Stage.PARSE);
                persistLog(monfKey, logCtx, frame);
                throw new IpgMonfExcelException("Не задан путь к Excel (filePath / iilmFilePath)");
            }
            Path path = Path.of(resolvedPath);
            String fileSpan = logCtx.beginSpan(INFO, FILE, FILE_RESOLVE_OK, "Файл");
            logCtx.append(INFO, FILE, FILE_RESOLVE_OK,
                    "путь <code>" + ImpIpgLoadLogContext.esc(resolvedPath) + "</code>");
            if (!Files.isRegularFile(path)) {
                logCtx.append(ERROR, FILE, FILE_MISSING,
                        "Файл не найден: <code>" + ImpIpgLoadLogContext.esc(resolvedPath) + "</code>");
                logCtx.endSpan(fileSpan, ERROR, FILE, FILE_MISSING, "Файл недоступен");
                ImpIpgMonfStageLog.endActive(logCtx, root, ERROR, MONF_ERROR, "Разбор прерван", Stage.PARSE);
                persistLog(monfKey, logCtx, frame);
                throw new IpgMonfExcelException("Файл не найден: " + resolvedPath);
            }
            logCtx.endSpan(fileSpan, SUCCESS, FILE, FILE_RESOLVE_OK, "Файл найден");

            String limColumn = monf.iilmLimColumn();
            if (limColumn == null || limColumn.isBlank()) {
                limColumn = "лимит";
            }
            int sumFirst = monf.iilmSumFirst() != null ? monf.iilmSumFirst() : 1;
            boolean quarter = monf.iilmQuarter();

            String paramsSpan = logCtx.beginSpan(INFO, PARSE, PARSE_SHEET, "Параметры Monf");
            String codeColParam = monf.iilmCodeColumn();
            String nameColParam = monf.iilmNameColumn();
            logCtx.append(INFO, PARSE, PARSE_SHEET,
                    "sheet=" + ImpIpgLoadLogContext.esc(nullToDash(monf.iilmSheet()))
                            + " · limColumn «" + ImpIpgLoadLogContext.esc(limColumn)
                            + "» · " + (quarter ? "кварталы+месяцы" : "12 месяцев")
                            + " · SumFirst=" + sumFirst
                            + " · branchColumn="
                            + ImpIpgLoadLogContext.esc(nullToDash(monf.iilmBranchColumn()))
                            + " · codeColumn="
                            + ImpIpgLoadLogContext.esc(nullToDash(codeColParam))
                            + " · nameColumn="
                            + ImpIpgLoadLogContext.esc(nullToDash(nameColParam)));
            if (codeColParam == null || codeColParam.isBlank()) {
                logCtx.append(WARNING, PARSE, PARSE_SHEET,
                        "codeColumn не задан — автопоиск якоря «Код…» (ADR 016)");
            }
            logCtx.endSpan(paramsSpan, SUCCESS, PARSE, PARSE_SHEET, "Параметры");

            List<ImpIpgLoadMonfSh> schemes = stagingService.listShByMonf(monfKey);
            Map<Integer, String> schemeNames = loadSchemeNames();
            String shSpan = logCtx.beginSpan(INFO, PARSE, PARSE_START, MonfParseShHodLog.TITLE);
            if (schemes.isEmpty()) {
                logCtx.append(ERROR, PARSE, MONF_ERROR,
                        "Задайте окна схем на Общая → Окна схем");
                logCtx.endSpan(shSpan, ERROR, PARSE, MONF_ERROR, "Окон нет");
                ImpIpgMonfStageLog.endActive(logCtx, root, ERROR, MONF_ERROR, "Разбор прерван", Stage.PARSE);
                persistLog(monfKey, logCtx, frame);
                throw new IpgMonfExcelException(
                        "Нет окон схем (impIpgLoadMonfSh). Задайте окна на Общая → Окна схем");
            }
            for (String line : MonfParseShHodLog.overviewLines(schemes, schemeNames)) {
                logCtx.append(INFO, PARSE, PARSE_STATS, line);
            }

            flushHeartbeat(monfKey, frame, logCtx, startedAt, lastBeat, true);

            log.info(() -> "parseMonf staging monf=" + monfKey + " path=" + path);

            List<int[]> windows = new ArrayList<>(schemes.size());
            for (ImpIpgLoadMonfSh sh : schemes) {
                windows.add(new int[] {sh.iilmsStart(), sh.iilmsEnd()});
            }

            // Открытые spans по окнам (без вложенного «Чтение / разбор»)
            String[] windowSpanIds = new String[schemes.size()];

            StagingOutcome outcome = parser.parseStagingWindows(
                    path,
                    monf.iilmSheet(),
                    limColumn,
                    quarter,
                    sumFirst,
                    monf.iilmBranchColumn(),
                    codeColParam,
                    nameColParam,
                    windows,
                    new WindowStagingCallbacks() {
                        @Override
                        public void onWindowBegin(int index, int startRow1Based, int endRow1Based) {
                            ImpIpgLoadMonfSh sh = schemes.get(index);
                            windowSpanIds[index] = logCtx.beginSpan(
                                    INFO, PARSE, PARSE_START,
                                    MonfParseShHodLog.windowTitle(sh, schemeNames));
                            logCtx.upsertProgress(
                                    INFO,
                                    PARSE,
                                    PARSE_PROGRESS,
                                    MonfParseShHodLog.progressLine(
                                            "чтение",
                                            startRow1Based,
                                            0,
                                            0,
                                            formatElapsed(System.currentTimeMillis() - startedAt),
                                            LOG_DOTS));
                            flushHeartbeat(monfKey, frame, logCtx, startedAt, lastBeat, true);
                        }

                        @Override
                        public void onProgress(
                                int windowIndex,
                                String phase,
                                int excelRow1Based,
                                int mainCount,
                                int revCount) {
                            String phaseRu = switch (phase == null ? "" : phase) {
                                case "read", "READ" -> "чтение";
                                case "write", "WRITE" -> "запись";
                                default -> ImpIpgLoadLogContext.esc(
                                        phase == null || phase.isBlank() ? "ход" : phase);
                            };
                            logCtx.upsertProgress(
                                    INFO,
                                    PARSE,
                                    PARSE_PROGRESS,
                                    MonfParseShHodLog.progressLine(
                                            phaseRu,
                                            excelRow1Based,
                                            mainCount,
                                            revCount,
                                            formatElapsed(System.currentTimeMillis() - startedAt),
                                            LOG_DOTS));
                            flushHeartbeat(monfKey, frame, logCtx, startedAt, lastBeat, false);
                        }

                        @Override
                        public void onWindowEnd(
                                int index,
                                int mainCount,
                                int revCount,
                                int objSkipped,
                                int zeroLimSkipped) {
                            logCtx.clearProgress(PARSE_PROGRESS);
                            if (windowSpanIds[index] != null) {
                                logCtx.endSpan(
                                        windowSpanIds[index],
                                        SUCCESS,
                                        PARSE,
                                        PARSE_END,
                                        MonfParseShHodLog.windowClosing(
                                                mainCount, revCount, zeroLimSkipped, objSkipped));
                                windowSpanIds[index] = null;
                            }
                            flushHeartbeat(monfKey, frame, logCtx, startedAt, lastBeat, true);
                        }
                    });

            logCtx.append(SUCCESS, PARSE, PARSE_SHEET,
                    "Лист «" + ImpIpgLoadLogContext.esc(outcome.sheetName())
                            + "» · колонка кода=" + outcome.codeColumn1Based()
                            + " · колонка лимита=" + outcome.limColumn1Based());

            List<StagingLine> mainIn = filterInSchemes(outcome.mainRows(), schemes);
            List<StagingLine> revIn = filterInSchemes(outcome.revRows(), schemes);
            int outOfWindow = outcome.outOfWindowSkipped()
                    + (outcome.mainRows().size() - mainIn.size())
                    + (outcome.revRows().size() - revIn.size());

            logCtx.append(SUCCESS, PARSE, PARSE_STATS,
                    MonfParseShHodLog.totalsLine(
                            mainIn.size(),
                            revIn.size(),
                            outcome.zeroLimSkipped(),
                            outcome.objSkipped(),
                            outOfWindow));

            String writeSpan = logCtx.beginSpan(
                    INFO, PARSE, PARSE_START, MonfParseShHodLog.WRITE_TITLE);
            logCtx.upsertProgress(
                    INFO,
                    PARSE,
                    PARSE_PROGRESS,
                    "очистка предыдущих строк таблицы " + LOG_DOTS);
            flushHeartbeat(monfKey, frame, logCtx, startedAt, lastBeat, true);

            stagingService.clearRowsByMonf(monfKey);
            stagingService.clearRowRevsByMonf(monfKey);

            List<ImpIpgLoadMonfRowInsert> rowBatch = new ArrayList<>(mainIn.size());
            for (StagingLine line : mainIn) {
                ImpIpgLoadMonfSh sh = findScheme(schemes, line.rowNo())
                        .orElseThrow(() -> new DaoException("нет fSh для row=" + line.rowNo()));
                BigDecimal[] quarters = line.quarters().toArray(BigDecimal[]::new);
                BigDecimal[] months = line.months().toArray(BigDecimal[]::new);
                String note = line.branchLabel() != null && !line.branchLabel().isBlank()
                        ? "branch=" + line.branchLabel().trim()
                        : null;
                rowBatch.add(new ImpIpgLoadMonfRowInsert(
                        monfKey,
                        sh.iilmsKey(),
                        line.rowNo(),
                        line.code(),
                        line.name(),
                        line.limYear(),
                        quarters,
                        months,
                        line.role(),
                        note));
            }
            List<ImpIpgLoadMonfRowRevInsert> revBatch = new ArrayList<>(revIn.size());
            for (StagingLine line : revIn) {
                ImpIpgLoadMonfSh sh = findScheme(schemes, line.rowNo())
                        .orElseThrow(() -> new DaoException("нет fSh для rev row=" + line.rowNo()));
                BigDecimal[] quarters = line.quarters().toArray(BigDecimal[]::new);
                BigDecimal[] months = line.months().toArray(BigDecimal[]::new);
                revBatch.add(new ImpIpgLoadMonfRowRevInsert(
                        monfKey,
                        sh.iilmsKey(),
                        line.rowNo(),
                        line.code(),
                        line.name(),
                        line.limYear(),
                        quarters,
                        months,
                        line.revReason() != null ? line.revReason() : "OTHER_CODE",
                        null));
            }

            logCtx.upsertProgress(
                    INFO,
                    PARSE,
                    PARSE_PROGRESS,
                    "запись в таблицу: " + rowBatch.size()
                            + " · на проверку: " + revBatch.size()
                            + " " + LOG_DOTS);
            flushHeartbeat(monfKey, frame, logCtx, startedAt, lastBeat, true);

            int persistedMain = stagingService.createRowsBatch(rowBatch);
            int persistedRev = stagingService.createRowRevsBatch(revBatch);

            logCtx.clearProgress(PARSE_PROGRESS);
            String elapsed = formatElapsed(System.currentTimeMillis() - startedAt);
            logCtx.append(SUCCESS, PARSE, PARSE_STATS,
                    MonfParseShHodLog.writeDone(persistedMain, persistedRev, elapsed));
            logCtx.endSpan(writeSpan, SUCCESS, PARSE, PARSE_END, MonfParseShHodLog.writeClosing());
            logCtx.endSpan(shSpan, SUCCESS, PARSE, PARSE_END,
                    MonfParseShHodLog.schemesClosing(persistedMain));

            if (filePath != null && !filePath.isBlank()
                    && (monf.iilmFilePath() == null || !resolvedPath.equals(monf.iilmFilePath()))) {
                monfService.update(
                        monfKey,
                        monf.iilmUtPl(),
                        monf.iilmNm(),
                        resolvedPath,
                        monf.iilmSheet(),
                        monf.iilmLimColumn(),
                        monf.iilmQuarter(),
                        monf.iilmSumFirst(),
                        monf.iilmNote(),
                        monf.iilmBranchColumn(),
                        monf.iilmCodeColumn(),
                        monf.iilmNameColumn());
            }

            ImpIpgMonfStageLog.endActive(
                    logCtx,
                    root,
                    SUCCESS,
                    MONF_END,
                    MonfParseShHodLog.parseClosing(persistedMain, persistedRev, elapsed),
                    Stage.PARSE);
            String logHtml = persistLog(monfKey, logCtx, frame);

            int skipped = outcome.objSkipped() + outcome.zeroLimSkipped() + outOfWindow;
            return new ImpIpgMonfParseResult(
                    monfKey,
                    outcome.sheetName(),
                    resolvedPath,
                    outcome.codeColumn1Based(),
                    outcome.limColumn1Based(),
                    quarter,
                    sumFirst,
                    persistedMain + persistedRev,
                    persistedMain,
                    skipped,
                    List.of(),
                    logHtml);
        } catch (RuntimeException ex) {
            if (!logCtx.hasErrors()) {
                logCtx.append(ERROR, PARSE, MONF_ERROR,
                        ImpIpgLoadLogContext.esc(String.valueOf(ex.getMessage())));
                ImpIpgMonfStageLog.endActive(logCtx, root, ERROR, MONF_ERROR, "Разбор прерван", Stage.PARSE);
                persistLog(monfKey, logCtx, frame);
            }
            throw ex;
        }
    }

    /**
     * Черновой HTML «идёт…» в {@code iilmResults}: префикс этапов + живое дерево операции + заглушки 2–4.
     */
    private void flushHeartbeat(
            int monfKey,
            ImpIpgMonfStageLog.Frame frame,
            ImpIpgLoadLogContext logCtx,
            long startedAt,
            long[] lastBeat,
            boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - lastBeat[0] < HEARTBEAT_MS) {
            return;
        }
        lastBeat[0] = now;
        String body = (frame == null ? "" : nullToEmpty(frame.bodyPrefix()))
                + logCtx.renderOperationBody()
                + placeholderStage(2, "Подготовка", "Подготовить")
                + placeholderStage(3, "Проверка / Запись", "Проверить / Применить")
                + placeholderStage(4, "Сверка", "Сравнить");
        String html = ImpIpgLoadLogContext.wrapBody(body);
        try {
            monfService.updateResults(monfKey, html);
        } catch (RuntimeException ex) {
            log.warning(() -> "heartbeat iilmResults monf=" + monfKey
                    + " t=" + formatElapsed(now - startedAt) + ": " + ex.getMessage());
        }
    }

    private static String placeholderStage(int number, String title, String buttonHint) {
        return "<details open style=\"padding-left:0px\">"
                + "<summary class=\"summary lvl-info phase-start\">"
                + "<span class=\"badge badge-start\">+</span>"
                + number + ". " + title
                + "</summary>"
                + "<div class=\"row lvl-info\">не заполняется — нажмите «"
                + ImpIpgLoadLogContext.esc(buttonHint)
                + "»</div>"
                + "</details>";
    }

    /** Справочник {@code ipgSh}: key → nm. */
    private Map<Integer, String> loadSchemeNames() {
        Map<Integer, String> map = new HashMap<>();
        for (IpgSh sh : leavesService.listSh()) {
            map.put(sh.ipgsKey(), sh.ipgsNm());
        }
        return map;
    }

    private static List<StagingLine> filterInSchemes(
            List<StagingLine> lines, List<ImpIpgLoadMonfSh> schemes) {
        List<StagingLine> out = new ArrayList<>();
        for (StagingLine line : lines) {
            if (findScheme(schemes, line.rowNo()).isPresent()) {
                out.add(line);
            }
        }
        return out;
    }

    private static Optional<ImpIpgLoadMonfSh> findScheme(List<ImpIpgLoadMonfSh> schemes, int excelRow) {
        for (ImpIpgLoadMonfSh sh : schemes) {
            if (excelRow >= sh.iilmsStart() && excelRow <= sh.iilmsEnd()) {
                return Optional.of(sh);
            }
        }
        return Optional.empty();
    }

    private String persistLog(
            int monfKey,
            ImpIpgLoadLogContext logCtx,
            ImpIpgMonfStageLog.Frame frame) {
        // Финальный HTML: точки хода только на время работы; после persist не оставляем.
        return ImpIpgMonfStageLog.persist(
                logCtx,
                frame,
                true,
                (key, html) -> monfService.updateResults(key, stripRunningDots(html)),
                monfKey,
                log);
    }

    /**
     * Убирает индикатор «бегущих точек» из сохранённого HTML (summary/leaf после завершения).
     */
    static String stripRunningDots(String html) {
        if (html == null || html.isBlank() || !html.contains("femsq-log-dots")) {
            return html;
        }
        return html.replaceAll(
                "(?i)<span\\s+class=\"femsq-log-dots\"[^>]*>\\s*</span>",
                "");
    }

    private static String monfLabel(ImpIpgLoadMonf monf) {
        String nm = monf.iilmNm();
        if (nm == null || nm.isBlank()) {
            return "monf=" + monf.iilmKey();
        }
        return ImpIpgLoadLogContext.esc(nm);
    }

    private static String nullToDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String formatElapsed(long ms) {
        long sec = Math.max(0L, ms / 1000L);
        long min = sec / 60L;
        sec = sec % 60L;
        if (min > 0) {
            return min + "м " + sec + "с";
        }
        return sec + "с";
    }
}
