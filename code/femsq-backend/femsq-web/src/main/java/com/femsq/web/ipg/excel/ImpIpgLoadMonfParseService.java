package com.femsq.web.ipg.excel;

import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.FILE_MISSING;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.FILE_RESOLVE_OK;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_ERROR;
import static com.femsq.web.ipg.excel.ImpIpgMonfStageLog.Stage;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PARSE_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PARSE_SHEET;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PARSE_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PARSE_STATS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.ERROR;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.SUCCESS;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.FILE;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.LOAD;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.PARSE;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.ipglog.ImpIpgLoadLogSupport;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgMonfParseResult;
import com.femsq.database.model.ImpIpgMonfParseRow;
import com.femsq.database.service.ImpIpgLoadMonfService;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * Оркестрация parse skeleton Monf → staging в ответе + журнал {@code iilmResults}
 * (C2 §6.5 · §6.8). Каждый этап <strong>перезаписывает</strong> журнал целиком.
 */
@Service
public class ImpIpgLoadMonfParseService {

    private static final Logger log = Logger.getLogger(ImpIpgLoadMonfParseService.class.getName());
    private static final int SAMPLE_ROWS = 12;

    private final ImpIpgLoadMonfService monfService;
    private final IpgMonfExcelParser parser;
    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    public ImpIpgLoadMonfParseService(
            ImpIpgLoadMonfService monfService,
            IpgMonfExcelParser parser,
            ConnectionFactory connectionFactory,
            DatabaseConfigurationService configurationService) {
        this.monfService = Objects.requireNonNull(monfService, "monfService");
        this.parser = Objects.requireNonNull(parser, "parser");
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory");
        this.configurationService = Objects.requireNonNull(configurationService, "configurationService");
    }

    /**
     * Разбирает Excel Monf; перезаписывает HTML в {@code iilmResults}; staging только в ответе.
     *
     * @param monfKey  ключ строки Monf
     * @param filePath путь или null → {@code iilmFilePath}
     */
    public ImpIpgMonfParseResult parse(int monfKey, String filePath) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        ImpIpgLoadLogContext logCtx = new ImpIpgLoadLogContext(monfKey);
        String root = ImpIpgMonfStageLog.begin(logCtx, Stage.PARSE, monfLabel(monf), false);

        String resolvedPath = (filePath != null && !filePath.isBlank())
                ? filePath.trim()
                : monf.iilmFilePath();
        try {
            if (resolvedPath == null || resolvedPath.isBlank()) {
                logCtx.append(ERROR, FILE, FILE_MISSING, "Не задан путь к Excel (filePath / iilmFilePath)");
                ImpIpgMonfStageLog.endActive(logCtx, root, ERROR, MONF_ERROR, "Разбор прерван", Stage.PARSE);
                persistLog(monfKey, logCtx, true);
                throw new IpgMonfExcelException("Не задан путь к Excel (filePath / iilmFilePath)");
            }
            Path path = Path.of(resolvedPath);
            String fileSpan = logCtx.beginSpan(INFO, FILE, FILE_RESOLVE_OK,
                    "Файл: <code>" + ImpIpgLoadLogContext.esc(resolvedPath) + "</code>");
            if (!Files.isRegularFile(path)) {
                logCtx.append(ERROR, FILE, FILE_MISSING,
                        "Файл не найден: <code>" + ImpIpgLoadLogContext.esc(resolvedPath) + "</code>");
                logCtx.endSpan(fileSpan, ERROR, FILE, FILE_MISSING, "Файл недоступен");
                ImpIpgMonfStageLog.endActive(logCtx, root, ERROR, MONF_ERROR, "Разбор прерван", Stage.PARSE);
                persistLog(monfKey, logCtx, true);
                throw new IpgMonfExcelException("Файл не найден: " + resolvedPath);
            }
            logCtx.endSpan(fileSpan, SUCCESS, FILE, FILE_RESOLVE_OK, "Файл найден");

            String limColumn = monf.iilmLimColumn();
            if (limColumn == null || limColumn.isBlank()) {
                limColumn = "лимит";
            }
            int sumFirst = monf.iilmSumFirst() != null ? monf.iilmSumFirst() : 1;
            boolean quarter = monf.iilmQuarter();

            String parseSpan = logCtx.beginSpan(INFO, PARSE, PARSE_START, "Чтение листа Excel");
            logCtx.append(INFO, PARSE, PARSE_SHEET,
                    "Лист: " + ImpIpgLoadLogContext.esc(nullToDash(monf.iilmSheet()))
                            + " · колонка лимита «" + ImpIpgLoadLogContext.esc(limColumn)
                            + "» · " + (quarter ? "кварталы+месяцы" : "12 месяцев")
                            + " · SumFirst=" + sumFirst);

            Set<String> costNames = loadCostItsNames();
            logCtx.append(INFO, PARSE, PARSE_STATS,
                    "Справочник направлений затрат (отсев): " + costNames.size() + " имён");

            log.info(() -> "parseMonf monf=" + monfKey + " path=" + path);
            IpgMonfExcelParser.ParseOutcome outcome = parser.parse(
                    path,
                    monf.iilmSheet(),
                    limColumn,
                    quarter,
                    sumFirst,
                    costNames,
                    monf.iilmBranchColumn());

            logCtx.append(SUCCESS, PARSE, PARSE_SHEET,
                    "Лист «" + ImpIpgLoadLogContext.esc(outcome.sheetName())
                            + "» · код col=" + outcome.codeColumn1Based()
                            + " · lim col=" + outcome.limColumn1Based());
            logCtx.append(SUCCESS, PARSE, PARSE_STATS,
                    "Маска кода: hits=" + outcome.codeHits()
                            + " · loaded=" + outcome.loadedCount()
                            + " · skipped=" + outcome.skippedCount());
            logCtx.append(INFO, PARSE, PARSE_STATS, sampleTableHtml(outcome.rows()));
            logCtx.endSpan(parseSpan, SUCCESS, PARSE, PARSE_END, "Лист прочитан");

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
                        monf.iilmBranchColumn());
            }

            ImpIpgMonfStageLog.endActive(
                    logCtx,
                    root,
                    SUCCESS,
                    MONF_END,
                    "Разбор завершён · загружено " + outcome.loadedCount()
                            + " из " + outcome.codeHits() + " совпадений",
                    Stage.PARSE);
            String logHtml = persistLog(monfKey, logCtx, true);
            return new ImpIpgMonfParseResult(
                    monfKey,
                    outcome.sheetName(),
                    resolvedPath,
                    outcome.codeColumn1Based(),
                    outcome.limColumn1Based(),
                    quarter,
                    sumFirst,
                    outcome.codeHits(),
                    outcome.loadedCount(),
                    outcome.skippedCount(),
                    outcome.rows(),
                    logHtml);
        } catch (RuntimeException ex) {
            if (!logCtx.hasErrors()) {
                logCtx.append(ERROR, PARSE, MONF_ERROR,
                        ImpIpgLoadLogContext.esc(String.valueOf(ex.getMessage())));
                ImpIpgMonfStageLog.endActive(logCtx, root, ERROR, MONF_ERROR, "Разбор прерван", Stage.PARSE);
                persistLog(monfKey, logCtx, true);
            }
            throw ex;
        }
    }

    /** Подпись файла для шапки этапа лога. */
    private static String monfLabel(ImpIpgLoadMonf monf) {
        String nm = monf.iilmNm();
        if (nm != null && !nm.isBlank()) {
            return ImpIpgLoadLogContext.esc(nm.trim());
        }
        return "#" + monf.iilmKey();
    }

    /** Перезапись журнала (без накопления предыдущих этапов). */
    private String persistLog(int monfKey, ImpIpgLoadLogContext logCtx, boolean persist) {
        return ImpIpgLoadLogSupport.finishAndPersist(
                logCtx,
                null,
                persist,
                monfService::updateResults,
                monfKey,
                log);
    }

    private static String sampleTableHtml(List<ImpIpgMonfParseRow> rows) {
        StringBuilder html = new StringBuilder();
        html.append("<table border=\"1\" cellpadding=\"2\" cellspacing=\"0\">");
        html.append("<tr><th>#</th><th>row</th><th>код</th><th>имя</th><th>limYear</th><th>M01</th></tr>");
        int shown = Math.min(rows.size(), SAMPLE_ROWS);
        for (int i = 0; i < shown; i++) {
            ImpIpgMonfParseRow row = rows.get(i);
            BigDecimal m01 = row.months().isEmpty() ? null : row.months().get(0);
            html.append("<tr><td>").append(i + 1).append("</td><td>")
                    .append(row.rowNo()).append("</td><td>")
                    .append(ImpIpgLoadLogContext.esc(row.cstCode())).append("</td><td>")
                    .append(ImpIpgLoadLogContext.esc(nullToDash(row.name()))).append("</td><td>")
                    .append(row.limYear() != null ? row.limYear().toPlainString() : "—")
                    .append("</td><td>")
                    .append(m01 != null ? m01.toPlainString() : "—")
                    .append("</td></tr>");
        }
        if (rows.size() > SAMPLE_ROWS) {
            html.append("<tr><td colspan=\"6\">… ещё ")
                    .append(rows.size() - SAMPLE_ROWS)
                    .append(" строк</td></tr>");
        }
        html.append("</table>");
        return html.toString();
    }

    private Set<String> loadCostItsNames() {
        String schema;
        try {
            schema = configurationService.loadConfig().schema();
            if (schema == null || schema.isBlank()) {
                schema = "ags";
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            log.log(Level.WARNING, "schema missing for costIts", exception);
            schema = "ags";
        }
        String sql = "SELECT iciName FROM " + schema.trim() + ".ipgCostItsNmAll";
        Set<String> names = new HashSet<>();
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                String name = resultSet.getString(1);
                if (name != null && !name.isBlank()) {
                    names.add(name.trim());
                }
            }
        } catch (SQLException exception) {
            log.log(Level.WARNING, "Не удалось загрузить ipgCostItsNmAll — отсев имён пропущен", exception);
        }
        return Set.copyOf(names);
    }

    private static String nullToDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
