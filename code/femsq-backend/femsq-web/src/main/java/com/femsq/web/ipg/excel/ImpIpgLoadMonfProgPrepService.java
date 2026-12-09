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
import com.femsq.database.model.ImpIpgLoadMonfAgg;
import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import com.femsq.database.model.ImpIpgMonfAggCostRecognizeResult;
import com.femsq.database.model.ImpIpgMonfAggCostReviewRow;
import com.femsq.web.ipg.excel.IpgMonfExcelParser.AggExtractLine;
import com.femsq.database.model.ImpIpgMonfParseRow;
import com.femsq.database.model.ImpIpgMonfProgPrepResult;
import com.femsq.database.model.IpgLdMOgAlias;
import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgUtPl;
import com.femsq.database.model.StIpgTreeNode;
import com.femsq.database.model.StNetworkFull;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.ImpIpgLoadService;
import com.femsq.database.service.DefaultIpgLdMOgAliasService;
import com.femsq.database.service.IpgLdMOgAliasService;
import com.femsq.database.service.IpgLeavesService;
import com.femsq.database.service.StIpgStructureService;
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
 * ProgPrep A–H Monf: Gate (fSh+AGG) + stamps + двоящуры + ось T (C2 §6.6.4–6.6.6 · §6.6.9 · §6.8 лог).
 *
 * <p>AGG ≥1 обязателен (§6.6.9.4). B1 Excel ∈ AGG → AggRow; B1s DAG; B2 whitelist → Row
 * (§6.6.9.5e–.6).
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
    private final StIpgStructureService structureService;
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
            StIpgStructureService structureService,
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
        this.structureService = Objects.requireNonNull(structureService, "structureService");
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
            // L1 Gate: fSh + AGG + filter + cost-пул + A (staging с «Разобрать»)
            String gateSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "Gate / исходные");
            List<ImpIpgLoadMonfSh> schemes = ensureSchemes(monfKey, logCtx);
            List<ImpIpgLoadMonfAgg> aggWindows = ensureAggWindows(monfKey, logCtx);
            MonfStcFilterProfile gateFilter = MonfStcFilterProfile.parse(monf.iilmStcFilter());
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "filter= " + ImpIpgLoadLogContext.esc(gateFilter.serialize()));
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
                            + " · fSh=" + schemes.size()
                            + " · AGG=" + aggWindows.size());
            logCtx.endSpan(gateSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    "Gate OK · rows=" + persistStats.persisted()
                            + " · fSh=" + schemes.size()
                            + " · AGG=" + aggWindows.size());

            // L1 Штампы B→D (B0 география · B1 ∈ AGG ∩ filter · C · D)
            String stampsSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "Штампы B→D");
            StampStats stamps = stampRows(
                    monf, ipgKey, rows, costPool, aggWindows, gateFilter, problems, logCtx);
            logCtx.endSpan(stampsSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    "B=" + stamps.stc() + " · C=" + stamps.cst() + " · D=" + stamps.ipg());

            List<ImpIpgLoadMonfRow> afterD = stagingService.listRowsByMonf(monfKey);

            String eSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "E Филиал → og");
            OgStats ogStats = stampOg(monf, afterD, branchByRow, problems, logCtx);
            logCtx.endSpan(eSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    "E og stamped=" + ogStats.stamped() + " · unresolved=" + ogStats.unresolved());

            List<ImpIpgLoadMonfRow> afterE = stagingService.listRowsByMonf(monfKey);
            String fSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "F Orphans");
            int orphanCount = countOrphans(afterE);
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "orphans≈" + orphanCount + " · problems=" + problems.size());
            logCtx.endSpan(fSpan, SUCCESS, PROGPREP, PROGPREP_END, "F orphans=" + orphanCount);

            String gSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "G Двоящуры");
            MonfDualBranchMerger.Result gResult = MonfDualBranchMerger.merge(afterE);
            for (ImpIpgLoadMonfRow row : gResult.rows()) {
                stagingService.updateRow(row);
            }
            logCtx.append(SUCCESS, PROGPREP, PROGPREP_STATS,
                    "groups=" + gResult.groupCount()
                            + " · mergedRows=" + gResult.mergedRowCount());
            for (String line : gResult.logLines()) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            logCtx.endSpan(gSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    "G groups=" + gResult.groupCount() + " · merged=" + gResult.mergedRowCount());

            List<ImpIpgLoadMonfRow> afterG = stagingService.listRowsByMonf(monfKey);
            String hSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "H Ось T");
            MonfStagingMoneyNormalizer.Result hResult = MonfStagingMoneyNormalizer.normalize(afterG);
            for (ImpIpgLoadMonfRow row : hResult.rows()) {
                stagingService.updateRow(row);
            }
            logCtx.append(SUCCESS, PROGPREP, PROGPREP_STATS,
                    "processed=" + hResult.processed()
                            + " · fixed=" + hResult.fixed()
                            + " · blocked=" + hResult.blocked()
                            + " · struct=" + hResult.struct());
            for (String line : hResult.logLines()) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            logCtx.endSpan(hSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    "H fixed=" + hResult.fixed() + " · blocked=" + hResult.blocked());

            List<ImpIpgLoadMonfRow> afterH = stagingService.listRowsByMonf(monfKey);
            String blockSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "Блоки ROOT");
            MonfBlockBoundsAssigner.Result blocks = MonfBlockBoundsAssigner.assign(afterH);
            for (ImpIpgLoadMonfRow row : blocks.rows()) {
                if (row.iilmrBlockStart() != null) {
                    stagingService.updateRow(row);
                }
            }
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "ROOT with bounds=" + blocks.rootCount());
            logCtx.endSpan(blockSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    "blocks ROOT=" + blocks.rootCount());

            String partSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "PART / stcFilter");
            MonfStcFilterProfile filter = MonfStcFilterProfile.parse(monf.iilmStcFilter());
            MonfCostPartBinder.Result part = MonfCostPartBinder.bind(blocks.rows(), filter);
            for (ImpIpgLoadMonfRow row : part.rows()) {
                stagingService.updateRow(row);
            }
            logCtx.append(SUCCESS, PROGPREP, PROGPREP_STATS,
                    "filter=" + ImpIpgLoadLogContext.esc(filter.serialize())
                            + " · bound=" + part.boundCount()
                            + " · filtered=" + part.filteredCount()
                            + " · orphan=" + part.orphanCount());
            for (String line : part.logLines()) {
                logCtx.append(WARNING, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
                addProblem(problems, line);
            }
            logCtx.endSpan(partSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    "PART bound=" + part.boundCount() + " · filtered=" + part.filteredCount());

            if (!problems.isEmpty()) {
                String probSpan = logCtx.beginSpan(WARNING, PROGPREP, PROGPREP_START,
                        "Проблемы · " + problems.size());
                int shown = Math.min(problems.size(), MAX_PROBLEMS);
                for (int i = 0; i < shown; i++) {
                    logCtx.append(WARNING, PROGPREP, PROGPREP_STATS,
                            ImpIpgLoadLogContext.esc(problems.get(i)));
                }
                if (problems.size() > shown) {
                    logCtx.append(WARNING, PROGPREP, PROGPREP_STATS,
                            "… ещё " + (problems.size() - shown) + " проблем");
                }
                logCtx.endSpan(probSpan, WARNING, PROGPREP, PROGPREP_END,
                        "проблем " + problems.size());
            }

            ImpIpgMonfStageLog.endActive(
                    logCtx,
                    root,
                    SUCCESS,
                    MONF_END,
                    "Подготовка завершена · строек " + persistStats.root()
                            + " · ipgPn " + stamps.ipg()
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

    /**
     * Итеративное распознавание cost ∈ AGG (B0+B1), без C…H / PART.
     *
     * <p>UX C §6.6.9 / §6.6.9.5e: Excel ∈ AGG → AggRow + stamp; «Разобрать»/fSh не нужны.
     *
     * @param monfKey ключ {@code impIpgLoadMonf}
     */
    public ImpIpgMonfAggCostRecognizeResult recognizeAggCost(int monfKey) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        log.info(() -> "recognizeAggCost monf=" + monfKey);

        List<ImpIpgLoadMonfAgg> aggWindows = stagingService.listAggByMonf(monfKey);
        if (aggWindows.isEmpty()) {
            throw new DaoException(
                    "Нет AGG-окон (impIpgLoadMonfAgg). Задайте ≥1 окно на вкладке «AGG cost»");
        }

        MonfStcFilterProfile filter = MonfStcFilterProfile.parse(monf.iilmStcFilter());
        CostPool costPool = loadCostPool();
        AggRefreshResult refresh = refreshAndStampAggRows(monf, aggWindows, costPool, filter);

        List<String> problems = new ArrayList<>();
        problems.addAll(refresh.b1().warnLines());
        problems.addAll(refresh.b1().problemLines());
        problems.addAll(refresh.b1s().logLines());

        List<ImpIpgMonfAggCostReviewRow> review = buildAggCostReview(
                refresh.b1s().rows(),
                aggWindows,
                refresh.b1().warnLines());

        return new ImpIpgMonfAggCostRecognizeResult(
                monfKey,
                filter.serialize(),
                aggWindows.size(),
                refresh.b1s().rows().size(),
                refresh.b1().stampedCount(),
                refresh.b1().skippedFilter(),
                refresh.b1().ambiguousCount(),
                List.copyOf(problems),
                List.copyOf(review));
    }

    /**
     * Excel ∈ AGG → B1 stamp → B1s DAG → clear+insert AggRow (§6.6.9.5e–.6).
     */
    private AggRefreshResult refreshAndStampAggRows(
            ImpIpgLoadMonf monf,
            List<ImpIpgLoadMonfAgg> aggWindows,
            CostPool costPool,
            MonfStcFilterProfile filter) {
        Path path = resolveMonfExcelPath(monf);
        String limColumn = monf.iilmLimColumn();
        if (limColumn == null || limColumn.isBlank()) {
            limColumn = "лимит";
        }
        List<int[]> windows = new ArrayList<>(aggWindows.size());
        for (ImpIpgLoadMonfAgg agg : aggWindows) {
            windows.add(new int[] {agg.iilmaStart(), agg.iilmaEnd(), agg.iilmaKey()});
        }
        List<AggExtractLine> extracted = parser.extractAggCostWindows(
                path, monf.iilmSheet(), limColumn, windows);
        List<MonfAggCostStamp.AggDraft> drafts = new ArrayList<>(extracted.size());
        for (AggExtractLine line : extracted) {
            drafts.add(new MonfAggCostStamp.AggDraft(
                    monf.iilmKey(),
                    line.aggKey(),
                    line.excelRow(),
                    line.name(),
                    line.code(),
                    line.limYear()));
        }
        MonfAggCostStamp.AggResult b1 = MonfAggCostStamp.stampAggRows(
                drafts,
                costPool.nameToKey(),
                costPool.ambiguousNames(),
                filter);
        MonfAggCostStructureCheck.DagIndex dag = loadCostDagIndex();
        MonfAggCostStructureCheck.Result b1s = MonfAggCostStructureCheck.check(
                b1.rows(),
                dag.parentByChild(),
                dag.childrenByParent(),
                filter);
        stagingService.clearAggRowsByMonf(monf.iilmKey());
        stagingService.createAggRowsBatch(b1s.rows());
        log.info(() -> "refreshAggRows monf=" + monf.iilmKey()
                + " extracted=" + extracted.size()
                + " stamped=" + b1.stampedCount()
                + " b1sCompatible=" + b1s.compatible());
        return new AggRefreshResult(b1, b1s);
    }

    private MonfAggCostStructureCheck.DagIndex loadCostDagIndex() {
        int netKey = resolveDefaultCostNet();
        List<StIpgTreeNode> tree = structureService.getTree(netKey, null);
        Map<Integer, Integer> parentByChild = new HashMap<>();
        for (StIpgTreeNode node : tree) {
            if (node.childKey() == null) {
                continue;
            }
            parentByChild.put(node.childKey(), node.parentKey());
        }
        return MonfAggCostStructureCheck.indexDag(parentByChild);
    }

    private int resolveDefaultCostNet() {
        for (StNetworkFull net : structureService.listCostNetworks()) {
            if (net.stnType() != null && net.stnType() == 2) {
                return net.stnKey();
            }
        }
        List<StNetworkFull> all = structureService.listCostNetworks();
        if (all.isEmpty()) {
            throw new DaoException("Нет stNet type=cost для B1s");
        }
        return all.get(0).stnKey();
    }

    private record AggRefreshResult(
            MonfAggCostStamp.AggResult b1,
            MonfAggCostStructureCheck.Result b1s) {
    }

    private Path resolveMonfExcelPath(ImpIpgLoadMonf monf) {
        String resolvedPath = monf.iilmFilePath();
        if (resolvedPath == null || resolvedPath.isBlank()) {
            throw new DaoException("У Monf=" + monf.iilmKey() + " не задан iilmFilePath");
        }
        Path path = Path.of(resolvedPath);
        if (!Files.isRegularFile(path)) {
            throw new IpgMonfExcelException("Файл не найден: " + resolvedPath);
        }
        return path;
    }

    /**
     * Обзор AggRow (+ синтетика WARN filter∖AGG) для UI.
     */
    private static List<ImpIpgMonfAggCostReviewRow> buildAggCostReview(
            List<ImpIpgLoadMonfAggRowInsert> afterB1,
            List<ImpIpgLoadMonfAgg> aggWindows,
            List<String> warnLines) {
        Map<Integer, ImpIpgLoadMonfAgg> byKey = new HashMap<>();
        for (ImpIpgLoadMonfAgg agg : aggWindows) {
            byKey.put(agg.iilmaKey(), agg);
        }
        List<ImpIpgMonfAggCostReviewRow> out = new ArrayList<>();
        for (ImpIpgLoadMonfAggRowInsert row : afterB1) {
            ImpIpgLoadMonfAgg window = byKey.get(row.aggKey());
            String role = row.stcKey() != null ? MonfAggCostStamp.ROLE_COST : null;
            out.add(new ImpIpgMonfAggCostReviewRow(
                    row.excelRow(),
                    row.name(),
                    row.stcKey(),
                    role,
                    row.nameStatus(),
                    row.gridStatus(),
                    window == null ? null : window.iilmaNum(),
                    window == null ? null : window.iilmaScheme()));
        }
        for (String warn : warnLines) {
            Integer key = parseWarnFilterKey(warn);
            if (key == null) {
                continue;
            }
            out.add(new ImpIpgMonfAggCostReviewRow(
                    null,
                    "filter stcKey=" + key,
                    key,
                    null,
                    MonfAggCostStamp.NAME_WARN_FILTER,
                    MonfAggCostStamp.GRID_MISSING,
                    null,
                    null));
        }
        return out;
    }

    private static Integer parseWarnFilterKey(String warn) {
        if (warn == null) {
            return null;
        }
        String marker = "stcKey=";
        int idx = warn.indexOf(marker);
        if (idx < 0) {
            return null;
        }
        int start = idx + marker.length();
        int end = start;
        while (end < warn.length() && Character.isDigit(warn.charAt(end))) {
            end++;
        }
        if (end == start) {
            return null;
        }
        return Integer.parseInt(warn.substring(start, end));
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

    /**
     * AGG-окна cost обязательны ≥1 (§6.6.9.4); auto-границы запрещены.
     */
    private List<ImpIpgLoadMonfAgg> ensureAggWindows(int monfKey, ImpIpgLoadLogContext logCtx) {
        List<ImpIpgLoadMonfAgg> aggs = stagingService.listAggByMonf(monfKey);
        if (aggs.isEmpty()) {
            throw new DaoException(
                    "Нет AGG-окон (impIpgLoadMonfAgg). Задайте ≥1 окно на вкладке «AGG cost»");
        }
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS, "AGG окон: " + aggs.size());
        for (ImpIpgLoadMonfAgg agg : aggs) {
            String scheme = agg.iilmaScheme() == null ? "общий" : ("sh=" + agg.iilmaScheme());
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "AGG #" + agg.iilmaNum() + " · " + scheme
                            + " · r" + agg.iilmaStart() + "–" + agg.iilmaEnd());
        }
        return aggs;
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
            ImpIpgLoadMonf monf,
            int ipgKey,
            List<ImpIpgLoadMonfRow> rows,
            CostPool costPool,
            List<ImpIpgLoadMonfAgg> aggWindows,
            MonfStcFilterProfile filter,
            List<String> problems,
            ImpIpgLoadLogContext logCtx) {
        int stc = 0;
        int cst = 0;

        // B0 — география AGG (§6.6.9.4)
        String b0Span = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "B0 AGG");
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "окон=" + aggWindows.size()
                        + " · filter=" + ImpIpgLoadLogContext.esc(filter.serialize())
                        + " · costPool=" + costPool.nameToKey().size());
        logCtx.endSpan(b0Span, SUCCESS, PROGPREP, PROGPREP_END, "B0 окон=" + aggWindows.size());

        // B1 — Excel ∈ AGG → AggRow + stamp (§6.6.9.5e)
        String b1Span = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "B1 AggRow ∈ AGG ∩ filter");
        AggRefreshResult refresh = refreshAndStampAggRows(monf, aggWindows, costPool, filter);
        MonfAggCostStamp.AggResult b1 = refresh.b1();
        MonfAggCostStructureCheck.Result b1s = refresh.b1s();
        stc = b1.stampedCount();
        int inAgg = b1s.rows().size();
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "AggRow=" + inAgg
                        + " · stamped=" + stc
                        + " · skipFilter=" + b1.skippedFilter()
                        + " · ambiguous=" + b1.ambiguousCount());
        for (String warn : b1.warnLines()) {
            logCtx.append(WARNING, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(warn));
            addProblem(problems, warn);
        }
        for (String problem : b1.problemLines()) {
            addProblem(problems, problem);
        }
        if (inAgg > 0 && stc == 0) {
            String soft = "B1 soft: 0 штампов stcKey при " + inAgg
                    + " AggRow — итерация «Распознать cost» / синонимы / filter";
            logCtx.append(WARNING, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(soft));
            addProblem(problems, soft);
        }
        logCtx.endSpan(b1Span, SUCCESS, PROGPREP, PROGPREP_END, "B1 AggRow stcKey=" + stc);

        // B1s — структура AGG ↔ DAG (§6.6.9.6)
        String b1sSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "B1s структура AGG ↔ DAG");
        for (String line : b1s.logLines()) {
            logCtx.append(
                    b1s.compatible() ? INFO : WARNING,
                    PROGPREP,
                    PROGPREP_STATS,
                    ImpIpgLoadLogContext.esc(line));
            if (!b1s.compatible()) {
                addProblem(problems, line);
            }
        }
        logCtx.endSpan(
                b1sSpan,
                b1s.compatible() ? SUCCESS : WARNING,
                PROGPREP,
                PROGPREP_END,
                "B1s "
                        + (b1s.compatible() ? "OK" : ("дыры=" + b1s.holeKeys().size()
                        + " · лишнее=" + b1s.extraKeys().size())));

        // Row cost clear + B2 whitelist → ROOT blocks (§6.6.9.6)
        String b2Span = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "B2 whitelist → Row");
        List<ImpIpgLoadMonfRow> cleared = new ArrayList<>(rows.size());
        for (ImpIpgLoadMonfRow row : rows) {
            cleared.add(MonfAggCostStamp.clearCostStamp(row));
        }
        Set<Integer> whitelistKeys = new HashSet<>();
        Map<String, Integer> stampedNames = new HashMap<>();
        for (ImpIpgLoadMonfAggRowInsert aggRow : b1s.rows()) {
            if (aggRow.stcKey() == null) {
                continue;
            }
            whitelistKeys.add(aggRow.stcKey());
            if (aggRow.name() != null && !aggRow.name().isBlank()) {
                stampedNames.put(aggRow.name().trim(), aggRow.stcKey());
            }
        }
        Map<String, Integer> nameMap = MonfAggCostWhitelistTransfer.buildNameMap(
                stampedNames, costPool.nameToKey(), whitelistKeys);
        MonfAggCostWhitelistTransfer.Result b2 = MonfAggCostWhitelistTransfer.transfer(
                cleared, whitelistKeys, nameMap);
        for (String line : b2.logLines()) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
        }
        List<ImpIpgLoadMonfRow> afterB = new ArrayList<>(b2.rows().size());
        for (ImpIpgLoadMonfRow row : b2.rows()) {
            if (!unchanged(row, rows)) {
                stagingService.updateRow(row);
            }
            afterB.add(row);
        }
        logCtx.endSpan(b2Span, SUCCESS, PROGPREP, PROGPREP_END, "B2 Row COST=" + b2.stampedCount());

        // C — cstAgPn по коду
        String cSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "C cstAgPn по коду");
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
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS, "stamped=" + cst);
        logCtx.endSpan(cSpan, SUCCESS, PROGPREP, PROGPREP_END, "C cstAgPn=" + cst);

        // D — ipgPn для ROOT без stcKey + с cstAgPn
        String dSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, "D ipgPn (ROOT)");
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
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS, "stamped=" + ipg);
        logCtx.endSpan(dSpan, SUCCESS, PROGPREP, PROGPREP_END, "D ipgPn=" + ipg);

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
