package com.femsq.web.ipg.excel;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.dao.CstAgPnDao;
import com.femsq.database.dao.IpgUtPlDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.ipglog.ImpIpgLoadLogLevel;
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
import com.femsq.database.model.ImpIpgLoadMonfAggRow;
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
import com.femsq.database.model.IpgSh;
import com.femsq.database.model.IpgUtPl;
import com.femsq.database.model.StIpgTreeNode;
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.springframework.stereotype.Service;

/**
 * ProgPrep A–H Monf: Gate (fSh+AGG) + stamps + двоящуры + ось T
 * (C2 §6.6.4–6.6.6 · §6.6.9 · §6.6.9.13.0.1 · §6.8 лог).
 *
 * <p>Порядок (§6.6.9.13.0.3 / .13.4 / §6.11.9.2): B→C → E → <strong>blocks → PART → I-block(C+T)</strong>
 * → G′(2a identified ROOT) → <strong>итоги агента</strong> → D → propagate → H → <strong>F</strong>…;
 * D/F в «Ход» — сводки корзин 2/4 (не простыня {@code D row}).
 *
 * <p>AGG ≥1 обязателен (§6.6.9.4); ≤1 блок на схему / «в целом» (§6.6.9.11). Excel ∈ AGG →
 * AggRow; разбор блоков + ∪; whitelist ∪ → Row (§6.6.9.5e–.6 / .11).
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
    private final MonfStcFilterResolver filterResolver;
    private final MonfCostNetLookup costNetLookup;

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
            DatabaseConfigurationService configurationService,
            MonfStcFilterResolver filterResolver,
            MonfCostNetLookup costNetLookup) {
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
        this.filterResolver = Objects.requireNonNull(filterResolver, "filterResolver");
        this.costNetLookup = Objects.requireNonNull(costNetLookup, "costNetLookup");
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
            // Два крупных L1 (§6.10.6 / UX «Ход»): до / после сопоставления с пунктами ИП
            String beforeIpgp = logCtx.beginSpan(
                    INFO, PROGPREP, PROGPREP_START, "До сопоставления с пунктами ИП");

            // L2: проверка исходных (схемы, окна агрегации, фильтр, справочник, staging)
            List<ImpIpgLoadMonfSh> schemes = ensureSchemes(monfKey);
            List<ImpIpgLoadMonfAgg> aggWindows = ensureAggWindows(monfKey);
            MonfStcFilterProfile gateFilter = filterResolver.resolve(monf.iilmStcFilter());
            CostPool costPool = loadCostPool();
            requireFilterWithinAgg(monf, aggWindows, costPool, gateFilter);

            List<ImpIpgLoadMonfRow> rows = stagingService.listRowsByMonf(monfKey);
            if (rows.isEmpty()) {
                throw new DaoException(
                        "Staging пуст — сначала «Разобрать» (окно схем + Excel → Row)");
            }
            Map<Integer, String> branchByRow = branchLabelsFromNotes(rows);
            PersistStats persistStats = countRoles(rows);
            MonfGateHodLog.emit(logCtx, new MonfGateHodLog.Input(
                    schemes,
                    aggWindows,
                    gateFilter,
                    costPool.names().size(),
                    costPool.nameToKey().size(),
                    persistStats.persisted(),
                    branchByRow.size(),
                    schemeNameByKey()));

            // L2 разбор блоков AGG + штампы B→C (D — после E/G′, §6.6.9.13.0.1).
            // Строки держим в памяти — без listRowsByMonf между фазами (VPN).
            StampThroughCResult stampsBc = stampRowsThroughC(
                    monf, rows, costPool, aggWindows, gateFilter, problems, logCtx);
            List<ImpIpgLoadMonfRow> afterC = stampsBc.rows();

            String eSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, MonfEHodLog.TITLE);
            OgResult ogStats = stampOg(monf, afterC, branchByRow, problems);
            for (String line : ogStats.logLines()) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            logCtx.endSpan(eSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    MonfEHodLog.closing(ogStats.stamped(), ogStats.unresolved()));
            List<ImpIpgLoadMonfRow> afterE = ogStats.rows();

            // §6.6.9.13.0.3: bounds → PART → I-block → G′(identified ROOT)
            MonfStcFilterProfile filter = filterResolver.resolve(monf.iilmStcFilter());
            String blockSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, MonfGhpHodLog.BLOCKS_TITLE);
            MonfBlockBoundsAssigner.Result blocks = MonfBlockBoundsAssigner.assign(afterE);
            int blockPersisted = persistChangedRows(
                    blocks.rows(), indexByKey(afterE), PersistMode.META);
            for (String line : MonfGhpHodLog.blocksSummaryLines(
                    blocks.rootCount(), blockPersisted)) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            logCtx.endSpan(blockSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    MonfGhpHodLog.blocksClosing(blocks.rootCount()));

            String partSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, MonfGhpHodLog.PART_TITLE);
            MonfCostPartBinder.Result part = MonfCostPartBinder.bind(blocks.rows(), filter);
            int partPersisted = persistChangedRows(
                    part.rows(), indexByKey(blocks.rows()), PersistMode.META);
            for (String line : MonfGhpHodLog.partSummaryLines(
                    MonfAggBlocksLog.formatFilterLabel(filter),
                    part.boundCount(),
                    part.filteredCount(),
                    part.orphanCount())) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            if (partPersisted > 0) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, "изменено строк = " + partPersisted);
            }
            for (String line : MonfGhpHodLog.takeDetails(
                    part.logLines(), MonfGhpHodLog.DEFAULT_DETAIL_TOP)) {
                logCtx.append(WARNING, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            String partOrphanProblem = MonfGhpHodLog.partOrphanProblemLine(part.orphanCount());
            if (partOrphanProblem != null) {
                addProblem(problems, partOrphanProblem);
            }
            logCtx.endSpan(partSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    MonfGhpHodLog.partClosing(part.boundCount(), part.filteredCount()));

            String ibSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, MonfGhpHodLog.IBLOCK_TITLE);
            MonfBlockHodContext hodCtx = buildBlockHodContext(monf, schemes, costPool);
            MonfBlockIdentityGate.Result iBlock =
                    MonfBlockIdentityGate.evaluate(part.rows(), filter, hodCtx);
            persistChangedRows(
                    iBlock.rows(), indexByKey(part.rows()), PersistMode.FULL);
            for (String line : MonfGhpHodLog.iBlockSummaryLines(iBlock)) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            int cMismatch = iBlock.cBlocked() + iBlock.cAuthor();
            int yearMismatch = MonfGhpHodLog.yearMismatchCount(iBlock);
            int mismatched = MonfGhpHodLog.mismatchedBlocks(iBlock);
            var detailLevel = mismatched > 0 ? WARNING : INFO;
            for (String line : MonfGhpHodLog.takeDetails(
                    MonfGhpHodLog.iBlockOtherLines(iBlock), MonfGhpHodLog.DEFAULT_DETAIL_TOP)) {
                logCtx.append(detailLevel, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            MonfGhpHodLog.appendFailCardSpans(logCtx, iBlock.failCards());
            if (yearMismatch + cMismatch > 0 || mismatched > 0) {
                String ibNum = logCtx.spanNumber(ibSpan);
                String where = (ibNum == null ? "" : ibNum + " ")
                        + "«" + MonfGhpHodLog.IBLOCK_TITLE + "»";
                addProblem(problems, "Проверка блоков строек: рассогласованность сумм в блоке стройки"
                        + " · " + MonfGhpHodLog.YEAR_MONTHS_MISMATCH + " " + yearMismatch
                        + " · сумма статей не сошлась " + cMismatch
                        + " (детали — " + where + ")");
            }
            boolean ibOk = mismatched <= 0;
            logCtx.endSpan(ibSpan, ibOk ? SUCCESS : WARNING, PROGPREP, PROGPREP_END,
                    MonfGhpHodLog.iBlockClosing(iBlock));

            String gSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, MonfGhpHodLog.G_TITLE);
            int alreadyMerged = 0;
            for (ImpIpgLoadMonfRow row : iBlock.rows()) {
                if (row.iilmrMergedInto() != null) {
                    alreadyMerged++;
                }
            }
            MonfDualBranchMerger.Result gResult = MonfDualBranchMerger.merge(
                    iBlock.rows(), branchByRow, iBlock.identifiedRootKeys());
            int gPersisted = persistChangedRows(
                    gResult.rows(), indexByKey(iBlock.rows()), PersistMode.META);
            for (String line : MonfGhpHodLog.gSummaryLines(
                    gResult.groupCount(),
                    gResult.mergedRowCount(),
                    gPersisted,
                    alreadyMerged)) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            MonfGhpHodLog.appendGroupSpans(logCtx, gResult.groups());
            logCtx.endSpan(gSpan, SUCCESS, PROGPREP, PROGPREP_END,
                    MonfGhpHodLog.gClosing(gResult.groupCount(), gResult.mergedRowCount()));

            MonfAgentTotalsCheck.Result totals = appendAgentTotalsHod(
                    monf, gateFilter, problems, logCtx);

            int mismatchedBlocks = MonfGhpHodLog.mismatchedBlocks(iBlock);
            boolean totalsRefused = totals.refused();
            logCtx.endSpan(beforeIpgp, mismatchedBlocks > 0 || totalsRefused ? WARNING : SUCCESS,
                    PROGPREP, PROGPREP_END,
                    MonfGhpHodLog.beforeIpgpClosing(
                            blocks.rootCount(),
                            uniqueSiteCodes(gResult.rows()),
                            ogStats.stamped(),
                            iBlock.identified(),
                            iBlock.rootsChecked(),
                            gResult.groupCount(),
                            mismatchedBlocks,
                            totalsRefused));
            String afterIpgp = logCtx.beginSpan(
                    INFO, PROGPREP, PROGPREP_START,
                    "Сопоставление с пунктами инвестиционной программы и последующее");

            IpgStampResult ipgStamp = stampIpgPn(
                    monfKey, ipgKey, gResult.rows(), costPool, problems, logCtx);
            StampStats stamps = new StampStats(stampsBc.stc(), stampsBc.cst(), ipgStamp.stamped());
            MonfCostPartBinder.Result partIpg = MonfCostPartBinder.propagateIpgFromRoots(
                    ipgStamp.rows());
            int partIpgPersisted = persistChangedRows(
                    partIpg.rows(), indexByKey(ipgStamp.rows()), PersistMode.META);
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    MonfGhpHodLog.partIpgBindLine(partIpgPersisted));
            logCtx.endSpan(
                    ipgStamp.spanId(),
                    ipgStamp.queue() > 0 ? WARNING : SUCCESS,
                    PROGPREP,
                    PROGPREP_END,
                    MonfCdHodLog.bindClosing(
                            ipgStamp.stamped(), ipgStamp.candidates(), ipgStamp.queue()));

            String hSpan = logCtx.beginSpan(
                    INFO, PROGPREP, PROGPREP_START, MonfGhpHodLog.YEAR_MONTHS_TITLE);
            MonfStagingMoneyNormalizer.Result hResult =
                    MonfStagingMoneyNormalizer.normalize(partIpg.rows());
            persistChangedRows(
                    hResult.rows(), indexByKey(partIpg.rows()), PersistMode.FULL);
            int writableRoots = MonfGhpHodLog.writableRootCount(hResult.rows());
            for (String line : MonfGhpHodLog.hSummaryLines(
                    hResult.processed(),
                    writableRoots,
                    hResult.quantum(),
                    hResult.author(),
                    hResult.blocked(),
                    hResult.struct(),
                    hResult.ok())) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            for (String line : MonfGhpHodLog.takeDetails(
                    MonfGhpHodLog.hDetailLines(hResult.quantum(), hResult.logLines()),
                    MonfGhpHodLog.DEFAULT_DETAIL_TOP)) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
            }
            boolean hOk = hResult.author() + hResult.blocked() + hResult.struct() <= 0;
            logCtx.endSpan(hSpan, hOk ? SUCCESS : WARNING, PROGPREP, PROGPREP_END,
                    MonfGhpHodLog.hClosing(
                            hResult.processed(),
                            hResult.ok(),
                            hResult.quantum(),
                            hResult.author(),
                            hResult.blocked(),
                            hResult.struct()));

            // F: роли COST_FILTERED / PENDING финальны (§6.6.9.13.4)
            List<ImpIpgLoadMonfRow> afterPart = hResult.rows();
            int orphanCount = appendBasket4Hod(monfKey, ipgKey, afterPart, problems, logCtx);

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

            int mismatchedAtEnd = MonfGhpHodLog.mismatchedBlocks(iBlock);
            logCtx.endSpan(
                    afterIpgp,
                    mismatchedAtEnd > 0 || totalsRefused || ipgStamp.queue() > 0 || !problems.isEmpty()
                            ? WARNING
                            : SUCCESS,
                    PROGPREP,
                    PROGPREP_END,
                    MonfGhpHodLog.afterIpgpClosing(
                            stamps.ipg(),
                            ipgStamp.candidates(),
                            part.boundCount(),
                            ipgStamp.queue()));

            String prepClosing = MonfGhpHodLog.prepClosing(
                    MonfAggBlocksLog.formatFilterLabel(gateFilter),
                    persistStats.root(),
                    stamps.ipg(),
                    hResult.fixed(),
                    hResult.blocked(),
                    mismatchedAtEnd,
                    totalsRefused);
            ImpIpgLoadLogLevel prepLevel = mismatchedAtEnd > 0 || totalsRefused ? WARNING : SUCCESS;
            ImpIpgMonfStageLog.endActive(
                    logCtx,
                    root,
                    prepLevel,
                    MONF_END,
                    prepClosing,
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
     * Состав агрегации без фильтра: имена окон → ключи каталога.
     *
     * @param monfKey ключ {@code impIpgLoadMonf}
     */
    public MonfAggComposition previewAggComposition(int monfKey) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        List<ImpIpgLoadMonfAgg> aggWindows = stagingService.listAggByMonf(monfKey);
        if (aggWindows.isEmpty()) {
            throw new DaoException(
                    "Нет AGG-окон (impIpgLoadMonfAgg). Задайте ≥1 окно на вкладке «Параметры»");
        }
        return composeAgg(monf, aggWindows, loadCostPool());
    }

    /**
     * Назначить фильтр файлу можно только если он не шире агрегации.
     */
    public void requireFilterAssignable(int monfKey, String stcFilter) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        MonfStcFilterProfile filter = filterResolver.resolve(stcFilter);
        if (filter.mode() == MonfStcFilterProfile.Mode.ALL || filter.loadAll()) {
            return;
        }
        List<ImpIpgLoadMonfAgg> aggWindows = stagingService.listAggByMonf(monfKey);
        if (aggWindows.isEmpty()) {
            throw new DaoException(
                    "Нет AGG-окон. Задайте окна агрегации до назначения фильтра");
        }
        MonfAggComposition composition = composeAgg(monf, aggWindows, loadCostPool());
        MonfAggFilterGate.requireWithin(filter, composition.stcKeys());
    }

    /**
     * Итеративное распознавание cost ∈ AGG, без C…H / PART.
     *
     * <p>UX C §6.6.9 / §6.6.9.5e: Excel ∈ AGG → AggRow + stamp; «Разобрать»/fSh не нужны.
     * §6.6.9.11: краткий L0=2 — разбор блоков + ∪ (полный ProgPrep — «Подготовить»).
     *
     * @param monfKey ключ {@code impIpgLoadMonf}
     */
    public ImpIpgMonfAggCostRecognizeResult recognizeAggCost(int monfKey) {
        ImpIpgLoadMonf monf = monfService.get(monfKey)
                .orElseThrow(() -> new DaoException("impIpgLoadMonf не найден: " + monfKey));
        log.info(() -> "recognizeAggCost monf=" + monfKey);

        ImpIpgLoadLogContext logCtx = new ImpIpgLoadLogContext(monfKey);
        ImpIpgMonfStageLog.Frame frame = ImpIpgMonfStageLog.begin(
                logCtx, Stage.PROGPREP, monfLabel(monf), false, monf.iilmResults());
        String root = frame.activeSpanId();

        try {
            List<ImpIpgLoadMonfAgg> aggWindows = stagingService.listAggByMonf(monfKey);
            if (aggWindows.isEmpty()) {
                throw new DaoException(
                        "Нет AGG-окон (impIpgLoadMonfAgg). Задайте ≥1 окно на вкладке «AGG cost»");
            }

            MonfStcFilterProfile filter = filterResolver.resolve(monf.iilmStcFilter());
            CostPool costPool = loadCostPool();
            requireFilterWithinAgg(monf, aggWindows, costPool, filter);
            AggRefreshResult refresh = refreshAndStampAggRows(
                    monf, aggWindows, costPool, filter, true);

            List<String> problems = new ArrayList<>();
            problems.addAll(refresh.b1().warnLines());
            problems.addAll(refresh.b1().problemLines());
            if (!refresh.b1s().compatible()) {
                CostDagBundle problemDag = loadCostDagBundle();
                for (String line : refresh.b1s().logLines()) {
                    problems.add(MonfAggBlocksLog.humanizeStructureLine(
                            line, problemDag.nameByKey()));
                }
            }

            MonfAggCostLogStats stats = MonfAggCostLogStats.from(refresh.b1s().rows());
            MonfAggBlocksLog.UnionStats union = appendRecognizeLog(
                    logCtx, aggWindows, filter, refresh, stats, problems);

            ImpIpgMonfStageLog.endActive(
                    logCtx,
                    root,
                    SUCCESS,
                    MONF_END,
                    "Распознавание завершено · статей в объединении: "
                            + union.unionKeys().size()
                            + " · сопоставлено: " + stats.stamped()
                            + " · вручную: " + stats.manual()
                            + " · полный разбор — кнопка «Подготовить»",
                    Stage.PROGPREP);
            String logHtml = ImpIpgMonfStageLog.persist(
                    logCtx, frame, true, monfService::updateResults, monfKey, log);

            List<ImpIpgMonfAggCostReviewRow> review = buildAggCostReview(
                    refresh.b1s().rows(),
                    aggWindows,
                    refresh.b1().warnLines());

            return new ImpIpgMonfAggCostRecognizeResult(
                    monfKey,
                    filter.serialize(),
                    aggWindows.size(),
                    stats.inAgg(),
                    refresh.b1().stampedCount(),
                    refresh.b1().skippedFilter(),
                    refresh.b1().ambiguousCount(),
                    List.copyOf(problems),
                    List.copyOf(review),
                    logHtml);
        } catch (RuntimeException ex) {
            logCtx.append(ERROR, PROGPREP, MONF_ERROR,
                    ImpIpgLoadLogContext.esc(String.valueOf(ex.getMessage())));
            ImpIpgMonfStageLog.endActive(
                    logCtx, root, ERROR, MONF_ERROR, "Распознавание cost прервано", Stage.PROGPREP);
            ImpIpgMonfStageLog.persist(
                    logCtx, frame, true, monfService::updateResults, monfKey, log);
            throw ex;
        }
    }

    /**
     * Краткое дерево L0=2 для «Распознать cost» (§6.6.9.11) — разбор блоков + ∪, без C…H.
     *
     * @return ∪ stamped ∩ фильтр
     */
    private MonfAggBlocksLog.UnionStats appendRecognizeLog(
            ImpIpgLoadLogContext logCtx,
            List<ImpIpgLoadMonfAgg> aggWindows,
            MonfStcFilterProfile filter,
            AggRefreshResult refresh,
            MonfAggCostLogStats stats,
            List<String> problems) {
        CostDagBundle dag = loadCostDagBundle();
        MonfAggBlocksLog.UnionStats union = MonfAggBlocksLog.append(
                logCtx,
                new MonfAggBlocksLog.Input(
                        aggWindows,
                        refresh.b1s().rows(),
                        dag.nameByKey(),
                        schemeNameByKey(),
                        MonfAggBlocksLog.formatFilterLabel(filter),
                        filter.effectivePartWhitelist(),
                        refresh.reused(),
                        refresh.b1().skippedFilter(),
                        refresh.b1().ambiguousCount(),
                        refresh.b1().warnLines(),
                        refresh.b1s().logLines(),
                        refresh.b1s().compatible()));
        if (stats.inAgg() > 0 && union.unionKeys().isEmpty()) {
            logCtx.append(WARNING, PROGPREP, PROGPREP_STATS,
                    "В объединении 0 статей при " + stats.inAgg()
                            + " строках таблицы агрегатов — проверьте синонимы, фильтр или ручной выбор");
        }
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
        return union;
    }

    /**
     * Excel ∈ AGG → B1 stamp → B1s DAG → clear+insert AggRow (§6.6.9.5e–.6).
     *
     * @param forceExcel {@code true} — всегда читать Excel («Распознать»);
     *                   {@code false} — reuse AggRow если уже есть штампы (ProgPrep).
     */
    private AggRefreshResult refreshAndStampAggRows(
            ImpIpgLoadMonf monf,
            List<ImpIpgLoadMonfAgg> aggWindows,
            CostPool costPool,
            MonfStcFilterProfile filter,
            boolean forceExcel) {
        CostDagBundle dag = loadCostDagBundle();
        int holeAggKey = aggWindows.get(0).iilmaKey();
        List<ImpIpgLoadMonfAggRow> previous = stagingService.listAggRowsByMonf(monf.iilmKey());

        MonfAggCostStamp.AggResult b1;
        int extractedCount;
        boolean reusedAgg = false;
        if (!forceExcel) {
            List<ImpIpgLoadMonfAggRowInsert> reused = new ArrayList<>();
            int stamped = 0;
            int skipped = 0;
            int ambiguous = 0;
            for (ImpIpgLoadMonfAggRow row : previous) {
                if (row.iilmarExcelRow() < 0) {
                    continue;
                }
                if (row.iilmarStcKey() != null) {
                    stamped++;
                }
                if (MonfAggCostStamp.NAME_FILTERED.equals(row.iilmarNameStatus())) {
                    skipped++;
                }
                if (MonfAggCostStamp.NAME_AMBIGUOUS.equals(row.iilmarNameStatus())) {
                    ambiguous++;
                }
                reused.add(toInsert(row));
            }
            boolean monthsMissing = false;
            for (ImpIpgLoadMonfAggRowInsert reusedRow : reused) {
                if (reusedRow.monthsMissing()) {
                    monthsMissing = true;
                    break;
                }
            }
            if (stamped > 0 && !reused.isEmpty() && !monthsMissing) {
                b1 = new MonfAggCostStamp.AggResult(
                        List.copyOf(reused),
                        stamped,
                        skipped,
                        ambiguous,
                        List.of(),
                        List.of());
                extractedCount = reused.size();
                reusedAgg = true;
                final int reusedN = reused.size();
                final int stampedN = stamped;
                log.info(() -> "refreshAggRows monf=" + monf.iilmKey()
                        + " reuseAggRow=" + reusedN + " stamped=" + stampedN);
            } else {
                b1 = null;
                extractedCount = 0;
            }
        } else {
            b1 = null;
            extractedCount = 0;
        }

        if (b1 == null) {
            Path path = resolveMonfExcelPath(monf);
            String limColumn = monf.iilmLimColumn();
            if (limColumn == null || limColumn.isBlank()) {
                limColumn = "лимит";
            }
            List<int[]> windows = new ArrayList<>(aggWindows.size());
            for (ImpIpgLoadMonfAgg agg : aggWindows) {
                windows.add(new int[] {agg.iilmaStart(), agg.iilmaEnd(), agg.iilmaKey()});
            }
            int sumFirst = monf.iilmSumFirst() != null ? monf.iilmSumFirst() : 1;
            List<AggExtractLine> extracted = parser.extractAggCostWindows(
                    path,
                    monf.iilmSheet(),
                    limColumn,
                    monf.iilmCodeColumn(),
                    monf.iilmNameColumn(),
                    monf.iilmQuarter(),
                    sumFirst,
                    windows);
            extractedCount = extracted.size();
            List<MonfAggCostStamp.AggDraft> drafts = new ArrayList<>(extracted.size());
            for (AggExtractLine line : extracted) {
                drafts.add(new MonfAggCostStamp.AggDraft(
                        monf.iilmKey(),
                        line.aggKey(),
                        line.excelRow(),
                        line.name(),
                        line.code(),
                        line.limYear(),
                        line.months(),
                        line.role()));
            }
            b1 = MonfAggCostStamp.stampAggRows(
                    drafts,
                    costPool.nameToKey(),
                    costPool.ambiguousNames(),
                    filter);
            b1 = overlayManualOverrides(b1, previous, filter);
            reusedAgg = false;
        } else {
            // reuse: срезать штампы вне текущего фильтра (напр. MANUAL после смены ALL→TRIPLET)
            b1 = enforceFilterOnStamps(b1, filter);
        }

        MonfAggCostStructureCheck.Result b1s = MonfAggCostStructureCheck.check(
                b1.rows(),
                dag.dag().parentByChild(),
                dag.dag().childrenByParent(),
                filter,
                holeAggKey,
                dag.nameByKey());
        stagingService.clearAggRowsByMonf(monf.iilmKey());
        stagingService.createAggRowsBatch(b1s.rows());
        int extractedFinal = extractedCount;
        MonfAggCostStamp.AggResult b1Final = b1;
        MonfAggCostStructureCheck.Result b1sFinal = b1s;
        log.info(() -> "refreshAggRows monf=" + monf.iilmKey()
                + " extracted=" + extractedFinal
                + " stamped=" + b1Final.stampedCount()
                + " b1sCompatible=" + b1sFinal.compatible()
                + " holes=" + b1sFinal.holeKeys().size());
        return new AggRefreshResult(b1, b1s, reusedAgg);
    }

    /**
     * Ручной выбор / сброс к авто для строки AggRow; пересчёт сетки B1s по Monf.
     *
     * <p>«Подготовить» принимает текущее сопоставление как вход ProgPrep — отдельный
     * флаг «принято» не нужен; ответственность оператора.
     *
     * @param aggRowKey   PK AggRow (не HOLE)
     * @param stcKey      выбранный узел (игнор при {@code resetToAuto})
     * @param resetToAuto сброс к авто-распознаванию по имени
     * @return строка после persist (новый id после clear+insert)
     */
    public ImpIpgLoadMonfAggRow setAggRowStc(int aggRowKey, Integer stcKey, boolean resetToAuto) {
        ImpIpgLoadMonfAggRow target = stagingService.findAggRow(aggRowKey)
                .orElseThrow(() -> new IllegalArgumentException("AggRow не найден: " + aggRowKey));
        if (target.iilmarExcelRow() < 0) {
            throw new IllegalArgumentException("Нельзя менять синтетическую строку HOLE");
        }
        if (target.isAgentTotal()) {
            throw new IllegalArgumentException("Строка «Всего» агента не статья структуры затрат");
        }
        ImpIpgLoadMonf monf = monfService.get(target.iilmarMonf())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Monf не найден: " + target.iilmarMonf()));
        List<ImpIpgLoadMonfAgg> aggWindows = stagingService.listAggByMonf(monf.iilmKey());
        if (aggWindows.isEmpty()) {
            throw new IllegalStateException("Нет AGG-окон — задайте окна перед выбором домена");
        }
        MonfStcFilterProfile filter = filterResolver.resolve(monf.iilmStcFilter());
        CostPool costPool = loadCostPool();
        CostDagBundle dag = loadCostDagBundle();
        int holeAggKey = aggWindows.get(0).iilmaKey();

        Integer autoKey = target.iilmarStcAutoKey();
        Integer newStc;
        String source;
        String nameStatus;
        if (resetToAuto) {
            MonfAggCostStamp.AggResult one = MonfAggCostStamp.stampAggRows(
                    List.of(new MonfAggCostStamp.AggDraft(
                            target.iilmarMonf(),
                            target.iilmarAgg(),
                            target.iilmarExcelRow(),
                            target.iilmarName(),
                            target.iilmarCode(),
                            target.iilmarLimYear(),
                            target.months(),
                            target.iilmarRole())),
                    costPool.nameToKey(),
                    costPool.ambiguousNames(),
                    filter);
            ImpIpgLoadMonfAggRowInsert stamped = one.rows().get(0);
            newStc = stamped.stcKey();
            autoKey = stamped.stcAutoKey();
            source = ImpIpgLoadMonfAggRowInsert.STC_AUTO;
            nameStatus = stamped.nameStatus();
        } else {
            if (stcKey == null) {
                throw new IllegalArgumentException("stcKey обязателен, либо resetToAuto=true");
            }
            if (!filter.allowsPart(stcKey)) {
                throw new IllegalArgumentException(
                        "stcKey=" + stcKey + " вне текущего фильтра PART — смените filter или узел");
            }
            if (autoKey == null
                    && ImpIpgLoadMonfAggRowInsert.STC_AUTO.equalsIgnoreCase(
                            nullToAuto(target.iilmarStcSource()))) {
                autoKey = target.iilmarStcKey();
            }
            newStc = stcKey;
            source = ImpIpgLoadMonfAggRowInsert.STC_MANUAL;
            nameStatus = MonfAggCostStamp.NAME_OK;
        }

        List<ImpIpgLoadMonfAggRowInsert> rebuilt = new ArrayList<>();
        for (ImpIpgLoadMonfAggRow row : stagingService.listAggRowsByMonf(monf.iilmKey())) {
            if (row.iilmarExcelRow() < 0) {
                continue;
            }
            if (row.iilmarKey() == aggRowKey) {
                rebuilt.add(toInsert(row).withStamp(
                        newStc,
                        nameStatus,
                        MonfAggCostStamp.GRID_PENDING,
                        source,
                        autoKey));
            } else {
                rebuilt.add(toInsert(row));
            }
        }

        MonfAggCostStructureCheck.Result b1s = MonfAggCostStructureCheck.check(
                rebuilt,
                dag.dag().parentByChild(),
                dag.dag().childrenByParent(),
                filter,
                holeAggKey,
                dag.nameByKey());
        stagingService.clearAggRowsByMonf(monf.iilmKey());
        stagingService.createAggRowsBatch(b1s.rows());
        final Integer excelRow = target.iilmarExcelRow();
        final Integer expectStc = newStc;
        log.info(() -> "setAggRowStc monf=" + monf.iilmKey()
                + " excelRow=" + excelRow
                + " stc=" + expectStc
                + " source=" + source
                + " reset=" + resetToAuto);
        return stagingService.listAggRowsByMonf(monf.iilmKey()).stream()
                .filter(r -> r.iilmarExcelRow() == excelRow)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "AggRow excelRow=" + excelRow + " не найден после persist"));
    }

    /**
     * Сохраняет MANUAL при повторном «Распознать cost» (тот же excelRow).
     *
     * <p>MANUAL с {@code stcKey} вне текущего фильтра PART отбрасывается — штамп за
     * пределами профиля бессмысленен для ∪ / write.
     */
    private static MonfAggCostStamp.AggResult overlayManualOverrides(
            MonfAggCostStamp.AggResult autoResult,
            List<ImpIpgLoadMonfAggRow> previous,
            MonfStcFilterProfile filter) {
        Objects.requireNonNull(filter, "filter");
        if (previous == null || previous.isEmpty()) {
            return withFilterWarns(autoResult, filter);
        }
        Map<Integer, ImpIpgLoadMonfAggRow> manualByExcel = new HashMap<>();
        for (ImpIpgLoadMonfAggRow row : previous) {
            if (row.iilmarExcelRow() < 0) {
                continue;
            }
            if (ImpIpgLoadMonfAggRowInsert.STC_MANUAL.equalsIgnoreCase(
                    nullToAuto(row.iilmarStcSource()))
                    && row.iilmarStcKey() != null) {
                manualByExcel.put(row.iilmarExcelRow(), row);
            }
        }
        if (manualByExcel.isEmpty()) {
            return withFilterWarns(autoResult, filter);
        }
        List<ImpIpgLoadMonfAggRowInsert> out = new ArrayList<>(autoResult.rows().size());
        int stamped = 0;
        int skipped = autoResult.skippedFilter();
        int ambiguous = autoResult.ambiguousCount();
        List<String> dropped = new ArrayList<>();
        for (ImpIpgLoadMonfAggRowInsert row : autoResult.rows()) {
            ImpIpgLoadMonfAggRow prev = manualByExcel.get(row.excelRow());
            if (prev == null) {
                out.add(row);
                if (row.stcKey() != null) {
                    stamped++;
                }
                continue;
            }
            Integer manKey = prev.iilmarStcKey();
            if (manKey != null && !filter.allowsPart(manKey)) {
                // вне профиля — оставляем AUTO (часто FILTERED)
                out.add(row);
                if (row.stcKey() != null) {
                    stamped++;
                }
                dropped.add("ручной stc=" + manKey + " excelRow=" + row.excelRow()
                        + " вне фильтра — не перенесён");
                continue;
            }
            Integer autoKey = row.stcKey() != null ? row.stcKey() : prev.iilmarStcAutoKey();
            out.add(row.withStamp(
                    manKey,
                    MonfAggCostStamp.NAME_OK,
                    MonfAggCostStamp.GRID_PENDING,
                    ImpIpgLoadMonfAggRowInsert.STC_MANUAL,
                    autoKey));
            stamped++;
        }
        Set<Integer> found = new HashSet<>();
        for (ImpIpgLoadMonfAggRowInsert row : out) {
            if (row.stcKey() != null) {
                found.add(row.stcKey());
            }
        }
        List<String> warns = new ArrayList<>(MonfAggCostStamp.missingFilterKeyWarns(filter, found));
        warns.addAll(dropped);
        return new MonfAggCostStamp.AggResult(
                List.copyOf(out),
                stamped,
                skipped,
                ambiguous,
                List.copyOf(warns),
                autoResult.problemLines());
    }

    /**
     * Пересчёт WARN профиля по фактическим stamped ключам.
     */
    private static MonfAggCostStamp.AggResult withFilterWarns(
            MonfAggCostStamp.AggResult result, MonfStcFilterProfile filter) {
        Set<Integer> found = new HashSet<>();
        for (ImpIpgLoadMonfAggRowInsert row : result.rows()) {
            if (row.stcKey() != null) {
                found.add(row.stcKey());
            }
        }
        return new MonfAggCostStamp.AggResult(
                result.rows(),
                result.stampedCount(),
                result.skippedFilter(),
                result.ambiguousCount(),
                MonfAggCostStamp.missingFilterKeyWarns(filter, found),
                result.problemLines());
    }

    /**
     * Снимает штампы вне PART-фильтра (reuse AggRow / смена профиля).
     */
    private static MonfAggCostStamp.AggResult enforceFilterOnStamps(
            MonfAggCostStamp.AggResult result, MonfStcFilterProfile filter) {
        Objects.requireNonNull(filter, "filter");
        if (filter.loadAll()) {
            return withFilterWarns(result, filter);
        }
        List<ImpIpgLoadMonfAggRowInsert> out = new ArrayList<>(result.rows().size());
        int stamped = 0;
        int skipped = 0;
        int ambiguous = result.ambiguousCount();
        for (ImpIpgLoadMonfAggRowInsert row : result.rows()) {
            Integer key = row.stcKey();
            if (key != null && !filter.allowsPart(key)) {
                skipped++;
                out.add(row.withStamp(
                        null,
                        MonfAggCostStamp.NAME_FILTERED,
                        MonfAggCostStamp.GRID_PENDING,
                        ImpIpgLoadMonfAggRowInsert.STC_AUTO,
                        row.stcAutoKey()));
                continue;
            }
            out.add(row);
            if (key != null) {
                stamped++;
            }
            if (MonfAggCostStamp.NAME_FILTERED.equals(row.nameStatus())) {
                skipped++;
            }
        }
        Set<Integer> found = new HashSet<>();
        for (ImpIpgLoadMonfAggRowInsert row : out) {
            if (row.stcKey() != null) {
                found.add(row.stcKey());
            }
        }
        return new MonfAggCostStamp.AggResult(
                List.copyOf(out),
                stamped,
                skipped,
                ambiguous,
                MonfAggCostStamp.missingFilterKeyWarns(filter, found),
                result.problemLines());
    }

    private static ImpIpgLoadMonfAggRowInsert toInsert(ImpIpgLoadMonfAggRow row) {
        return new ImpIpgLoadMonfAggRowInsert(
                row.iilmarMonf(),
                row.iilmarAgg(),
                row.iilmarExcelRow(),
                row.iilmarName(),
                row.iilmarCode(),
                row.iilmarLimYear(),
                row.iilmarStcKey(),
                row.iilmarNameStatus(),
                row.iilmarGridStatus(),
                nullToAuto(row.iilmarStcSource()),
                row.iilmarStcAutoKey(),
                row.months(),
                row.iilmarRole());
    }

    private static String nullToAuto(String source) {
        return source == null || source.isBlank()
                ? ImpIpgLoadMonfAggRowInsert.STC_AUTO
                : source;
    }

    /**
     * L2 «Итоги агента»: внутренняя сверка блока по staging AggRow (§6.11.9.2).
     *
     * <p>Excel не читается. Автоfix сумм итогов запрещён: Q пишется в «Ход», A/S — отказ.
     *
     * @return результат сверки; при отказе в {@code problems} добавляется строка
     */
    private MonfAgentTotalsCheck.Result appendAgentTotalsHod(
            ImpIpgLoadMonf monf,
            MonfStcFilterProfile filter,
            List<String> problems,
            ImpIpgLoadLogContext logCtx) {
        List<ImpIpgLoadMonfAggRowInsert> rows = new ArrayList<>();
        for (ImpIpgLoadMonfAggRow row : stagingService.listAggRowsByMonf(monf.iilmKey())) {
            rows.add(toInsert(row));
        }
        CostDagBundle dag = loadCostDagBundle();
        Map<Integer, String> names = new LinkedHashMap<>(dag.nameByKey());
        for (ImpIpgLoadMonfAggRowInsert row : rows) {
            if (row.stcKey() != null && row.name() != null && !row.name().isBlank()) {
                names.put(row.stcKey(), row.name().trim());
            }
        }
        MonfAgentTotalsCheck.Result result = MonfAgentTotalsCheck.check(rows, filter, names);
        String span = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, MonfAgentTotalsHodLog.TITLE);
        String filterLabel = MonfAggBlocksLog.formatFilterLabel(filter);
        for (String line : MonfAgentTotalsHodLog.summaryLines(result, filterLabel)) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
        }
        var detailLevel = result.refused() ? WARNING : INFO;
        for (String line : MonfGhpHodLog.takeDetails(
                MonfAgentTotalsHodLog.quantumLines(result), MonfGhpHodLog.DEFAULT_DETAIL_TOP)) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
        }
        for (String line : MonfGhpHodLog.takeDetails(
                MonfAgentTotalsHodLog.refuseLines(result), MonfGhpHodLog.DEFAULT_DETAIL_TOP)) {
            logCtx.append(detailLevel, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
        }
        String problem = MonfAgentTotalsHodLog.problemLine(result, logCtx.spanNumber(span));
        if (problem != null) {
            addProblem(problems, problem);
        }
        logCtx.endSpan(span, result.refused() ? WARNING : SUCCESS, PROGPREP, PROGPREP_END,
                MonfAgentTotalsHodLog.closing(result));
        log.info(() -> "agentTotals monf=" + monf.iilmKey()
                + " refused=" + result.refused()
                + " q=" + result.qCount()
                + " a=" + result.aCount()
                + " s=" + result.sCount());
        return result;
    }


    private CostDagBundle loadCostDagBundle() {
        int netKey = costNetLookup.resolveKey();
        List<StIpgTreeNode> tree = structureService.getTree(netKey, null);
        Map<Integer, Integer> parentByChild = new HashMap<>();
        Map<Integer, String> nameByKey = new HashMap<>();
        for (StIpgTreeNode node : tree) {
            if (node.childKey() == null) {
                continue;
            }
            parentByChild.put(node.childKey(), node.parentKey());
            if (node.name() != null && !node.name().isBlank()) {
                nameByKey.put(node.childKey(), node.name().trim());
            }
        }
        return new CostDagBundle(MonfAggCostStructureCheck.indexDag(parentByChild), Map.copyOf(nameByKey));
    }

    private record CostDagBundle(
            MonfAggCostStructureCheck.DagIndex dag,
            Map<Integer, String> nameByKey) {
    }

    private MonfAggCostStructureCheck.DagIndex loadCostDagIndex() {
        return loadCostDagBundle().dag();
    }

    private record AggRefreshResult(
            MonfAggCostStamp.AggResult b1,
            MonfAggCostStructureCheck.Result b1s,
            boolean reused) {
    }

    private void requireFilterWithinAgg(
            ImpIpgLoadMonf monf,
            List<ImpIpgLoadMonfAgg> aggWindows,
            CostPool costPool,
            MonfStcFilterProfile filter) {
        if (filter.mode() == MonfStcFilterProfile.Mode.ALL || filter.loadAll()) {
            return;
        }
        MonfAggComposition composition = composeAgg(monf, aggWindows, costPool);
        MonfAggFilterGate.requireWithin(filter, composition.stcKeys());
    }

    /**
     * Имена окон AGG → ключи каталога без отсечения фильтром.
     */
    private MonfAggComposition composeAgg(
            ImpIpgLoadMonf monf,
            List<ImpIpgLoadMonfAgg> aggWindows,
            CostPool costPool) {
        Path path = resolveMonfExcelPath(monf);
        String limColumn = monf.iilmLimColumn();
        if (limColumn == null || limColumn.isBlank()) {
            limColumn = "лимит";
        }
        List<int[]> windows = new ArrayList<>(aggWindows.size());
        for (ImpIpgLoadMonfAgg agg : aggWindows) {
            windows.add(new int[] {agg.iilmaStart(), agg.iilmaEnd(), agg.iilmaKey()});
        }
        int sumFirstCompose = monf.iilmSumFirst() != null ? monf.iilmSumFirst() : 1;
        List<AggExtractLine> extracted = parser.extractAggCostWindows(
                path,
                monf.iilmSheet(),
                limColumn,
                monf.iilmCodeColumn(),
                monf.iilmNameColumn(),
                monf.iilmQuarter(),
                sumFirstCompose,
                windows);
        List<MonfAggCostStamp.AggDraft> drafts = new ArrayList<>(extracted.size());
        for (AggExtractLine line : extracted) {
            drafts.add(new MonfAggCostStamp.AggDraft(
                    monf.iilmKey(),
                    line.aggKey(),
                    line.excelRow(),
                    line.name(),
                    line.code(),
                    line.limYear(),
                    line.months(),
                    line.role()));
        }
        MonfAggCostStamp.AggResult stamped = MonfAggCostStamp.stampAggRows(
                drafts,
                costPool.nameToKey(),
                costPool.ambiguousNames(),
                MonfStcFilterProfile.all());
        Set<Integer> keys = new LinkedHashSet<>();
        List<String> unmatched = new ArrayList<>();
        List<String> ambiguous = new ArrayList<>();
        for (ImpIpgLoadMonfAggRowInsert row : stamped.rows()) {
            if (row.stcKey() != null) {
                keys.add(row.stcKey());
                continue;
            }
            String name = row.name() == null ? "" : row.name().trim();
            if (name.isEmpty()) {
                continue;
            }
            if (MonfAggCostStamp.NAME_AMBIGUOUS.equals(row.nameStatus())) {
                if (!ambiguous.contains(name)) {
                    ambiguous.add(name);
                }
            } else if (MonfAggCostStamp.NAME_NONE.equals(row.nameStatus())
                    && !unmatched.contains(name)) {
                unmatched.add(name);
            }
        }
        List<Integer> sorted = new ArrayList<>(keys);
        sorted.sort(Integer::compareTo);
        log.info(() -> "aggComposition monf=" + monf.iilmKey()
                + " keys=" + sorted.size()
                + " unmatched=" + unmatched.size()
                + " ambiguous=" + ambiguous.size());
        return new MonfAggComposition(
                monf.iilmKey(),
                Set.copyOf(keys),
                List.copyOf(sorted),
                List.copyOf(unmatched),
                List.copyOf(ambiguous));
    }

    /**
     * Состав агрегации файла без фильтра.
     *
     * @param stcKeys        уникальные ключи
     * @param stcKeysSorted  те же ключи по возрастанию
     * @param unmatchedNames имена без статьи
     * @param ambiguousNames неоднозначные имена
     */
    public record MonfAggComposition(
            int monfKey,
            Set<Integer> stcKeys,
            List<Integer> stcKeysSorted,
            List<String> unmatchedNames,
            List<String> ambiguousNames) {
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
        Set<Integer> holeKeysPresent = new HashSet<>();
        for (ImpIpgMonfAggCostReviewRow row : out) {
            if (MonfAggCostStamp.GRID_HOLE.equals(row.gridStatus()) && row.stcKey() != null) {
                holeKeysPresent.add(row.stcKey());
            }
        }
        for (String warn : warnLines) {
            Integer key = parseWarnFilterKey(warn);
            if (key == null || holeKeysPresent.contains(key)) {
                continue;
            }
            out.add(new ImpIpgMonfAggCostReviewRow(
                    null,
                    "filter stcKey=" + key,
                    key,
                    null,
                    MonfAggCostStamp.NAME_WARN_FILTER,
                    MonfAggCostStamp.GRID_HOLE,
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
    private List<ImpIpgLoadMonfSh> ensureSchemes(int monfKey) {
        List<ImpIpgLoadMonfSh> schemes = stagingService.listShByMonf(monfKey);
        if (!schemes.isEmpty()) {
            return schemes;
        }
        throw new DaoException(
                "Нет окон схем (impIpgLoadMonfSh). Задайте окна и выполните «Разобрать»");
    }

    /**
     * Окна агрегации по структуре затрат обязательны ≥1 (§6.6.9.4); auto-границы запрещены.
     * Детали для «Ход» пишет {@link MonfGateHodLog}.
     */
    private List<ImpIpgLoadMonfAgg> ensureAggWindows(int monfKey) {
        List<ImpIpgLoadMonfAgg> aggs = stagingService.listAggByMonf(monfKey);
        if (aggs.isEmpty()) {
            throw new DaoException(
                    "Нет окон агрегации (impIpgLoadMonfAgg). Задайте ≥1 окно на вкладке "
                            + "«Статьи cost» / AGG");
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
            if (hit.name() != null
                    && costPool.names().contains(MonfCostNamedRoleFix.normalizeName(hit.name()))) {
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

    /**
     * Штампы B→C (whitelist ∪ + cstAgPn). D вынесен после E/G′ (§6.6.9.13.0.1).
     *
     * @return штампы + строки в памяти (без повторного SELECT)
     */
    private StampThroughCResult stampRowsThroughC(
            ImpIpgLoadMonf monf,
            List<ImpIpgLoadMonfRow> rows,
            CostPool costPool,
            List<ImpIpgLoadMonfAgg> aggWindows,
            MonfStcFilterProfile filter,
            List<String> problems,
            ImpIpgLoadLogContext logCtx) {
        int stc = 0;
        int cst = 0;

        AggRefreshResult refresh = refreshAndStampAggRows(monf, aggWindows, costPool, filter, false);
        MonfAggCostStamp.AggResult b1 = refresh.b1();
        MonfAggCostStructureCheck.Result b1s = refresh.b1s();
        MonfAggCostLogStats stats = MonfAggCostLogStats.from(b1s.rows());
        stc = b1.stampedCount();
        for (String warn : b1.warnLines()) {
            addProblem(problems, warn);
        }
        for (String problem : b1.problemLines()) {
            addProblem(problems, problem);
        }
        if (!b1s.compatible()) {
            CostDagBundle problemDag = loadCostDagBundle();
            for (String line : b1s.logLines()) {
                addProblem(problems, MonfAggBlocksLog.humanizeStructureLine(
                        line, problemDag.nameByKey()));
            }
        }
        if (stats.inAgg() > 0 && stc == 0) {
            addProblem(problems,
                    "0 штампов stcKey при " + stats.inAgg()
                            + " AggRow — итерация «Распознать cost» / синонимы / filter");
        }

        CostDagBundle dag = loadCostDagBundle();
        MonfAggBlocksLog.UnionStats union = MonfAggBlocksLog.append(
                logCtx,
                new MonfAggBlocksLog.Input(
                        aggWindows,
                        b1s.rows(),
                        dag.nameByKey(),
                        schemeNameByKey(),
                        MonfAggBlocksLog.formatFilterLabel(filter),
                        filter.effectivePartWhitelist(),
                        refresh.reused(),
                        b1.skippedFilter(),
                        b1.ambiguousCount(),
                        b1.warnLines(),
                        b1s.logLines(),
                        b1s.compatible()));

        // Статьи структуры затрат + коды строек (§6.6.9.11 / читаемость §6.10.6.8); D — после G′
        String stampsSpan = logCtx.beginSpan(
                INFO, PROGPREP, PROGPREP_START, MonfB2HodLog.PARENT_TITLE);
        String b2Span = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, MonfB2HodLog.TITLE);
        List<ImpIpgLoadMonfRow> cleared = new ArrayList<>(rows.size());
        for (ImpIpgLoadMonfRow row : rows) {
            cleared.add(MonfAggCostStamp.clearCostStamp(row));
        }
        // Ложные ROOT с именами ∈ cost-пула → PENDING (до B2 / D)
        MonfCostNamedRoleFix.Result demoted = MonfCostNamedRoleFix.demoteCostNamedRoots(
                cleared, costPool.names());
        if (demoted.demotedRoots() > 0) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "B2′ demote cost-named ROOT → PENDING = " + demoted.demotedRoots());
        }
        Set<Integer> whitelistKeys = new HashSet<>(union.unionKeys());
        Map<String, Integer> stampedNames = new HashMap<>();
        for (ImpIpgLoadMonfAggRowInsert aggRow : b1s.rows()) {
            if (aggRow.stcKey() == null || aggRow.excelRow() < 0) {
                continue;
            }
            if (aggRow.name() != null && !aggRow.name().isBlank()) {
                stampedNames.put(aggRow.name().trim(), aggRow.stcKey());
            }
        }
        Map<String, Integer> nameMap = MonfAggCostWhitelistTransfer.buildNameMap(
                stampedNames, costPool.nameToKey(), whitelistKeys);
        MonfAggCostWhitelistTransfer.Result b2 = MonfAggCostWhitelistTransfer.transfer(
                demoted.rows(), whitelistKeys, nameMap);
        // Пул ∉ TRIPLET → COST_FILTERED (не PENDING → D→ROOT)
        MonfCostNamedRoleFix.Result filtered = MonfCostNamedRoleFix.markFilteredOutsideWhitelist(
                b2.rows(),
                costPool.nameToKey(),
                whitelistKeys,
                costPool.ambiguousNames());
        if (filtered.markedFiltered() > 0) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "B2′ COST_FILTERED вне whitelist = " + filtered.markedFiltered());
        }
        Map<Integer, ImpIpgLoadMonfRow> baseline = indexByKey(rows);
        List<ImpIpgLoadMonfRow> afterB = filtered.rows();
        MonfB2HodLog.Summary b2Hod = MonfB2HodLog.summarize(
                afterB,
                whitelistKeys,
                nameMap.size(),
                dag.nameByKey(),
                monfShDisplayNames(monf.iilmKey()),
                MonfB2HodLog.DEFAULT_TOP);
        for (String line : b2Hod.lines()) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
        }
        logCtx.endSpan(b2Span, SUCCESS, PROGPREP, PROGPREP_END,
                MonfB2HodLog.closing(b2Hod, whitelistKeys.size()));

        // Привязка кодов строек (IN без N+1)
        String cSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, MonfCdHodLog.C_TITLE);
        Set<String> codes = new HashSet<>();
        for (ImpIpgLoadMonfRow row : afterB) {
            String code = row.iilmrCode();
            if (code != null && !code.isBlank()) {
                codes.add(code.trim());
            }
        }
        Map<String, Integer> codeCache = cstAgPnDao.findKeysByCodesExact(codes);
        List<ImpIpgLoadMonfRow> afterC = new ArrayList<>(afterB.size());
        Map<String, Integer> cMissingByCode = new LinkedHashMap<>();
        int cMissingRows = 0;
        for (ImpIpgLoadMonfRow row : afterB) {
            ImpIpgLoadMonfRow stamped = row;
            String code = row.iilmrCode();
            if (code != null && !code.isBlank()) {
                String trimmed = code.trim();
                Integer cstKey = codeCache.get(trimmed);
                if (cstKey != null) {
                    stamped = withCst(row, cstKey);
                    cst++;
                } else if ("ROOT".equals(row.iilmrRole()) || "COST".equals(row.iilmrRole())) {
                    cMissingRows++;
                    cMissingByCode.merge(trimmed, 1, Integer::sum);
                }
            }
            afterC.add(stamped);
        }
        for (String line : MonfCdHodLog.cSummaryLines(
                codes.size(),
                codeCache.size(),
                cst,
                cMissingRows,
                cMissingByCode,
                MonfCdHodLog.DEFAULT_TOP)) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
        }
        String cProblem = MonfCdHodLog.cProblemLine(cMissingRows);
        if (cProblem != null) {
            addProblem(problems, cProblem);
        }
        logCtx.endSpan(cSpan, SUCCESS, PROGPREP, PROGPREP_END,
                MonfCdHodLog.cClosing(codes.size(), codeCache.size(), cst, cMissingRows));

        persistChangedStampFields(afterC, baseline);
        logCtx.endSpan(stampsSpan, SUCCESS, PROGPREP, PROGPREP_END,
                MonfB2HodLog.parentClosing(b2Hod.costCount(), codes.size(), codeCache.size()));
        return new StampThroughCResult(stc, cst, afterC);
    }

    /**
     * Привязка пунктов ИП для ROOT-носителей после G′ (§6.6.9.13.0.1).
     * Доноры {@code merged_into} пропускаются.
     * В «Ход» — сводка очереди сверки, без простыни строк (§6.6.9.13.4 / §6.10.9.3).
     * Span привязки остаётся открытым: вызывающий дописывает пункт ИП на статьи блока.
     *
     * <p>§6.11.7: матч {@code (код, схема окна)}; перед привязкой —
     * {@link MonfSchemeSplitEnsure} (create недостающих sh + Sm ∝ lim).
     *
     * @return span привязки, число привязок и строки после шага (в памяти)
     */
    private IpgStampResult stampIpgPn(
            int monfKey,
            int ipgKey,
            List<ImpIpgLoadMonfRow> rows,
            CostPool costPool,
            List<String> problems,
            ImpIpgLoadLogContext logCtx) {
        String dSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, MonfCdHodLog.BIND_TITLE);
        List<IpgPn> points = leavesService.listPns(ipgKey);
        Map<String, List<IpgPn>> byCode = MonfIpgPnMatcher.indexByCode(points);
        Map<Integer, Integer> monfShToScheme = new HashMap<>();
        for (ImpIpgLoadMonfSh sh : stagingService.listShByMonf(monfKey)) {
            monfShToScheme.put(sh.iilmsKey(), sh.iilmsScheme());
        }
        Map<Integer, String> schemeNames = schemeNameByKey();
        Map<Integer, String> monfShNames = monfShDisplayNames(monfKey);

        List<MonfSchemeSplitEnsure.RootWindow> rootWindows = new ArrayList<>();
        for (ImpIpgLoadMonfRow row : rows) {
            if (!isRootStampCandidate(row, costPool)) {
                continue;
            }
            Integer scheme = monfShToScheme.get(row.iilmrSh());
            rootWindows.add(new MonfSchemeSplitEnsure.RootWindow(
                    row.iilmrCode().trim(),
                    row.iilmrCstAgPn(),
                    scheme,
                    row.iilmrLimYear()));
        }
        MonfSchemeSplitEnsure.Result split = MonfSchemeSplitEnsure.ensure(
                ipgKey, rootWindows, monfShToScheme, byCode, leavesService);
        boolean splitTouched = split.created() > 0 || split.updated() > 0;
        if (splitTouched) {
            // Перечитать имена схем / код после create
            points = leavesService.listPns(ipgKey);
            byCode = MonfIpgPnMatcher.indexByCode(points);
        }

        int ipg = 0;
        int candidates = 0;
        Map<Integer, ImpIpgLoadMonfRow> baseline = indexByKey(rows);
        List<ImpIpgLoadMonfRow> afterD = new ArrayList<>(rows.size());
        List<MonfCdHodLog.BindMiss> misses = new ArrayList<>();
        for (ImpIpgLoadMonfRow row : rows) {
            ImpIpgLoadMonfRow stamped = row;
            if (isRootStampCandidate(row, costPool)) {
                candidates++;
                String code = row.iilmrCode().trim();
                Integer scheme = monfShToScheme.get(row.iilmrSh());
                MonfIpgPnMatcher.Attempt attempt = MonfIpgPnMatcher.attempt(
                        code, scheme, row.iilmrLimYear(), byCode);
                if (attempt.matched()) {
                    stamped = withIpg(row, attempt.match().pn().ipgpKey(), "ROOT");
                    ipg++;
                } else {
                    // δ≠0 / miss: снять привязку, иначе очередь сверки не увидит unbound
                    stamped = clearIpg(row, "ROOT");
                    String schemeName = monfShNames.get(row.iilmrSh());
                    if (schemeName == null && scheme != null) {
                        schemeName = schemeNames.get(scheme);
                    }
                    misses.add(new MonfCdHodLog.BindMiss(
                            code,
                            schemeName,
                            row.iilmrExcelRow(),
                            row.iilmrLimYear(),
                            attempt.miss()));
                }
            }
            afterD.add(stamped);
        }
        persistChangedStampFields(afterD, baseline);

        MonfPassportBaskets.Result baskets = MonfPassportBaskets.build(
                monfKey, ipgKey, afterD, points, monfShToScheme, schemeNames);
        int queue = baskets.basket2Count();
        if (splitTouched) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    ImpIpgLoadLogContext.esc(MonfCdHodLog.schemeSplitHeader(
                            split.codesTouched(), split.created(), split.updated())));
            for (String line : split.logLines()) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                        ImpIpgLoadLogContext.esc(
                                MonfCdHodLog.schemeSplitOperatorLine(line, schemeNames)));
            }
        }
        var lineLevel = (queue > 0 || !misses.isEmpty()) ? WARNING : INFO;
        for (String line : MonfCdHodLog.bindBodyLines(
                candidates, ipg, baskets, misses, MonfCdHodLog.DEFAULT_TOP)) {
            logCtx.append(lineLevel, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
        }
        String basket2Problem = MonfPassportBasketLog.basket2ProblemLine(queue);
        if (basket2Problem != null) {
            addProblem(problems, basket2Problem);
        }
        return new IpgStampResult(dSpan, ipg, candidates, queue, afterD);
    }

    /**
     * Строки вне сверки с ИП после PART (§6.10.9.3.2b): фильтр, PENDING, SKIP,
     * неоднозначное имя; не путать с очередью сверки.
     *
     * @return число orphans (ROOT без ipgPn)
     */
    private int appendBasket4Hod(
            int monfKey,
            int ipgKey,
            List<ImpIpgLoadMonfRow> rows,
            List<String> problems,
            ImpIpgLoadLogContext logCtx) {
        String fSpan = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START,
                MonfFHodLog.TITLE);
        Map<Integer, Integer> monfShToScheme = new HashMap<>();
        for (ImpIpgLoadMonfSh sh : stagingService.listShByMonf(monfKey)) {
            monfShToScheme.put(sh.iilmsKey(), sh.iilmsScheme());
        }
        Map<Integer, String> schemeNames = schemeNameByKey();
        MonfPassportBaskets.Result baskets = MonfPassportBaskets.build(
                monfKey, ipgKey, rows, leavesService.listPns(ipgKey),
                monfShToScheme, schemeNames);
        MonfFHodLog.Summary fHod = MonfFHodLog.summarize(
                rows, baskets, monfShToScheme, schemeNames, MonfFHodLog.DEFAULT_TOP);
        for (String line : fHod.lines()) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS, ImpIpgLoadLogContext.esc(line));
        }
        if (fHod.ambiguousCount() > 0) {
            addProblem(problems, "Имя статьи неоднозначно: " + fHod.ambiguousCount()
                    + " · «Статьи cost» → «Обзор»");
        }
        if (fHod.pendingCount() > 0) {
            addProblem(problems, "Не распознано: " + fHod.pendingCount()
                    + " · «Сверка с ИП» → «Вне сверки»");
        }
        logCtx.endSpan(fSpan, fHod.needsAttention() ? WARNING : SUCCESS,
                PROGPREP, PROGPREP_END, MonfFHodLog.closing(fHod));
        return fHod.orphanRootCount();
    }

    /**
     * Имена схем ИП ({@code ipgsKey → ipgsNm}) для подписей AGG-окон в «Ход».
     */
    private Map<Integer, String> schemeNameByKey() {
        Map<Integer, String> map = new HashMap<>();
        for (IpgSh sh : leavesService.listSh()) {
            if (sh != null && sh.ipgsNm() != null && !sh.ipgsNm().isBlank()) {
                map.put(sh.ipgsKey(), sh.ipgsNm().trim());
            }
        }
        return map;
    }

    /**
     * Подписи окон Monf для {@code iilmrSh} ({@code iilmsKey → ipgsNm}).
     */
    private Map<Integer, String> monfShDisplayNames(int monfKey) {
        Map<Integer, String> schemeNames = schemeNameByKey();
        Map<Integer, String> out = new HashMap<>();
        for (ImpIpgLoadMonfSh sh : stagingService.listShByMonf(monfKey)) {
            String nm = schemeNames.get(sh.iilmsScheme());
            if (nm == null || nm.isBlank()) {
                nm = "схема #" + sh.iilmsScheme();
            }
            out.put(sh.iilmsKey(), nm.trim());
        }
        return out;
    }

    /**
     * E — филиал → {@code ogKey}. Persist stamps-only; строки возвращаются в памяти.
     */
    private OgResult stampOg(
            ImpIpgLoadMonf monf,
            List<ImpIpgLoadMonfRow> rows,
            Map<Integer, String> branchByRow,
            List<String> problems) {
        if (branchByRow.isEmpty()) {
            return new OgResult(0, 0, rows, MonfEHodLog.skipNoLabels());
        }
        if (monf.iilmUtPl() == null) {
            addProblem(problems, "Филиалы: нет utPl на Monf — алиасы зоны агента недоступны");
            return new OgResult(0, 0, rows, MonfEHodLog.skipNoUtPl(branchByRow.size()));
        }
        IpgUtPl plan = utPlDao.findUtPlByKey(monf.iilmUtPl())
                .orElseThrow(() -> new DaoException("ipgUtPl не найден: " + monf.iilmUtPl()));
        int agKey = plan.iuplAg();
        List<IpgLdMOgAlias> aliases = aliasService.listByAg(agKey);
        Map<String, Integer> aliasToOg = new HashMap<>();
        for (IpgLdMOgAlias alias : aliases) {
            aliasToOg.put(alias.ildaAlias(), alias.ildaOg());
        }
        int stamped = 0;
        int unresolved = 0;
        List<ImpIpgLoadMonfRow> dirty = new ArrayList<>();
        Map<Integer, ImpIpgLoadMonfRow> byKey = new HashMap<>(Math.max(16, rows.size() * 2));
        for (ImpIpgLoadMonfRow row : rows) {
            byKey.put(row.iilmrKey(), row);
        }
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
                addProblem(problems, "Филиал row " + row.iilmrExcelRow() + " «" + trimmed
                        + "»: нет алиаса в зоне агента #" + agKey);
                continue;
            }
            ImpIpgLoadMonfRow stampedRow = withOg(row, ogKey);
            dirty.add(stampedRow);
            byKey.put(row.iilmrKey(), stampedRow);
            stamped++;
        }
        persistRowsBatchStamps(dirty);
        List<ImpIpgLoadMonfRow> afterE = new ArrayList<>(rows.size());
        for (ImpIpgLoadMonfRow row : rows) {
            afterE.add(byKey.get(row.iilmrKey()));
        }
        return new OgResult(
                stamped,
                unresolved,
                afterE,
                MonfEHodLog.summaryLines(
                        aliasToOg.size(), branchByRow.size(), stamped, unresolved, agKey));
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

    /**
     * Режим JDBC UPDATE для dirty-строк ProgPrep (узкий SQL поверх VPN).
     */
    private enum PersistMode {
        /** cstAgPn / stcKey / ipgPn / ogKey / role */
        STAMPS,
        /** штампы + mergedInto + блоки + note (без сумм) */
        META,
        /** полный набор полей включая суммы */
        FULL
    }

    /**
     * Пакетный persist staging — полный UPDATE (суммы).
     */
    private void persistRowsBatch(List<ImpIpgLoadMonfRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        stagingService.updateRowsBatch(rows);
    }

    /**
     * Пакетный persist только штампов.
     */
    private void persistRowsBatchStamps(List<ImpIpgLoadMonfRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        stagingService.updateRowsBatchStamps(rows);
    }

    /**
     * Пакетный persist метаданных без сумм.
     */
    private void persistRowsBatchMeta(List<ImpIpgLoadMonfRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        stagingService.updateRowsBatchMeta(rows);
    }

    /**
     * Persist только строк, у которых изменились штампы относительно baseline.
     */
    private void persistChangedStampFields(
            List<ImpIpgLoadMonfRow> rows,
            Map<Integer, ImpIpgLoadMonfRow> baseline) {
        persistChangedRows(rows, baseline, PersistMode.STAMPS);
    }

    /**
     * Persist только изменённых строк (режим UPDATE по фазе).
     *
     * @return число записанных
     */
    private int persistChangedRows(
            List<ImpIpgLoadMonfRow> rows,
            Map<Integer, ImpIpgLoadMonfRow> baseline,
            PersistMode mode) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        List<ImpIpgLoadMonfRow> dirty = new ArrayList<>();
        for (ImpIpgLoadMonfRow row : rows) {
            ImpIpgLoadMonfRow orig = baseline.get(row.iilmrKey());
            boolean same = orig != null && switch (mode) {
                case STAMPS -> stampFieldsEqual(row, orig);
                case META -> metaFieldsEqual(row, orig);
                case FULL -> stagingContentEqual(row, orig);
            };
            if (!same) {
                dirty.add(row);
            }
        }
        switch (mode) {
            case STAMPS -> persistRowsBatchStamps(dirty);
            case META -> persistRowsBatchMeta(dirty);
            case FULL -> persistRowsBatch(dirty);
        }
        return dirty.size();
    }

    /**
     * Уникальные коды строек в таблице (для closing L1).
     */
    private static int uniqueSiteCodes(List<ImpIpgLoadMonfRow> rows) {
        Set<String> codes = new HashSet<>();
        if (rows != null) {
            for (ImpIpgLoadMonfRow row : rows) {
                if (row != null && row.iilmrCode() != null && !row.iilmrCode().isBlank()) {
                    codes.add(row.iilmrCode().trim());
                }
            }
        }
        return codes.size();
    }

    private static Map<Integer, ImpIpgLoadMonfRow> indexByKey(List<ImpIpgLoadMonfRow> rows) {
        Map<Integer, ImpIpgLoadMonfRow> map = new HashMap<>(Math.max(16, rows.size() * 2));
        for (ImpIpgLoadMonfRow row : rows) {
            map.put(row.iilmrKey(), row);
        }
        return map;
    }

    private static boolean stampFieldsEqual(ImpIpgLoadMonfRow a, ImpIpgLoadMonfRow b) {
        return Objects.equals(a.iilmrStcKey(), b.iilmrStcKey())
                && Objects.equals(a.iilmrCstAgPn(), b.iilmrCstAgPn())
                && Objects.equals(a.iilmrIpgPn(), b.iilmrIpgPn())
                && Objects.equals(a.iilmrOgKey(), b.iilmrOgKey())
                && Objects.equals(a.iilmrRole(), b.iilmrRole());
    }

    /**
     * Поля {@code updateBatchMeta} (без сумм Excel).
     */
    private static boolean metaFieldsEqual(ImpIpgLoadMonfRow a, ImpIpgLoadMonfRow b) {
        return stampFieldsEqual(a, b)
                && Objects.equals(a.iilmrMergedInto(), b.iilmrMergedInto())
                && a.iilmrBlockHard() == b.iilmrBlockHard()
                && Objects.equals(a.iilmrBlockStart(), b.iilmrBlockStart())
                && Objects.equals(a.iilmrBlockEnd(), b.iilmrBlockEnd())
                && Objects.equals(a.iilmrNote(), b.iilmrNote());
    }

    /**
     * Сравнение полей, которые пишет {@code update}/{@code updateBatch} (без created).
     */
    private static boolean stagingContentEqual(ImpIpgLoadMonfRow a, ImpIpgLoadMonfRow b) {
        return a.iilmrSh() == b.iilmrSh()
                && a.iilmrExcelRow() == b.iilmrExcelRow()
                && Objects.equals(a.iilmrCode(), b.iilmrCode())
                && Objects.equals(a.iilmrName(), b.iilmrName())
                && decimalEqual(a.iilmrLimYear(), b.iilmrLimYear())
                && decimalEqual(a.iilmrQ1(), b.iilmrQ1())
                && decimalEqual(a.iilmrQ2(), b.iilmrQ2())
                && decimalEqual(a.iilmrQ3(), b.iilmrQ3())
                && decimalEqual(a.iilmrQ4(), b.iilmrQ4())
                && decimalEqual(a.iilmrM01(), b.iilmrM01())
                && decimalEqual(a.iilmrM02(), b.iilmrM02())
                && decimalEqual(a.iilmrM03(), b.iilmrM03())
                && decimalEqual(a.iilmrM04(), b.iilmrM04())
                && decimalEqual(a.iilmrM05(), b.iilmrM05())
                && decimalEqual(a.iilmrM06(), b.iilmrM06())
                && decimalEqual(a.iilmrM07(), b.iilmrM07())
                && decimalEqual(a.iilmrM08(), b.iilmrM08())
                && decimalEqual(a.iilmrM09(), b.iilmrM09())
                && decimalEqual(a.iilmrM10(), b.iilmrM10())
                && decimalEqual(a.iilmrM11(), b.iilmrM11())
                && decimalEqual(a.iilmrM12(), b.iilmrM12())
                && stampFieldsEqual(a, b)
                && Objects.equals(a.iilmrMergedInto(), b.iilmrMergedInto())
                && a.iilmrBlockHard() == b.iilmrBlockHard()
                && Objects.equals(a.iilmrBlockStart(), b.iilmrBlockStart())
                && Objects.equals(a.iilmrBlockEnd(), b.iilmrBlockEnd())
                && Objects.equals(a.iilmrNote(), b.iilmrNote());
    }

    /** BigDecimal: сравниваем значение, не scale ({@code 1.0} ≡ {@code 1.00}). */
    private static boolean decimalEqual(java.math.BigDecimal a, java.math.BigDecimal b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.compareTo(b) == 0;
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

    /**
     * Кандидат штампа D: ROOT-стройка (не COST / FILTERED / DETAIL / merged / cost-имя).
     */
    private static boolean isRootStampCandidate(ImpIpgLoadMonfRow row, CostPool costPool) {
        String role = row.iilmrRole();
        boolean costNamed = row.iilmrName() != null
                && costPool.names().contains(MonfCostNamedRoleFix.normalizeName(row.iilmrName()));
        return row.iilmrMergedInto() == null
                && row.iilmrStcKey() == null
                && row.iilmrCstAgPn() != null
                && row.iilmrCode() != null
                && !row.iilmrCode().isBlank()
                && !"COST".equals(role)
                && !MonfCostPartBinder.ROLE_COST_FILTERED.equals(role)
                && !"DETAIL".equals(role)
                && !"SKIP".equals(role)
                && !costNamed;
    }

    private static ImpIpgLoadMonfRow withIpg(ImpIpgLoadMonfRow row, int ipgPn, String role) {
        return withIpgNullable(row, ipgPn, role);
    }

    /**
     * Снять привязку {@code iilmrIpgPn} (промах D / δ≠0).
     */
    private static ImpIpgLoadMonfRow clearIpg(ImpIpgLoadMonfRow row, String role) {
        return withIpgNullable(row, null, role);
    }

    private static ImpIpgLoadMonfRow withIpgNullable(ImpIpgLoadMonfRow row, Integer ipgPn, String role) {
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
                String norm = MonfCostNamedRoleFix.normalizeName(name);
                if (norm.isEmpty()) {
                    continue;
                }
                names.add(norm);
                Integer prev = nameToKey.putIfAbsent(norm, key);
                if (prev != null && !prev.equals(key)) {
                    nameToKey.remove(norm);
                    ambiguous.add(norm);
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

    /**
     * Пустые/нулевые строки cost окон схем + подписи схем для карточки I-block.
     */
    private MonfBlockHodContext buildBlockHodContext(
            ImpIpgLoadMonf monf, List<ImpIpgLoadMonfSh> schemes, CostPool costPool) {
        Map<Integer, String> schemeBySh = new HashMap<>();
        Map<Integer, String> schemeNames = schemeNameByKey();
        List<int[]> windows = new ArrayList<>();
        for (ImpIpgLoadMonfSh sh : schemes) {
            String label = sh.iilmsNote();
            if (label == null || label.isBlank()) {
                label = schemeNames.get(sh.iilmsScheme());
            }
            if (label == null || label.isBlank()) {
                label = "схема #" + sh.iilmsScheme();
            }
            schemeBySh.put(sh.iilmsKey(), label.trim());
            windows.add(new int[] {sh.iilmsStart(), sh.iilmsEnd(), sh.iilmsKey()});
        }
        List<MonfSkippedCostRow> skipped = new ArrayList<>();
        Map<Integer, String> catalogNames = loadCatalogNames();
        try {
            Path path = resolveMonfExcelPath(monf);
            String limColumn = monf.iilmLimColumn();
            if (limColumn == null || limColumn.isBlank()) {
                limColumn = "лимит";
            }
            int sumFirstSkip = monf.iilmSumFirst() != null ? monf.iilmSumFirst() : 1;
            List<AggExtractLine> lines = parser.extractAggCostWindows(
                    path,
                    monf.iilmSheet(),
                    limColumn,
                    monf.iilmCodeColumn(),
                    monf.iilmNameColumn(),
                    monf.iilmQuarter(),
                    sumFirstSkip,
                    windows);
            for (AggExtractLine line : lines) {
                // На бланке 051 код стройки повторён на строках cost; опознание — по имени.
                boolean zero = line.limYear() == null
                        || line.limYear().compareTo(java.math.BigDecimal.ZERO) == 0;
                if (!zero || line.name() == null || line.name().isBlank()) {
                    continue;
                }
                String norm = MonfCostNamedRoleFix.normalizeName(line.name());
                if (costPool.ambiguousNames().contains(norm)) {
                    continue;
                }
                Integer stc = costPool.nameToKey().get(norm);
                if (stc == null) {
                    continue;
                }
                skipped.add(new MonfSkippedCostRow(line.excelRow(), stc, line.name().trim()));
                catalogNames.putIfAbsent(stc, line.name().trim());
            }
        } catch (RuntimeException exception) {
            log.log(Level.WARNING, "Не удалось прочитать пустые строки cost для карточки I-block", exception);
        }
        return new MonfBlockHodContext(skipped, schemeBySh, catalogNames);
    }

    /** Первое имя справочника на ключ статьи. */
    private Map<Integer, String> loadCatalogNames() {
        Map<Integer, String> out = new HashMap<>();
        String schema = schema();
        String sql = "SELECT iciKey, iciName FROM " + schema + ".ipgCostItsNmAll";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                int key = resultSet.getInt(1);
                String name = resultSet.getString(2);
                if (name == null || name.isBlank()) {
                    continue;
                }
                out.putIfAbsent(key, name.trim());
            }
        } catch (SQLException exception) {
            log.log(Level.WARNING, "Не удалось загрузить имена ipgCostItsNmAll", exception);
        }
        return out;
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

    /**
     * Результат B→C: счётчики + строки в памяти после persist stamps.
     */
    private record StampThroughCResult(int stc, int cst, List<ImpIpgLoadMonfRow> rows) {
    }

    /**
     * Результат привязки пунктов: число привязок, кандидатов, очереди + строки.
     */
    private record IpgStampResult(
            String spanId,
            int stamped,
            int candidates,
            int queue,
            List<ImpIpgLoadMonfRow> rows) {
    }

    /**
     * Результат E: счётчики + полный список строк с ogKey.
     */
    /**
     * Итог E: штампы og + готовые строки «Ход».
     *
     * @param logLines листья для L2 (уже по-русски)
     */
    private record OgResult(
            int stamped,
            int unresolved,
            List<ImpIpgLoadMonfRow> rows,
            List<String> logLines) {
    }
}
