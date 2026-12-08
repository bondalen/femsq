package com.femsq.web.ipg.excel;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.dao.CstAgPnDao;
import com.femsq.database.dao.IpgUtPlDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.FILE_RESOLVE_OK;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.MONF_ERROR;
import static com.femsq.web.ipg.excel.ImpIpgMonfStageLog.Stage;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_STATS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.ERROR;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.SUCCESS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.WARNING;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.FILE;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.LOAD;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.PROGPREP;
import com.femsq.database.model.CstAgPn;
import com.femsq.database.model.ImpIpgLoad;
import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import com.femsq.database.model.ImpIpgMonfParseRow;
import com.femsq.database.model.ImpIpgMonfProgPrepResult;
import com.femsq.database.model.IpgLdMOgAlias;
import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgUtPl;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.DefaultIpgLdMOgAliasService;
import com.femsq.database.service.IpgLdMOgAliasService;
import com.femsq.database.service.IpgLeavesService;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * ProgPrep A–H Monf: persist fSh + stamps + двоящуры + ось T (C2 §6.6.4–6.6.6 · §6.8 лог).
 *
 * <p>Запись в домен — {@link ImpIpgLoadMonfApplyService} (§6.6.7).
 */
@Service
public class ImpIpgLoadMonfProgPrepService {

    private static final Logger log = Logger.getLogger(ImpIpgLoadMonfProgPrepService.class.getName());
    private static final int MAX_PROBLEMS = 50;

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadService loadService;
    private final ImpIpgLoadMonfStagingService stagingService;
    private final IpgLeavesService leavesService;
    private final CstAgPnDao cstAgPnDao;
    private final IpgUtPlDao utPlDao;
    private final IpgLdMOgAliasService aliasService;
    private final IpgMonfExcelParser parser;
    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    public ImpIpgLoadMonfProgPrepService(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadService loadService,
            ImpIpgLoadMonfStagingService stagingService,
            IpgLeavesService leavesService,
            CstAgPnDao cstAgPnDao,
            IpgUtPlDao utPlDao,
            IpgLdMOgAliasService aliasService,
            IpgMonfExcelParser parser,
            ConnectionFactory connectionFactory,
            DatabaseConfigurationService configurationService) {
        this.monfService = Objects.requireNonNull(monfService, "monfService");
        this.loadService = Objects.requireNonNull(loadService, "loadService");
        this.stagingService = Objects.requireNonNull(stagingService, "stagingService");
        this.leavesService = Objects.requireNonNull(leavesService, "leavesService");
        this.cstAgPnDao = Objects.requireNonNull(cstAgPnDao, "cstAgPnDao");
        this.utPlDao = Objects.requireNonNull(utPlDao, "utPlDao");
        this.aliasService = Objects.requireNonNull(aliasService, "aliasService");
        this.parser = Objects.requireNonNull(parser, "parser");
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory");
        this.configurationService = Objects.requireNonNull(configurationService, "configurationService");
    }

    /**
     * Выполняет A→G для сессии Monf.
     *
     * @param monfKey ключ {@code impIpgLoadMonf}
     */
    public ImpIpgMonfProgPrepResult progPrep(int monfKey) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        ImpIpgLoad load = loadService.getLoad(monf.iilmLoad())
                .orElseThrow(() -> new DaoException("impIpgLoad не найден: " + monf.iilmLoad()));
        int ipgKey = load.iilIpg();
        ImpIpgLoadLogContext logCtx = new ImpIpgLoadLogContext(monfKey);
        ImpIpgMonfStageLog.Frame frame = ImpIpgMonfStageLog.begin(
                logCtx, Stage.PROGPREP, monfLabel(monf), false, monf.iilmResults());
        String root = frame.activeSpanId();
        List<String> problems = new ArrayList<>();

        log.info(() -> "progPrep monf=" + monfKey + " ipg=" + ipgKey);

        try {
            String prepSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "Подготовка таблицы импорта");
            List<ImpIpgLoadMonfSh> schemes = ensureSchemes(monfKey, logCtx);
            CostPool costPool = loadCostPool();
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "Cost-пул: " + costPool.names().size() + " имён · "
                            + costPool.nameToKey().size() + " однозначных ключей");

            List<ImpIpgLoadMonfRow> rows = stagingService.listRowsByMonf(monfKey);
            if (rows.isEmpty()) {
                throw new DaoException(
                        "Staging пуст — сначала «Разобрать» (окно схем + Excel → Row)");
            }
            Map<Integer, String> branchByRow = branchLabelsFromNotes(rows);
            PersistStats persistStats = countRoles(rows);
            logCtx.append(SUCCESS, PROGPREP, PROGPREP_STATS,
                    "A: staging уже с «Разобрать» · rows=" + persistStats.persisted()
                            + " PENDING/ROOT≈" + persistStats.root()
                            + " COST/DETAIL≈" + persistStats.cost()
                            + " · branch labels=" + branchByRow.size()
                            + " · fSh=" + schemes.size());
            StampStats stamps = stampRows(ipgKey, rows, costPool, problems, logCtx);

            List<ImpIpgLoadMonfRow> afterD = stagingService.listRowsByMonf(monfKey);
            OgStats ogStats = stampOg(monf, afterD, branchByRow, problems, logCtx);
            List<ImpIpgLoadMonfRow> afterE = stagingService.listRowsByMonf(monfKey);
            int orphanCount = countOrphans(afterE);
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "F orphans≈" + orphanCount + " · problems=" + problems.size());

            MonfDualBranchMerger.Result gResult = MonfDualBranchMerger.merge(afterE);
            for (ImpIpgLoadMonfRow row : gResult.rows()) {
                stagingService.updateRow(row);
            }
            logCtx.append(SUCCESS, PROGPREP, PROGPREP_STATS,
                    "G двоящуры: groups=" + gResult.groupCount()
                            + " · mergedRows=" + gResult.mergedRowCount());
            for (String line : gResult.logLines()) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }

            List<ImpIpgLoadMonfRow> afterG = stagingService.listRowsByMonf(monfKey);
            MonfStagingMoneyNormalizer.Result hResult = MonfStagingMoneyNormalizer.normalize(afterG);
            for (ImpIpgLoadMonfRow row : hResult.rows()) {
                stagingService.updateRow(row);
            }
            logCtx.append(SUCCESS, PROGPREP, PROGPREP_STATS,
                    "H ось T: processed=" + hResult.processed()
                            + " · fixed=" + hResult.fixed()
                            + " · blocked=" + hResult.blocked()
                            + " · struct=" + hResult.struct());
            for (String line : hResult.logLines()) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }

            List<ImpIpgLoadMonfRow> afterH = stagingService.listRowsByMonf(monfKey);
            MonfBlockBoundsAssigner.Result blocks = MonfBlockBoundsAssigner.assign(afterH);
            for (ImpIpgLoadMonfRow row : blocks.rows()) {
                if (row.iilmrBlockStart() != null) {
                    stagingService.updateRow(row);
                }
            }
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "§6.9.1.2 blocks: ROOT with bounds=" + blocks.rootCount());

            MonfStcFilterProfile filter = MonfStcFilterProfile.parse(monf.iilmStcFilter());
            MonfCostPartBinder.Result part = MonfCostPartBinder.bind(blocks.rows(), filter);
            for (ImpIpgLoadMonfRow row : part.rows()) {
                stagingService.updateRow(row);
            }
            logCtx.append(SUCCESS, PROGPREP, PROGPREP_STATS,
                    "§6.9.1.5 PART filter=" + filter.serialize()
                            + " · bound=" + part.boundCount()
                            + " · filtered=" + part.filteredCount()
                            + " · orphan=" + part.orphanCount());
            for (String line : part.logLines()) {
                logCtx.append(WARNING, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
                addProblem(problems, line);
            }

            int shown = Math.min(problems.size(), MAX_PROBLEMS);
            for (int i = 0; i < shown; i++) {
                logCtx.append(WARNING, PROGPREP, PROGPREP_STATS,
                        ImpIpgLoadLogContext.esc(problems.get(i)));
            }
            if (problems.size() > shown) {
                logCtx.append(WARNING, PROGPREP, PROGPREP_STATS,
                        "… ещё " + (problems.size() - shown) + " проблем");
            }
            logCtx.endSpan(prepSpan, SUCCESS, PROGPREP, PROGPREP_END, "Подготовка завершена");
            ImpIpgMonfStageLog.endActive(
                    logCtx,
                    root,
                    SUCCESS,
                    MONF_END,
                    "Подготовка завершена · строек " + persistStats.root()
                            + " · сумм±" + hResult.fixed()
                            + (hResult.blocked() > 0 ? " · блок " + hResult.blocked() : ""),
                    Stage.PROGPREP);

            String logHtml = ImpIpgMonfStageLog.persist(
                    logCtx, frame, true, monfService::updateResults, monfKey, log);

            return new ImpIpgMonfProgPrepResult(
                    monfKey,
                    ipgKey,
                    schemes.size(),
                    persistStats.persisted(),
                    persistStats.root(),
                    persistStats.cost(),
                    persistStats.skip(),
                    stamps.stc(),
                    stamps.cst(),
                    stamps.ipg(),
                    ogStats.stamped(),
                    ogStats.unresolved(),
                    gResult.groupCount(),
                    gResult.mergedRowCount(),
                    hResult.processed(),
                    hResult.fixed(),
                    hResult.blocked(),
                    orphanCount,
                    List.copyOf(problems),
                    logHtml);
        } catch (RuntimeException ex) {
            logCtx.append(ERROR, PROGPREP, MONF_ERROR,
                    ImpIpgLoadLogContext.esc(String.valueOf(ex.getMessage())));
            ImpIpgMonfStageLog.endActive(
                    logCtx, root, ERROR, MONF_ERROR, "Подготовка прервана", Stage.PROGPREP);
            ImpIpgMonfStageLog.persist(
                    logCtx, frame, true, monfService::updateResults, monfKey, log);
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

    /**
     * Окна схем обязательны; авто 1…50000 запрещён (§6.10 §4.4).
     */
    private List<ImpIpgLoadMonfSh> ensureSchemes(int monfKey, ImpIpgLoadLogContext logCtx) {
        List<ImpIpgLoadMonfSh> schemes = stagingService.listShByMonf(monfKey);
        if (!schemes.isEmpty()) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "fSh диапазонов: " + schemes.size());
            return schemes;
        }
        throw new DaoException(
                "Нет окон схем (impIpgLoadMonfSh). Задайте окна и выполните «Разобрать»");
    }

    private IpgMonfExcelParser.ParseOutcome parseExcel(ImpIpgLoadMonf monf, ImpIpgLoadLogContext logCtx) {
        String resolvedPath = monf.iilmFilePath();
        if (resolvedPath == null || resolvedPath.isBlank()) {
            throw new DaoException("У Monf=" + monf.iilmKey() + " не задан iilmFilePath");
        }
        Path path = Path.of(resolvedPath);
        if (!Files.isRegularFile(path)) {
            throw new IpgMonfExcelException("Файл не найден: " + resolvedPath);
        }
        String limColumn = monf.iilmLimColumn();
        if (limColumn == null || limColumn.isBlank()) {
            limColumn = "лимит";
        }
        int sumFirst = monf.iilmSumFirst() != null ? monf.iilmSumFirst() : 1;
        String branchColumn = monf.iilmBranchColumn();
        logCtx.append(INFO, FILE, FILE_RESOLVE_OK,
                "Файл: <code>" + ImpIpgLoadLogContext.esc(resolvedPath)
                        + "</code> · sheet="
                        + ImpIpgLoadLogContext.esc(nullToDash(monf.iilmSheet()))
                        + " · branchColumn="
                        + ImpIpgLoadLogContext.esc(
                                branchColumn == null || branchColumn.isBlank() ? "—" : branchColumn));
        return parser.parse(
                path,
                monf.iilmSheet(),
                limColumn,
                monf.iilmQuarter(),
                sumFirst,
                loadCostPool().names(),
                branchColumn);
    }

    private List<ImpIpgMonfParseRow> filterBySchemes(
            List<ImpIpgMonfParseRow> hits, List<ImpIpgLoadMonfSh> schemes) {
        List<ImpIpgMonfParseRow> out = new ArrayList<>();
        for (ImpIpgMonfParseRow hit : hits) {
            if (findScheme(schemes, hit.rowNo()).isPresent()) {
                out.add(hit);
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

    private PersistStats persistRows(
            int monfKey,
            List<ImpIpgMonfParseRow> hits,
            List<ImpIpgLoadMonfSh> schemes,
            CostPool costPool,
            List<String> problems) {
        int persisted = 0;
        int root = 0;
        int cost = 0;
        int skip = 0;
        for (ImpIpgMonfParseRow hit : hits) {
            ImpIpgLoadMonfSh sh = findScheme(schemes, hit.rowNo())
                    .orElseThrow(() -> new DaoException("нет fSh для row=" + hit.rowNo()));
            String role;
            if (hit.skipped() && "COST".equals(hit.skipReason())) {
                role = "COST";
            } else if (hit.skipped()) {
                role = "SKIP";
            } else {
                role = "ROOT";
            }
            // B pre-hint: имя ∈ cost-пул даже если парсер не пометил (защита)
            if (hit.name() != null && costPool.names().contains(hit.name().trim())) {
                role = "COST";
            }
            switch (role) {
                case "COST" -> cost++;
                case "SKIP" -> skip++;
                default -> root++;
            }
            BigDecimal[] quarters = hit.quarters().toArray(BigDecimal[]::new);
            BigDecimal[] months = hit.months().toArray(BigDecimal[]::new);
            try {
                stagingService.createRow(
                        monfKey,
                        sh.iilmsKey(),
                        hit.rowNo(),
                        hit.cstCode(),
                        hit.name(),
                        hit.limYear(),
                        quarters,
                        months,
                        role,
                        hit.skipReason());
                persisted++;
            } catch (RuntimeException ex) {
                addProblem(problems, "A persist row " + hit.rowNo() + " " + hit.cstCode()
                        + ": " + ex.getMessage());
            }
        }
        return new PersistStats(persisted, root, cost, skip);
    }

    private StampStats stampRows(
            int ipgKey,
            List<ImpIpgLoadMonfRow> rows,
            CostPool costPool,
            List<String> problems,
            ImpIpgLoadLogContext logCtx) {
        int stc = 0;
        int cst = 0;
        // B — stcKey по имени
        List<ImpIpgLoadMonfRow> afterB = new ArrayList<>(rows.size());
        for (ImpIpgLoadMonfRow row : rows) {
            ImpIpgLoadMonfRow stamped = row;
            if (row.iilmrName() != null && !row.iilmrName().isBlank()) {
                String name = row.iilmrName().trim();
                Integer key = costPool.nameToKey().get(name);
                if (key != null) {
                    stamped = withStc(row, key, "COST");
                    stc++;
                } else if (costPool.ambiguousNames().contains(name)) {
                    addProblem(problems, "B row " + row.iilmrExcelRow()
                            + " имя «" + name + "»: несколько stcKey");
                }
            }
            afterB.add(stamped);
        }
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS, "B stcKey: " + stc);

        // C — cstAgPn по коду
        Map<String, Integer> codeCache = new HashMap<>();
        List<ImpIpgLoadMonfRow> afterC = new ArrayList<>(afterB.size());
        for (ImpIpgLoadMonfRow row : afterB) {
            ImpIpgLoadMonfRow stamped = row;
            String code = row.iilmrCode();
            if (code != null && !code.isBlank()) {
                Integer cstKey = codeCache.computeIfAbsent(code.trim(), this::lookupCst);
                if (cstKey != null) {
                    stamped = withCst(row, cstKey);
                    cst++;
                } else if ("ROOT".equals(row.iilmrRole()) || "COST".equals(row.iilmrRole())) {
                    addProblem(problems, "C row " + row.iilmrExcelRow()
                            + " " + code + ": нет cstAgPn");
                }
            }
            afterC.add(stamped);
        }
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS, "C cstAgPn: " + cst);

        // D — ipgPn для ROOT без stcKey + с cstAgPn
        Map<String, List<IpgPn>> byCode = MonfIpgPnMatcher.indexByCode(leavesService.listPns(ipgKey));
        int ipg = 0;
        List<ImpIpgLoadMonfRow> afterD = new ArrayList<>(afterC.size());
        for (ImpIpgLoadMonfRow row : afterC) {
            ImpIpgLoadMonfRow stamped = row;
            boolean rootCandidate = row.iilmrStcKey() == null
                    && row.iilmrCstAgPn() != null
                    && row.iilmrCode() != null
                    && !row.iilmrCode().isBlank()
                    && !"COST".equals(row.iilmrRole())
                    && !"DETAIL".equals(row.iilmrRole())
                    && !"SKIP".equals(row.iilmrRole());
            if (rootCandidate) {
                String label = "D row " + row.iilmrExcelRow() + " " + row.iilmrCode();
                MonfIpgPnMatcher.Match match = MonfIpgPnMatcher.match(
                        row.iilmrCode(),
                        row.iilmrLimYear(),
                        byCode,
                        label,
                        problems);
                if (match != null) {
                    stamped = withIpg(row, match.pn().ipgpKey(), "ROOT");
                    ipg++;
                }
            }
            afterD.add(stamped);
        }
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS, "D ipgPn: " + ipg);

        for (ImpIpgLoadMonfRow row : afterD) {
            if (!unchanged(row, rows)) {
                stagingService.updateRow(row);
            }
        }
        return new StampStats(stc, cst, ipg);
    }

    private OgStats stampOg(
            ImpIpgLoadMonf monf,
            List<ImpIpgLoadMonfRow> rows,
            Map<Integer, String> branchByRow,
            List<String> problems,
            ImpIpgLoadLogContext logCtx) {
        if (branchByRow.isEmpty()) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "E skip: нет меток филиала (branchColumn пуст или колонка не найдена)");
            return new OgStats(0, 0);
        }
        if (monf.iilmUtPl() == null) {
            addProblem(problems, "E: нет utPl на Monf — алиасы зоны агента недоступны");
            logCtx.append(WARNING, PROGPREP, PROGPREP_STATS,
                    "E skip: utPl не задан · labels=" + branchByRow.size());
            return new OgStats(0, branchByRow.size());
        }
        IpgUtPl plan = utPlDao.findUtPlByKey(monf.iilmUtPl())
                .orElseThrow(() -> new DaoException("ipgUtPl не найден: " + monf.iilmUtPl()));
        int agKey = plan.iuplAg();
        List<IpgLdMOgAlias> aliases = aliasService.listByAg(agKey);
        Map<String, Integer> aliasToOg = new HashMap<>();
        for (IpgLdMOgAlias alias : aliases) {
            aliasToOg.put(alias.ildaAlias(), alias.ildaOg());
        }
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "E LdM aliases ag=" + agKey + " · pool=" + aliasToOg.size()
                        + " · labels=" + branchByRow.size());
        int stamped = 0;
        int unresolved = 0;
        for (ImpIpgLoadMonfRow row : rows) {
            String label = branchByRow.get(row.iilmrExcelRow());
            if (label == null || label.isBlank()) {
                continue;
            }
            String trimmed = DefaultIpgLdMOgAliasService.normalizeAlias(label);
            if (trimmed == null) {
                continue;
            }
            Integer ogKey = aliasToOg.get(trimmed);
            if (ogKey == null) {
                unresolved++;
                addProblem(problems, "E row " + row.iilmrExcelRow() + " «" + trimmed
                        + "»: нет алиаса в зоне ag=" + agKey);
                continue;
            }
            stagingService.updateRow(withOg(row, ogKey));
            stamped++;
        }
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "E ogKey: stamped=" + stamped + " · unresolved=" + unresolved);
        return new OgStats(stamped, unresolved);
    }

    /**
     * Счётчики ролей staging после «Разобрать» (для лога A).
     */
    private static PersistStats countRoles(List<ImpIpgLoadMonfRow> rows) {
        int root = 0;
        int cost = 0;
        int skip = 0;
        for (ImpIpgLoadMonfRow row : rows) {
            String role = row.iilmrRole();
            if ("COST".equals(role) || "DETAIL".equals(role)) {
                cost++;
            } else if ("SKIP".equals(role)) {
                skip++;
            } else {
                root++;
            }
        }
        return new PersistStats(rows.size(), root, cost, skip);
    }

    /**
     * Филиал из note Parse ({@code branch=…}), если колонка была задана.
     */
    private static Map<Integer, String> branchLabelsFromNotes(List<ImpIpgLoadMonfRow> rows) {
        Map<Integer, String> map = new HashMap<>();
        for (ImpIpgLoadMonfRow row : rows) {
            String note = row.iilmrNote();
            if (note != null && note.startsWith("branch=")) {
                String label = note.substring("branch=".length()).trim();
                if (!label.isEmpty()) {
                    map.put(row.iilmrExcelRow(), label);
                }
            }
        }
        return map;
    }

    private static Map<Integer, String> collectBranchLabels(List<ImpIpgMonfParseRow> hits) {
        Map<Integer, String> map = new HashMap<>();
        for (ImpIpgMonfParseRow hit : hits) {
            if (hit.branchLabel() != null && !hit.branchLabel().isBlank()) {
                map.put(hit.rowNo(), hit.branchLabel().trim());
            }
        }
        return map;
    }

    private static boolean unchanged(ImpIpgLoadMonfRow stamped, List<ImpIpgLoadMonfRow> original) {
        for (ImpIpgLoadMonfRow row : original) {
            if (row.iilmrKey() == stamped.iilmrKey()) {
                return Objects.equals(row.iilmrStcKey(), stamped.iilmrStcKey())
                        && Objects.equals(row.iilmrCstAgPn(), stamped.iilmrCstAgPn())
                        && Objects.equals(row.iilmrIpgPn(), stamped.iilmrIpgPn())
                        && Objects.equals(row.iilmrOgKey(), stamped.iilmrOgKey())
                        && Objects.equals(row.iilmrRole(), stamped.iilmrRole());
            }
        }
        return false;
    }

    private Integer lookupCst(String code) {
        return cstAgPnDao.findByCodeExact(code)
                .map(CstAgPn::cstapKey)
                .orElse(null);
    }

    private static int countOrphans(List<ImpIpgLoadMonfRow> rows) {
        int n = 0;
        for (ImpIpgLoadMonfRow row : rows) {
            if ("ROOT".equals(row.iilmrRole()) && row.iilmrIpgPn() == null) {
                n++;
            }
        }
        return n;
    }

    private static ImpIpgLoadMonfRow withStc(ImpIpgLoadMonfRow row, int stcKey, String role) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), stcKey, row.iilmrIpgPn(), row.iilmrOgKey(),
                role, row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }

    private static ImpIpgLoadMonfRow withCst(ImpIpgLoadMonfRow row, int cstAgPn) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                cstAgPn, row.iilmrStcKey(), row.iilmrIpgPn(), row.iilmrOgKey(),
                row.iilmrRole(), row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }

    private static ImpIpgLoadMonfRow withIpg(ImpIpgLoadMonfRow row, int ipgPn, String role) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), row.iilmrStcKey(), ipgPn, row.iilmrOgKey(),
                role, row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }

    private static ImpIpgLoadMonfRow withOg(ImpIpgLoadMonfRow row, int ogKey) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), row.iilmrStcKey(), row.iilmrIpgPn(), ogKey,
                row.iilmrRole(), row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }

    private CostPool loadCostPool() {
        String schema = schema();
        String sql = "SELECT iciKey, iciName FROM " + schema + ".ipgCostItsNmAll";
        Set<String> names = new HashSet<>();
        Map<String, Integer> nameToKey = new HashMap<>();
        Set<String> ambiguous = new HashSet<>();
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                int key = resultSet.getInt(1);
                String name = resultSet.getString(2);
                if (name == null || name.isBlank()) {
                    continue;
                }
                String trimmed = name.trim();
                names.add(trimmed);
                Integer prev = nameToKey.putIfAbsent(trimmed, key);
                if (prev != null && !prev.equals(key)) {
                    nameToKey.remove(trimmed);
                    ambiguous.add(trimmed);
                }
            }
        } catch (SQLException exception) {
            log.log(Level.WARNING, "Не удалось загрузить ipgCostItsNmAll", exception);
        }
        return new CostPool(Set.copyOf(names), Map.copyOf(nameToKey), Set.copyOf(ambiguous));
    }

    private String schema() {
        try {
            String value = configurationService.loadConfig().schema();
            if (value == null || value.isBlank()) {
                return "ags";
            }
            return value.trim();
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            return "ags";
        }
    }

    private static void addProblem(List<String> problems, String message) {
        if (problems.size() < MAX_PROBLEMS) {
            problems.add(message);
        }
    }

    private static String nullToDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private record CostPool(
            Set<String> names,
            Map<String, Integer> nameToKey,
            Set<String> ambiguousNames) {
    }

    private record PersistStats(int persisted, int root, int cost, int skip) {
    }

    private record StampStats(int stc, int cst, int ipg) {
    }

    private record OgStats(int stamped, int unresolved) {
    }
}
