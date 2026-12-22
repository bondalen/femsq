package com.femsq.web.audit.reconcile;

import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.dao.JdbcRaSignMapDao;
import com.femsq.database.model.RaSignCatalog;
import com.femsq.database.service.DefaultRaSignMapService;
import com.femsq.database.service.RaSignMapService;
import com.femsq.database.util.AggAxis;
import com.femsq.database.util.AggAxisKind;
import com.femsq.database.util.AggAxisResult;
import com.femsq.web.audit.AuditExecutionContext;
import com.femsq.web.audit.AuditLogLevel;
import com.femsq.web.audit.AuditLogScope;
import com.femsq.web.audit.staging.StagingLogLevel;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Reconcile для type=5 (AllAgents): ветка RA (ОА / ОА прочие), ветка изменений RC (ОА изм) — read-model по {@code ra_ImpNewQuRa} / {@code ra_ImpNewQuRc}.
 * <p>RC multi-presentation (1.4.3): логическое {@code ra_change} + {@code ra_change_au} (ключ {@code racAu_rac}+{@code racAu_arrived});
 * на {@code ra_change} — зеркало актуального Au.
 * <p>Маппинг Excel «Признак» → домен: {@code ags.ra_sign_map} через {@link RaSignCatalog} (на прогон).
 */
@Service
public class AllAgentsReconcileService extends AbstractTransactionalReconcileService {

    private static final Logger log = Logger.getLogger(AllAgentsReconcileService.class.getName());
    private static final ThreadLocal<RaSignCatalog> SIGN_CATALOG = new ThreadLocal<>();
    private static final int TYPE_ALL_AGENTS = 5;
    // 1.5.1: идемпотентность apply через marker-таблицу на exec_key + step_code
    private static final String MARKER_TABLE = "ags.ra_reconcile_marker";
    private static final String STEP_APPLY_RA = "TYPE5_APPLY_RA";
    private static final String STEP_APPLY_RC = "TYPE5_APPLY_RC";
    private static final String STEP_DELETE_RA = "TYPE5_DELETE_RA";
    private static final String STEP_DELETE_RC = "TYPE5_DELETE_RC";
    private static final String SIMULATE_FAILURE_STEP_PROP = "femsq.reconcile.type5.simulateFailureStep";

    /** В БД колонки {@code ra_change}/{@code ra_chSmLt} используют кириллическую «с» (U+0441), не латинскую «c». */
    private static final String RC_COL_RA_FK = "[ra\u0441_ra]";
    private static final String RC_COL_NUM = "[ra\u0441_num]";
    private static final String RC_COL_DATE = "[ra\u0441_date]";
    private static final String RACS_FK_RAC = "[ra\u0441s_ra\u0441]";
    private static final String RACS_TOTAL = "[ra\u0441s_total]";
    private static final String RACS_WORK = "[ra\u0441s_work]";
    private static final String RACS_EQUIP = "[ra\u0441s_equip]";
    private static final String RACS_OTHERS = "[ra\u0441s_others]";
    private static final String RACS_DATE = "[ra\u0441s_date]";
    private static final boolean ENABLE_DELETES = Boolean.parseBoolean(
            System.getProperty("femsq.reconcile.type5.enableDeletes", "false"));
    /** Размер JDBC batch для apply UPDATE/INSERT сумм. */
    private static final int APPLY_BATCH_SIZE = 200;
    /** Максимум параметров в IN (...) за один запрос bulk-load latest sums. */
    private static final int BULK_IN_CHUNK = 500;
    /** Цвет акцента для summary RA/RC (SCR-002-A/B/C, Crimson). */
    private static final String HTML_CRIMSON_SUMMARY = "#DC143C";
    /** SCR-002-B: несовпадение поля — «старое» в БД. */
    private static final String HTML_CRIMSON_FIELD = "#DC143C";
    /** SCR-002-B: ожидаемое значение из источника. */
    private static final String HTML_PERU_EXPECTED = "#CD853F";
    /** SCR-002-B: значение после обновления. */
    private static final String HTML_SEA_GREEN = "#2E8B57";

    private final RaSignMapService raSignMapService;

    /**
     * @param connectionFactory фабрика JDBC (ITs / fallback-конструктор)
     */
    public AllAgentsReconcileService(ConnectionFactory connectionFactory) {
        this(connectionFactory, new DefaultRaSignMapService(new JdbcRaSignMapDao(connectionFactory)));
    }

    /**
     * @param connectionFactory фабрика JDBC
     * @param raSignMapService  справочник признаков
     */
    @Autowired
    public AllAgentsReconcileService(ConnectionFactory connectionFactory, RaSignMapService raSignMapService) {
        super(connectionFactory);
        this.raSignMapService = Objects.requireNonNull(raSignMapService, "raSignMapService");
    }

    @Override
    public boolean supports(int fileType) {
        return fileType == TYPE_ALL_AGENTS;
    }

    @Override
    protected ReconcileResult reconcileInTransaction(Connection connection, ReconcileContext context) throws SQLException {
        RaSignCatalog catalog = raSignMapService.loadCatalog(connection);
        SIGN_CATALOG.set(catalog);
        try {
            return reconcileInTransactionWithCatalog(connection, context);
        } finally {
            SIGN_CATALOG.remove();
        }
    }

    private ReconcileResult reconcileInTransactionWithCatalog(Connection connection, ReconcileContext context)
            throws SQLException {
        List<StagingRaRow> stagingRowsData = loadStagingRows(connection, context.executionKey());
        LookupCaches lookupCaches = loadLookupCaches(connection);
        LookupResolutionResult lookupResult = resolveLookupKeys(stagingRowsData, lookupCaches);
        LookupResolutionStats lookupStats = lookupResult.stats();
        CanonicalKeyStats canonicalKeyStats = buildCanonicalKeyStats(stagingRowsData, lookupResult.byRowKey());
        RaReadModelResult readModelResult = buildRaReadModel(connection, stagingRowsData, lookupResult.byRowKey(), context);
        RaReadModelStats readModelStats = readModelResult.stats();
        // RC read-model строим позже:
        // - в dry-run можно строить сразу
        // - в apply: после того, как RA применён (чтобы RC видел созданные base RA по (ra_period, ra_num))
        RcChangeReadModelResult rcReadModelResult = new RcChangeReadModelResult(
                new RcChangeReadModelStats(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
                List.of(),
                List.of(),
                RcTreePartition.empty(),
                List.of()
        );
        RcChangeReadModelStats rcReadStats = rcReadModelResult.stats();
        MissingLookupDiagnostics missingDiagnostics = buildMissingLookupDiagnostics(stagingRowsData, lookupResult.byRowKey());
        int stagingRows = stagingRowsData.size();
        int validationErrors = validateRequiredFields(stagingRowsData);
        int unsupportedSign = countUnsupportedSign(stagingRowsData);
        int inserted = 0;
        int updated = 0;
        int unchanged = readModelStats.categoryUnchanged();
        int sumInserted = 0;
        int sumUnchangedSkipped = 0;
        int skipped = Math.max(stagingRows - validationErrors - unsupportedSign - canonicalKeyStats.invalidKeyRows(), 0);
        int errors = validationErrors;
        boolean applyRequested = context.addRa();
        // VBA semantics for type=5: row-level reject, not global apply blocker.
        boolean applyBlocked = false;
        boolean dryRun = !applyRequested;
        appendType5ModeAuditLog(context, applyRequested);
        int rcChangesInserted = 0;
        int rcSumsInserted = 0;
        int rcChangesUpdated = 0;
        int rcSumsInsertedChanged = 0;
        int rcSumsUnchangedSkipped = 0;
        int rcNewPlanned = 0;
        int rcChangedPlanned = 0;
        RaDeletePlan raDeletePlan = planRaDeletes(connection, stagingRowsData, lookupResult.byRowKey());
        // rcDeletePlan зависит от domainRcByKey, который для apply нужно грузить после RA apply.
        RcDeletePlan rcDeletePlan = new RcDeletePlan(List.of(), 0);
        int raDeleted = 0;
        int rcDeleted = 0;
        boolean raStepAlreadyDone = false;
        boolean rcStepAlreadyDone = false;
        boolean raDeleteAlreadyDone = false;
        boolean rcDeleteAlreadyDone = false;
        if (dryRun) {
            RaPeriodNumIndex raIndex = loadRaKeysByPeriodAndRaNum(connection);
            Map<PeriodRaNumKey, List<Long>> raByPeriodAndNum = raIndex.byPeriodAndNum();
            Map<RcChangeMatchKey, List<DomainRcChangeRow>> domainRcByKey = loadDomainRcChangeRows(connection);
            rcReadModelResult = buildRcChangeReadModel(
                    stagingRowsData,
                    lookupResult.byRowKey(),
                    lookupCaches,
                    raByPeriodAndNum,
                    raIndex.raTypeByKey(),
                    domainRcByKey,
                    context
            );
            rcReadStats = rcReadModelResult.stats();
            appendType5ReconcileTreeScaffold(
                    context, stagingRowsData, readModelResult, rcReadModelResult, raIndex.raTypeByKey());
            appendRaExcessItemsAudit(context, raDeletePlan);
            rcNewPlanned = rcReadModelResult.newRows().size();
            rcChangedPlanned = rcReadModelResult.changedRows().size();
            rcDeletePlan = planRcDeletes(
                    stagingRowsData,
                    lookupResult.byRowKey(),
                    lookupCaches,
                    raByPeriodAndNum,
                    domainRcByKey
            );
            appendRcExcessItemsAudit(context, rcDeletePlan);
            DryRunStats dryRunStats = estimateDryRunStats(connection, readModelResult);
            inserted = dryRunStats.inserted();
            updated = dryRunStats.updated();
            sumInserted = dryRunStats.sumInserted();
            sumUnchangedSkipped = dryRunStats.sumUnchangedSkipped();
        } else if (!applyBlocked) {
            // 1.5.1: идемпотентность apply через marker-таблицу на exec_key + step_code.
            ensureMarkerTableExists(connection);
            long execKey = context.executionKey();
            raStepAlreadyDone = markerStepExists(connection, execKey, TYPE_ALL_AGENTS, STEP_APPLY_RA);
            rcStepAlreadyDone = markerStepExists(connection, execKey, TYPE_ALL_AGENTS, STEP_APPLY_RC);
            if (ENABLE_DELETES) {
                raDeleteAlreadyDone = markerStepExists(connection, execKey, TYPE_ALL_AGENTS, STEP_DELETE_RA);
                rcDeleteAlreadyDone = markerStepExists(connection, execKey, TYPE_ALL_AGENTS, STEP_DELETE_RC);
            }

            if (!raStepAlreadyDone) {
                InsertNewRaResult insertResult = insertNewRaRows(connection, context, readModelResult.newRows());
                inserted = insertResult.insertedCount();
                updated = updateChangedRaRows(connection, context, readModelResult.changedRows());
                SumEvolutionStats sumStats = evolveRaSums(
                        connection,
                        context,
                        readModelResult.newRows(),
                        insertResult.insertedRows(),
                        readModelResult.changedRows()
                );
                sumInserted = sumStats.inserted();
                sumUnchangedSkipped = sumStats.unchangedSkipped();
                markMarkerDone(connection, execKey, TYPE_ALL_AGENTS, STEP_APPLY_RA, null);
                maybeSimulateFailure(STEP_APPLY_RA);
            }

            // После apply RA обновляем кэши, которые нужны для RC сопоставления/удалений.
            RaPeriodNumIndex raIndex = loadRaKeysByPeriodAndRaNum(connection);
            Map<PeriodRaNumKey, List<Long>> raByPeriodAndNum = raIndex.byPeriodAndNum();
            Map<RcChangeMatchKey, List<DomainRcChangeRow>> domainRcByKey = loadDomainRcChangeRows(connection);
            rcReadModelResult = buildRcChangeReadModel(
                    stagingRowsData,
                    lookupResult.byRowKey(),
                    lookupCaches,
                    raByPeriodAndNum,
                    raIndex.raTypeByKey(),
                    domainRcByKey,
                    context
            );
            rcReadStats = rcReadModelResult.stats();
            appendType5ReconcileTreeScaffold(
                    context, stagingRowsData, readModelResult, rcReadModelResult, raIndex.raTypeByKey());
            appendRaExcessItemsAudit(context, raDeletePlan);
            rcNewPlanned = rcReadModelResult.newRows().size();
            rcChangedPlanned = rcReadModelResult.changedRows().size();
            rcDeletePlan = planRcDeletes(
                    stagingRowsData,
                    lookupResult.byRowKey(),
                    lookupCaches,
                    raByPeriodAndNum,
                    domainRcByKey
            );
            appendRcExcessItemsAudit(context, rcDeletePlan);

            if (!rcStepAlreadyDone) {
                // 1.3.2: создание записей ветки RC только для NEW-строк (когда rac_key отсутствует).
                RcChangeApplyStats rcApplyStats = insertNewRcChanges(connection, context, rcReadModelResult.newRows());
                rcChangesInserted = rcApplyStats.rcChangesInserted();
                rcSumsInserted = rcApplyStats.rcSumsInserted();

                // 1.3.3: обновление существующих записей ветки RC для CHANGED-строк.
                RcChangeUpdateStats rcUpdateStats = updateChangedRcChanges(connection, context, rcReadModelResult.changedRows());
                rcChangesUpdated = rcUpdateStats.rcChangesUpdated();
                rcSumsInsertedChanged = rcUpdateStats.rcSumsInserted();
                rcSumsUnchangedSkipped = rcUpdateStats.rcSumsUnchangedSkipped();
                markMarkerDone(connection, execKey, TYPE_ALL_AGENTS, STEP_APPLY_RC, null);
                maybeSimulateFailure(STEP_APPLY_RC);
            }

            if (ENABLE_DELETES) {
                if (!raDeleteAlreadyDone) {
                    raDeleted = applyRaDeletes(connection, raDeletePlan.raKeysToDelete());
                    markMarkerDone(connection, execKey, TYPE_ALL_AGENTS, STEP_DELETE_RA, null);
                }
                if (!rcDeleteAlreadyDone) {
                    rcDeleted = applyRcDeletes(connection, rcDeletePlan.racKeysToDelete());
                    markMarkerDone(connection, execKey, TYPE_ALL_AGENTS, STEP_DELETE_RC, null);
                }
            }
        }

        String counters = formatCounters(
                stagingRows,
                inserted,
                updated,
                unchanged,
                skipped,
                unsupportedSign,
                errors,
                canonicalKeyStats,
                lookupStats,
                readModelStats,
                rcReadStats,
                applyRequested,
                applyBlocked,
                dryRun,
                sumInserted,
                sumUnchangedSkipped
        );
        counters = counters + ", rcChangesInserted=" + rcChangesInserted + ", rcSumsInserted=" + rcSumsInserted;
        counters = counters + ", rcChangesUpdated=" + rcChangesUpdated
                + ", rcSumsInsertedChanged=" + rcSumsInsertedChanged
                + ", rcSumsUnchangedSkipped=" + rcSumsUnchangedSkipped;
        counters = counters + ", rcApplyPlannedNew=" + rcNewPlanned
                + ", rcApplyPlannedChanged=" + rcChangedPlanned;
        counters = counters + ", rcApplyDeltaNew=" + (rcStepAlreadyDone ? 0 : (rcNewPlanned - rcChangesInserted))
                + ", rcApplyDeltaChanged=" + (rcStepAlreadyDone ? 0 : (rcChangedPlanned - rcChangesUpdated));
        counters = counters + ", marker_raStepAlreadyDone=" + raStepAlreadyDone
                + ", marker_rcStepAlreadyDone=" + rcStepAlreadyDone
                + ", marker_raDeleteAlreadyDone=" + raDeleteAlreadyDone
                + ", marker_rcDeleteAlreadyDone=" + rcDeleteAlreadyDone;
        counters = counters + ", deleteEnabled=" + ENABLE_DELETES
                + ", raDeletePlanned=" + raDeletePlan.planned()
                + ", raDeleteApplied=" + raDeleted
                + ", raDeleteSkippedAmbiguous=" + raDeletePlan.skippedAmbiguous()
                + ", rcDeletePlanned=" + rcDeletePlan.planned()
                + ", rcDeleteApplied=" + rcDeleted
                + ", rcDeleteSkippedAmbiguous=" + rcDeletePlan.skippedAmbiguous();
        String missingDetails = formatMissingDetails(missingDiagnostics);
        String blockingReason = "";
        String diagnostics = counters + blockingReason + ", " + missingDetails;
        log.info("[Reconcile][type=5] execKey=" + context.executionKey() + ", " + counters);
        Type5ReconcileAuditCounters type5AuditCounters = buildType5ReconcileAuditCounters(
                readModelStats,
                rcReadStats,
                inserted,
                updated,
                unchanged,
                raDeleted,
                rcChangesInserted,
                rcChangesUpdated,
                rcDeleted,
                sumInserted,
                rcSumsInserted,
                rcSumsInsertedChanged
        );
        if (applyRequested && !applyBlocked) {
            return ReconcileResult.applied(inserted + updated, "type=5 apply-partial; " + diagnostics, type5AuditCounters);
        }
        return ReconcileResult.skipped("type=5 apply-skipped; " + diagnostics, type5AuditCounters);
    }

    private List<StagingRaRow> loadStagingRows(Connection connection, long executionKey) throws SQLException {
        String sql = """
                SELECT
                    rain_key,
                    rainRow,
                    rainRaNum,
                    rainRaDate,
                    rainCstAgPnStr,
                    rainSender,
                    rainSign,
                    rainTtl,
                    rainWork,
                    rainEquip,
                    rainOthers,
                    rainArrivedNum,
                    rainArrivedDate,
                    rainArrivedDateFact,
                    rainReturnedNum,
                    rainReturnedDate,
                    rainReturnedReason,
                    rainSendNum,
                    rainSendDate
                FROM ags.ra_stg_ra
                WHERE rain_exec_key = ?
                ORDER BY rain_key
                """;
        List<StagingRaRow> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, executionKey);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    Integer excelRow = (Integer) resultSet.getObject("rainRow");
                    rows.add(new StagingRaRow(
                            resultSet.getLong("rain_key"),
                            excelRow,
                            resultSet.getString("rainRaNum"),
                            resultSet.getDate("rainRaDate") != null ? resultSet.getDate("rainRaDate").toLocalDate() : null,
                            resultSet.getString("rainCstAgPnStr"),
                            resultSet.getString("rainSender"),
                            resultSet.getString("rainSign"),
                            resultSet.getBigDecimal("rainTtl"),
                            resultSet.getBigDecimal("rainWork"),
                            resultSet.getBigDecimal("rainEquip"),
                            resultSet.getBigDecimal("rainOthers"),
                            resultSet.getString("rainArrivedNum"),
                            toLocalDate(resultSet, "rainArrivedDate"),
                            toLocalDate(resultSet, "rainArrivedDateFact"),
                            resultSet.getString("rainReturnedNum"),
                            toLocalDate(resultSet, "rainReturnedDate"),
                            resultSet.getString("rainReturnedReason"),
                            resultSet.getString("rainSendNum"),
                            toLocalDate(resultSet, "rainSendDate")
                    ));
                }
                return rows;
            }
        }
    }

    private LocalDate toLocalDate(ResultSet resultSet, String column) throws SQLException {
        return resultSet.getDate(column) != null ? resultSet.getDate(column).toLocalDate() : null;
    }

    private CanonicalKeyStats buildCanonicalKeyStats(List<StagingRaRow> rows, Map<Long, ResolvedLookupKeys> byRowKey) {
        int valid = 0;
        int invalid = 0;
        for (StagingRaRow row : rows) {
            if (toCanonicalMatchKey(row, byRowKey.get(row.key())) == null) {
                invalid++;
            } else {
                valid++;
            }
        }
        return new CanonicalKeyStats(valid, invalid);
    }

    /**
     * 1.1.2 Lookup-resolving для staging-строк:
     * - periodKey: rainRaDate -> ags_ra_period.rap_datePeriod
     * - cstapKey : rainCstAgPnStr -> ags.cstAgPn.cstapIpgPnN
     * - ogKey    : rainSender -> ags.ogNmF_allVariantsNoRepeat.ogNm255
     */
    private LookupResolutionResult resolveLookupKeys(List<StagingRaRow> rows, LookupCaches caches) {
        int resolvedAll = 0;
        int missingPeriod = 0;
        int missingCst = 0;
        int missingOg = 0;
        Map<Long, ResolvedLookupKeys> byRowKey = new HashMap<>();
        for (StagingRaRow row : rows) {
            Integer periodKey = resolvePeriodKey(row.raDate(), caches.periodByDate());
            Integer cstapKey = resolveTextKey(row.cstAgPnStr(), caches.cstapByCode());
            Integer ogKey = resolveOgKey(row.sender(), caches.ogByName());
            byRowKey.put(row.key(), new ResolvedLookupKeys(periodKey, cstapKey, ogKey));
            if (periodKey == null) {
                missingPeriod++;
            }
            if (cstapKey == null) {
                missingCst++;
            }
            if (ogKey == null) {
                missingOg++;
            }
            if (periodKey != null && cstapKey != null && ogKey != null) {
                resolvedAll++;
            }
        }
        return new LookupResolutionResult(
                new LookupResolutionStats(
                        resolvedAll,
                        missingPeriod,
                        missingCst,
                        missingOg,
                        caches.periodAmbiguous(),
                        caches.cstapAmbiguous(),
                        caches.ogAmbiguous()
                ),
                byRowKey
        );
    }

    private LookupCaches loadLookupCaches(Connection connection) throws SQLException {
        LookupCacheLoadResult periodResult = loadPeriodLookup(connection);
        LookupCacheLoadResult cstResult = loadTextLookup(connection, """
                SELECT cstapKey, cstapIpgPnN
                FROM ags.cstAgPn
                """);
        LookupCacheLoadResult ogResult = loadTextLookup(connection, """
                SELECT ogKey, ogNm255
                FROM ags.ogNmF_allVariantsNoRepeat
                """);
        Map<LocalDate, Integer> periodByDate = new HashMap<>();
        for (Map.Entry<String, Integer> entry : periodResult.values().entrySet()) {
            periodByDate.put(LocalDate.parse(entry.getKey()), entry.getValue());
        }
        return new LookupCaches(
                periodByDate,
                cstResult.values(),
                ogResult.values(),
                periodResult.ambiguousCount(),
                cstResult.ambiguousCount(),
                ogResult.ambiguousCount()
        );
    }

    private LookupCacheLoadResult loadPeriodLookup(Connection connection) throws SQLException {
        String sql = """
                SELECT [key], rap_datePeriod
                FROM ags.ra_period
                """;
        Map<String, Integer> values = new HashMap<>();
        int ambiguous = 0;
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                int key = resultSet.getInt(1);
                LocalDate periodDate = resultSet.getDate(2) != null ? resultSet.getDate(2).toLocalDate() : null;
                if (periodDate == null) {
                    continue;
                }
                String normalized = periodDate.toString();
                Integer existing = values.putIfAbsent(normalized, key);
                if (existing != null && existing != key) {
                    ambiguous++;
                }
            }
        }
        return new LookupCacheLoadResult(values, ambiguous);
    }

    private LookupCacheLoadResult loadTextLookup(Connection connection, String sql) throws SQLException {
        Map<String, Integer> values = new HashMap<>();
        int ambiguous = 0;
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                int key = resultSet.getInt(1);
                String normalized = trimToNull(resultSet.getString(2));
                if (normalized == null) {
                    continue;
                }
                Integer existing = values.putIfAbsent(normalized, key);
                if (existing != null && existing != key) {
                    ambiguous++;
                }
            }
        }
        return new LookupCacheLoadResult(values, ambiguous);
    }

    private Integer resolvePeriodKey(LocalDate raDate, Map<LocalDate, Integer> periodByDate) {
        return periodByDate.get(periodDateOfDate(raDate));
    }

    private Integer resolveTextKey(String raw, Map<String, Integer> byNormalizedText) {
        String normalized = trimToNull(raw);
        if (normalized == null) {
            return null;
        }
        return byNormalizedText.get(normalized);
    }

    private Integer resolveOgKey(String rawSender, Map<String, Integer> bySenderVariant) {
        String normalized = trimToNull(rawSender);
        if (normalized == null) {
            return null;
        }
        // Access query ra_ImpNewQu resolves sender via ogNm variants; summary rows must not map.
        if ("Итог".equalsIgnoreCase(normalized)) {
            return null;
        }
        return bySenderVariant.get(normalized);
    }

    private RaReadModelResult buildRaReadModel(
            Connection connection,
            List<StagingRaRow> rows,
            Map<Long, ResolvedLookupKeys> byRowKey,
            ReconcileContext context
    ) throws SQLException {
        DomainRaIndexes domainIndexes = loadDomainRaRows(connection);
        Map<CanonicalMatchKey, List<DomainRaRow>> domainByKey = domainIndexes.byCanonical();
        Map<RaPeriodNumKey, List<DomainRaRow>> domainByPeriodNum = domainIndexes.byPeriodNum();
        List<NewRaRow> newRows = new ArrayList<>();
        List<ChangedRaRow> changedRows = new ArrayList<>();
        List<Type5ReconcileErrorGrouper.ErrorHit> errorHits = new ArrayList<>();
        int considered = 0;
        int filteredSign = 0;
        int invalid = 0;
        int matchedSingle = 0;
        int matchedAmbiguous = 0;
        int missing = 0;
        int unchanged = 0;
        int changed = 0;
        int categoryNew = 0;
        int categoryChanged = 0;
        int categoryUnchanged = 0;
        int categoryAmbiguous = 0;
        int categoryInvalid = 0;
        /** Нет канонического ключа (raNum/lookup): ошибка качества данных для RA-apply. */
        int rejectedInvalidCanonical = 0;
        /** Знак не ОА/ОА прочие при валидном ключе: ошибка качества; не путать с FILTERED_TO_RC (ОА изм). */
        int rejectedDisallowedSign = 0;
        for (StagingRaRow row : rows) {
            String sign = trimToNull(row.sign());
            if (isRcSign(sign)) {
                filteredSign++;
                continue;
            }
            considered++;
            ResolvedLookupKeys lookupKeys = byRowKey.get(row.key());
            CanonicalMatchKey canonical = toCanonicalMatchKey(row, lookupKeys);
            if (canonical == null) {
                invalid++;
                categoryInvalid++;
                rejectedInvalidCanonical++;
                String detail = describeMissingCanonicalParts(row, lookupKeys);
                appendRaValidationFail(context, row, "INVALID_CANONICAL_KEY", detail);
                errorHits.add(toRaCanonicalErrorHit(row, lookupKeys, detail));
                continue;
            }
            if (!isAllowedRaSign(sign)) {
                invalid++;
                categoryInvalid++;
                rejectedDisallowedSign++;
                String detail = "Знак «" + escapeHtml(trimToNull(sign))
                        + "» не допускается для ветки RA (ожидаются признаки kind=RA из ags.ra_sign_map).";
                appendRaValidationFail(context, row, "DISALLOWED_SIGN", detail);
                errorHits.add(Type5ReconcileErrorGrouper.ErrorHit.of(
                        sign,
                        row.excelRow(),
                        Type5ReconcileErrorGrouper.PRIMARY_OTHER,
                        null,
                        "DISALLOWED_SIGN",
                        detail
                ));
                continue;
            }
            List<DomainRaRow> canonicalCandidates = domainByKey.get(canonical);
            int canonicalCount = canonicalCandidates == null ? 0 : canonicalCandidates.size();
            RaPeriodNumKey periodNumKey = new RaPeriodNumKey(canonical.raPeriod(), canonical.raNum());
            List<DomainRaRow> periodNumCandidates = domainByPeriodNum.get(periodNumKey);
            int uniqueKeyCount = periodNumCandidates == null ? 0 : periodNumCandidates.size();
            Type5RaMatchFallback.Kind matchKind = Type5RaMatchFallback.classify(canonicalCount, uniqueKeyCount);
            if (matchKind == Type5RaMatchFallback.Kind.NEW) {
                missing++;
                categoryNew++;
                newRows.add(new NewRaRow(row, lookupKeys));
                continue;
            }
            if (matchKind == Type5RaMatchFallback.Kind.AMBIGUOUS_CANONICAL
                    || matchKind == Type5RaMatchFallback.Kind.AMBIGUOUS_UNIQUE_KEY) {
                matchedAmbiguous++;
                categoryAmbiguous++;
                int hitCount = matchKind == Type5RaMatchFallback.Kind.AMBIGUOUS_CANONICAL
                        ? canonicalCount
                        : uniqueKeyCount;
                String keyDesc = matchKind == Type5RaMatchFallback.Kind.AMBIGUOUS_CANONICAL
                        ? "(отправитель, стройка, период, номер)"
                        : "(период, номер)";
                String detail = "Найдено " + hitCount + " записей ags.ra по ключу " + keyDesc + ".";
                appendRaValidationFail(context, row, "AMBIGUOUS_MATCH", detail);
                errorHits.add(Type5ReconcileErrorGrouper.ErrorHit.of(
                        sign,
                        row.excelRow(),
                        Type5ReconcileErrorGrouper.PRIMARY_AMBIGUOUS,
                        trimToNull(row.raNum()) == null ? "(без номера)" : trimToNull(row.raNum()),
                        "AMBIGUOUS_MATCH",
                        detail
                ));
                continue;
            }
            matchedSingle++;
            DomainRaRow domain = matchKind == Type5RaMatchFallback.Kind.MATCHED_CANONICAL
                    ? canonicalCandidates.get(0)
                    : periodNumCandidates.get(0);
            if (isSameAsSource(domain, row, lookupKeys)) {
                unchanged++;
                categoryUnchanged++;
            } else {
                changed++;
                categoryChanged++;
                changedRows.add(new ChangedRaRow(domain.raKey(), domain, row, lookupKeys));
            }
        }
        int rowsEligible = categoryNew + categoryChanged;
        int rejectedAmbiguous = categoryAmbiguous;
        int rejectedFilteredToRc = filteredSign;
        int rowsRejected =
                rejectedFilteredToRc + rejectedInvalidCanonical + rejectedDisallowedSign + rejectedAmbiguous;
        return new RaReadModelResult(
                new RaReadModelStats(
                        considered,
                        filteredSign,
                        invalid,
                        matchedSingle,
                        matchedAmbiguous,
                        missing,
                        unchanged,
                        changed,
                        categoryNew,
                        categoryChanged,
                        categoryUnchanged,
                        categoryAmbiguous,
                        categoryInvalid,
                        rowsEligible,
                        rowsRejected,
                        rejectedFilteredToRc,
                        rejectedInvalidCanonical,
                        rejectedDisallowedSign,
                        rejectedAmbiguous
                ),
                newRows,
                changedRows,
                List.copyOf(errorHits)
        );
    }

    /**
     * Классифицирует отказ RA по primary reason (стройка → отправитель → иное).
     */
    private static Type5ReconcileErrorGrouper.ErrorHit toRaCanonicalErrorHit(
            StagingRaRow row,
            ResolvedLookupKeys keys,
            String detail
    ) {
        String sign = trimToNullStatic(row.sign());
        boolean cstapMissing = keys == null || keys.cstapKey() == null;
        boolean senderMissing = keys == null || keys.ogKey() == null;
        boolean periodMissing = keys == null || keys.periodKey() == null;
        boolean raNumMissing = trimToNullStatic(row.raNum()) == null;
        String primary = Type5ReconcileErrorGrouper.primaryForCanonicalGaps(
                cstapMissing, senderMissing, periodMissing, raNumMissing);
        String groupValue = null;
        if (Type5ReconcileErrorGrouper.PRIMARY_MISSING_CSTAP.equals(primary)) {
            String cst = trimToNullStatic(row.cstAgPnStr());
            groupValue = cst == null ? "(пусто)" : cst;
        } else if (Type5ReconcileErrorGrouper.PRIMARY_MISSING_SENDER.equals(primary)) {
            String sender = trimToNullStatic(row.sender());
            groupValue = sender == null ? "(пусто)" : sender;
        }
        return Type5ReconcileErrorGrouper.ErrorHit.of(
                sign,
                row.excelRow(),
                primary,
                groupValue,
                "INVALID_CANONICAL_KEY",
                detail
        );
    }

    private InsertNewRaResult insertNewRaRows(Connection connection, ReconcileContext context, List<NewRaRow> newRows)
            throws SQLException {
        if (newRows.isEmpty()) {
            return new InsertNewRaResult(0, List.of());
        }
        Timestamp now = new Timestamp(System.currentTimeMillis());
        Map<RaPeriodNumKey, Long> keysByNatural = bulkLoadRaKeysByPeriodNum(connection, newRows);
        Set<NewRaRow> pendingInsertSet = new HashSet<>();
        List<NewRaRow> pendingInsert = new ArrayList<>();
        for (NewRaRow row : newRows) {
            RaPeriodNumKey naturalKey = toRaPeriodNumKey(row);
            if (!keysByNatural.containsKey(naturalKey)) {
                pendingInsert.add(row);
                pendingInsertSet.add(row);
            }
        }
        int insertedCount = batchInsertNewRaRows(connection, pendingInsert, keysByNatural, now);

        int inserted = 0;
        List<InsertedRaRow> insertedRows = new ArrayList<>(newRows.size());
        boolean rowAudit = emitReconcileRowAudit(context);
        for (NewRaRow row : newRows) {
            RaPeriodNumKey naturalKey = toRaPeriodNumKey(row);
            Long raKey = keysByNatural.get(naturalKey);
            if (raKey == null) {
                continue;
            }
            StagingRaRow source = row.stagingRow();
            boolean wasInsert = pendingInsertSet.contains(row);
            if (wasInsert) {
                inserted++;
            }
            insertedRows.add(new InsertedRaRow(raKey, source));
            if (rowAudit) {
                appendRaNewCreatedAudit(context, source, row.lookupKeys(), raKey, wasInsert);
            }
        }
        if (inserted != insertedCount) {
            int counter = insertedCount;
            int rows = inserted;
            log.warning(() -> "[Type5] RA insert count mismatch: counter=" + counter + " rows=" + rows);
        }
        return new InsertNewRaResult(inserted, insertedRows);
    }

    private int batchInsertNewRaRows(
            Connection connection,
            List<NewRaRow> pendingInsert,
            Map<RaPeriodNumKey, Long> keysByNatural,
            Timestamp now
    ) throws SQLException {
        if (pendingInsert.isEmpty()) {
            return 0;
        }
        String insertSql = """
                INSERT INTO ags.ra (
                    ra_num, ra_date, ra_cac, ra_type, ra_work_type, ra_period,
                    ra_arrived, ra_arrived_date, ra_arrived_dateFact,
                    ra_returned, ra_returned_date, ra_returnedReason,
                    ra_sent, ra_sent_date,
                    ra_note_t, ra_created, ra_org_sender, ra_note
                ) VALUES (?, ?, ?, ?, NULL, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, NULL)
                """;
        int inserted = 0;
        try (PreparedStatement statement = connection.prepareStatement(insertSql)) {
            int batchCount = 0;
            List<NewRaRow> batchRows = new ArrayList<>();
            for (NewRaRow row : pendingInsert) {
                bindNewRaRowInsert(statement, row, now);
                statement.addBatch();
                batchRows.add(row);
                batchCount++;
                if (batchCount >= APPLY_BATCH_SIZE) {
                    inserted += executeRaInsertBatch(connection, statement, batchRows, keysByNatural);
                    batchRows.clear();
                    batchCount = 0;
                }
            }
            if (batchCount > 0) {
                inserted += executeRaInsertBatch(connection, statement, batchRows, keysByNatural);
            }
        }
        return inserted;
    }

    /**
     * Выполняет JDBC batch INSERT в {@code ags.ra} и подгружает {@code ra_key} по натуральному ключу
     * {@code (ra_period, ra_num)}. На SQL Server {@code getGeneratedKeys()} после {@code executeBatch()}
     * недоступен — см. apply-smoke exec 1147.
     */
    private int executeRaInsertBatch(
            Connection connection,
            PreparedStatement statement,
            List<NewRaRow> batchRows,
            Map<RaPeriodNumKey, Long> keysByNatural
    ) throws SQLException {
        if (batchRows.isEmpty()) {
            return 0;
        }
        statement.executeBatch();
        statement.clearBatch();
        List<RaPeriodNumKey> naturalKeys = batchRows.stream().map(this::toRaPeriodNumKey).toList();
        Map<RaPeriodNumKey, Long> loaded = bulkLoadRaKeysByPeriodNumKeys(connection, naturalKeys);
        int found = 0;
        for (RaPeriodNumKey key : naturalKeys) {
            Long raKey = loaded.get(key);
            if (raKey == null) {
                throw new SQLException(
                        "RA batch insert: key not found after insert for period=" + key.period() + " num=" + key.num());
            }
            keysByNatural.put(key, raKey);
            found++;
        }
        return found;
    }

    private void bindNewRaRowInsert(PreparedStatement statement, NewRaRow row, Timestamp now) throws SQLException {
        ResolvedLookupKeys keys = row.lookupKeys();
        StagingRaRow source = row.stagingRow();
        statement.setString(1, trimToNull(source.raNum()));
        statement.setObject(2, source.raDate());
        statement.setInt(3, keys.cstapKey());
        statement.setString(4, mapToDomainRaType(source.sign()));
        statement.setInt(5, keys.periodKey());
        statement.setString(6, trimToNull(source.arrivedNum()));
        statement.setObject(7, source.arrivedDate());
        statement.setObject(8, source.arrivedDateFact());
        statement.setString(9, trimToNull(source.returnedNum()));
        statement.setObject(10, source.returnedDate());
        statement.setString(11, trimToNull(source.returnedReason()));
        statement.setString(12, trimToNull(source.sendNum()));
        statement.setObject(13, source.sendDate());
        statement.setTimestamp(14, now);
        statement.setInt(15, keys.ogKey());
    }

    private RaPeriodNumKey toRaPeriodNumKey(NewRaRow row) {
        return new RaPeriodNumKey(row.lookupKeys().periodKey(), trimToNull(row.stagingRow().raNum()));
    }

    private Map<RaPeriodNumKey, Long> bulkLoadRaKeysByPeriodNum(Connection connection, List<NewRaRow> newRows)
            throws SQLException {
        Set<RaPeriodNumKey> keys = new HashSet<>();
        for (NewRaRow row : newRows) {
            RaPeriodNumKey key = toRaPeriodNumKey(row);
            if (key.num() != null) {
                keys.add(key);
            }
        }
        return bulkLoadRaKeysByPeriodNumKeys(connection, keys);
    }

    private Map<RaPeriodNumKey, Long> bulkLoadRaKeysByPeriodNumKeys(
            Connection connection,
            Collection<RaPeriodNumKey> keys
    ) throws SQLException {
        Map<RaPeriodNumKey, Long> result = new HashMap<>();
        if (keys == null || keys.isEmpty()) {
            return result;
        }
        List<RaPeriodNumKey> list = keys.stream()
                .filter(k -> k != null && k.num() != null && !k.num().isBlank())
                .distinct()
                .sorted(Comparator.comparing(RaPeriodNumKey::period).thenComparing(RaPeriodNumKey::num))
                .toList();
        for (int offset = 0; offset < list.size(); offset += BULK_IN_CHUNK) {
            List<RaPeriodNumKey> chunk = list.subList(offset, Math.min(offset + BULK_IN_CHUNK, list.size()));
            String valuesClause = String.join(", ", Collections.nCopies(chunk.size(), "(?,?)"));
            String sql = """
                    SELECT r.ra_period, r.ra_num, r.ra_key
                    FROM ags.ra r
                    INNER JOIN (VALUES %s) AS v(period_key, ra_num) ON r.ra_period = v.period_key AND r.ra_num = v.ra_num
                    """.formatted(valuesClause);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                int idx = 1;
                for (RaPeriodNumKey key : chunk) {
                    statement.setInt(idx++, key.period());
                    statement.setString(idx++, key.num());
                }
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        result.put(
                                new RaPeriodNumKey(resultSet.getInt("ra_period"), resultSet.getString("ra_num")),
                                resultSet.getLong("ra_key"));
                    }
                }
            }
        }
        return result;
    }

    private int updateChangedRaRows(Connection connection, ReconcileContext context, List<ChangedRaRow> changedRows)
            throws SQLException {
        if (changedRows.isEmpty()) {
            return 0;
        }
        String sql = """
                UPDATE ags.ra
                SET
                    ra_type = ?,
                    ra_date = ?,
                    ra_arrived = ?,
                    ra_arrived_date = ?,
                    ra_arrived_dateFact = ?,
                    ra_returned = ?,
                    ra_returned_date = ?,
                    ra_returnedReason = ?,
                    ra_sent = ?,
                    ra_sent_date = ?,
                    ra_org_sender = ?,
                    ra_cac = ?
                WHERE ra_key = ?
                """;
        int updated = 0;
        boolean rowAudit = emitReconcileRowAudit(context);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int batchCount = 0;
            for (ChangedRaRow row : changedRows) {
                StagingRaRow source = row.stagingRow();
                DomainRaRow domainBefore = row.domainBefore();
                ResolvedLookupKeys keys = row.lookupKeys();
                if (keys == null || keys.ogKey() == null || keys.cstapKey() == null) {
                    throw new SQLException(
                            "CHANGED RA without resolved og/cac for ra_key=" + row.raKey());
                }
                statement.setString(1, mapToDomainRaType(source.sign()));
                statement.setObject(2, source.raDate());
                statement.setString(3, trimToNull(source.arrivedNum()));
                statement.setObject(4, source.arrivedDate());
                statement.setObject(5, source.arrivedDateFact());
                statement.setString(6, trimToNull(source.returnedNum()));
                statement.setObject(7, source.returnedDate());
                statement.setString(8, trimToNull(source.returnedReason()));
                statement.setString(9, trimToNull(source.sendNum()));
                statement.setObject(10, source.sendDate());
                statement.setInt(11, keys.ogKey());
                statement.setInt(12, keys.cstapKey());
                statement.setLong(13, row.raKey());
                statement.addBatch();
                batchCount++;
                if (batchCount >= APPLY_BATCH_SIZE) {
                    updated += sumBatchUpdateCounts(statement.executeBatch());
                    batchCount = 0;
                }
                if (rowAudit) {
                    appendRaFieldMismatchAndUpdatedAudit(context, domainBefore, source, keys, row.raKey());
                }
            }
            if (batchCount > 0) {
                updated += sumBatchUpdateCounts(statement.executeBatch());
            }
        }
        return updated;
    }

    private SumEvolutionStats evolveRaSums(
            Connection connection,
            ReconcileContext context,
            List<NewRaRow> newRaRows,
            List<InsertedRaRow> insertedRows,
            List<ChangedRaRow> changedRows
    ) throws SQLException {
        int inserted = 0;
        int unchangedSkipped = 0;
        Set<Long> raKeys = new HashSet<>();
        for (InsertedRaRow row : insertedRows) {
            raKeys.add(row.raKey());
        }
        for (ChangedRaRow row : changedRows) {
            raKeys.add(row.raKey());
        }
        Map<Long, RaSumSnapshot> latestByRaKey = loadLatestRaSumsBulk(connection, raKeys);
        String insertSql = """
                INSERT INTO ags.ra_summ (ras_ra, ras_total, ras_work, ras_equip, ras_others, ras_date)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        boolean rowAudit = emitReconcileRowAudit(context);
        try (PreparedStatement insertStatement = connection.prepareStatement(insertSql)) {
            Timestamp now = new Timestamp(System.currentTimeMillis());
            int batchCount = 0;
            for (int i = 0; i < insertedRows.size(); i++) {
                InsertedRaRow row = insertedRows.get(i);
                NewRaRow newRa = newRaRows.get(i);
                RaSummUpsertOutcome outcome = upsertRaSummWithSnapshot(
                        insertStatement, now, row.raKey(), row.stagingRow(), latestByRaKey.get(row.raKey()));
                if (outcome.versionInserted()) {
                    inserted++;
                    batchCount++;
                    if (batchCount >= APPLY_BATCH_SIZE) {
                        insertStatement.executeBatch();
                        batchCount = 0;
                    }
                    if (rowAudit) {
                        appendRaNewSumsAudit(context, newRa.stagingRow(), row.raKey(), outcome);
                    }
                } else {
                    unchangedSkipped++;
                }
            }
            for (ChangedRaRow row : changedRows) {
                RaSummUpsertOutcome outcome = upsertRaSummWithSnapshot(
                        insertStatement, now, row.raKey(), row.stagingRow(), latestByRaKey.get(row.raKey()));
                if (outcome.versionInserted()) {
                    inserted++;
                    batchCount++;
                    if (batchCount >= APPLY_BATCH_SIZE) {
                        insertStatement.executeBatch();
                        batchCount = 0;
                    }
                    if (rowAudit) {
                        appendRaSumMismatchAudit(context, row.stagingRow(), row.raKey(), outcome);
                    }
                } else {
                    unchangedSkipped++;
                }
            }
            if (batchCount > 0) {
                insertStatement.executeBatch();
            }
        }
        return new SumEvolutionStats(inserted, unchangedSkipped);
    }

    private DryRunStats estimateDryRunStats(
            Connection connection,
            RaReadModelResult readModelResult
    ) throws SQLException {
        int plannedInserted = readModelResult.newRows().size();
        int plannedUpdated = readModelResult.changedRows().size();
        int plannedSumInserted = plannedInserted;
        int plannedSumUnchangedSkipped = 0;
        Set<Long> raKeys = new HashSet<>();
        for (ChangedRaRow row : readModelResult.changedRows()) {
            raKeys.add(row.raKey());
        }
        Map<Long, RaSumSnapshot> latestByRaKey = loadLatestRaSumsBulk(connection, raKeys);
        for (ChangedRaRow row : readModelResult.changedRows()) {
            if (sameLatestSum(latestByRaKey.get(row.raKey()), row.stagingRow())) {
                plannedSumUnchangedSkipped++;
            } else {
                plannedSumInserted++;
            }
        }
        return new DryRunStats(
                plannedInserted,
                plannedUpdated,
                plannedSumInserted,
                plannedSumUnchangedSkipped
        );
    }

    private RaSummUpsertOutcome upsertRaSummWithSnapshot(
            PreparedStatement insertStatement,
            Timestamp now,
            long raKey,
            StagingRaRow source,
            RaSumSnapshot latest
    ) throws SQLException {
        boolean hasLatest = latest != null;
        BigDecimal dbTotal = hasLatest ? latest.total() : null;
        BigDecimal dbWork = hasLatest ? latest.work() : null;
        BigDecimal dbEquip = hasLatest ? latest.equip() : null;
        BigDecimal dbOthers = hasLatest ? latest.others() : null;
        Optional<MoneyAxisRub> axis = moneyAxisRub("ra_summ", raKey, source.ttl(), source.work(), source.equip(), source.others());
        if (axis.isEmpty()) {
            return new RaSummUpsertOutcome(false, hasLatest, dbTotal, dbWork, dbEquip, dbOthers);
        }
        MoneyAxisRub amounts = axis.get();
        if (hasLatest
                && sameAmount(dbTotal, amounts.total())
                && sameAmount(dbWork, amounts.work())
                && sameAmount(dbEquip, amounts.equip())
                && sameAmount(dbOthers, amounts.others())) {
            return new RaSummUpsertOutcome(false, true, dbTotal, dbWork, dbEquip, dbOthers);
        }
        insertStatement.setLong(1, raKey);
        setNullableMoney(insertStatement, 2, amounts.total());
        setNullableMoney(insertStatement, 3, amounts.work());
        setNullableMoney(insertStatement, 4, amounts.equip());
        setNullableMoney(insertStatement, 5, amounts.others());
        insertStatement.setTimestamp(6, now);
        insertStatement.addBatch();
        return new RaSummUpsertOutcome(true, hasLatest, dbTotal, dbWork, dbEquip, dbOthers);
    }

    private RaSummUpsertOutcome upsertRaSummForRowWithOutcome(
            PreparedStatement selectLatest,
            PreparedStatement insertStatement,
            Timestamp now,
            long raKey,
            StagingRaRow source
    ) throws SQLException {
        selectLatest.setLong(1, raKey);
        BigDecimal dbTotal = null;
        BigDecimal dbWork = null;
        BigDecimal dbEquip = null;
        BigDecimal dbOthers = null;
        boolean hasLatest = false;
        try (ResultSet resultSet = selectLatest.executeQuery()) {
            if (resultSet.next()) {
                hasLatest = true;
                dbTotal = resultSet.getBigDecimal("ras_total");
                dbWork = resultSet.getBigDecimal("ras_work");
                dbEquip = resultSet.getBigDecimal("ras_equip");
                dbOthers = resultSet.getBigDecimal("ras_others");
            }
        }
        RaSumSnapshot snapshot = hasLatest
                ? new RaSumSnapshot(dbTotal, dbWork, dbEquip, dbOthers)
                : null;
        return upsertRaSummWithSnapshot(insertStatement, now, raKey, source, snapshot);
    }

    private boolean sameLatestSum(RaSumSnapshot latest, StagingRaRow source) {
        if (latest == null) {
            return false;
        }
        Optional<MoneyAxisRub> axis = moneyAxisRub(
                "ra_summ", -1L, source.ttl(), source.work(), source.equip(), source.others());
        if (axis.isEmpty()) {
            return false;
        }
        MoneyAxisRub amounts = axis.get();
        return sameAmount(latest.total(), amounts.total())
                && sameAmount(latest.work(), amounts.work())
                && sameAmount(latest.equip(), amounts.equip())
                && sameAmount(latest.others(), amounts.others());
    }

    private boolean hasSameLatestSum(Connection connection, long raKey, StagingRaRow source) throws SQLException {
        Map<Long, RaSumSnapshot> loaded = loadLatestRaSumsBulk(connection, List.of(raKey));
        return sameLatestSum(loaded.get(raKey), source);
    }

    private void setNullableMoney(PreparedStatement statement, int index, BigDecimal value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.DECIMAL);
            return;
        }
        statement.setBigDecimal(index, value);
    }

    private DomainRaIndexes loadDomainRaRows(Connection connection) throws SQLException {
        String sql = """
                SELECT
                    r.ra_key,
                    r.ra_org_sender,
                    r.ra_cac,
                    r.ra_period,
                    r.ra_num,
                    r.ra_type,
                    r.ra_date,
                    r.ra_arrived,
                    r.ra_arrived_date,
                    r.ra_arrived_dateFact,
                    r.ra_returned,
                    r.ra_returned_date,
                    r.ra_returnedReason,
                    r.ra_sent,
                    r.ra_sent_date,
                    s.ras_total,
                    s.ras_work,
                    s.ras_equip,
                    s.ras_others
                FROM ags.ra AS r
                LEFT JOIN ags.raSmLt AS s ON s.ras_ra = r.ra_key
                """;
        Map<CanonicalMatchKey, List<DomainRaRow>> byCanonical = new HashMap<>();
        Map<RaPeriodNumKey, List<DomainRaRow>> byPeriodNum = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                int orgSender = resultSet.getInt("ra_org_sender");
                Integer orgSenderKey = resultSet.wasNull() ? null : orgSender;
                int cac = resultSet.getInt("ra_cac");
                Integer cacKey = resultSet.wasNull() ? null : cac;
                int period = resultSet.getInt("ra_period");
                String raNum = trimToNull(resultSet.getString("ra_num"));
                CanonicalMatchKey key = new CanonicalMatchKey(orgSenderKey, cacKey, period, raNum);
                DomainRaRow row = new DomainRaRow(
                        resultSet.getLong("ra_key"),
                        orgSenderKey,
                        cacKey,
                        trimToNull(resultSet.getString("ra_type")),
                        toLocalDate(resultSet, "ra_date"),
                        trimToNull(resultSet.getString("ra_arrived")),
                        toLocalDate(resultSet, "ra_arrived_date"),
                        toLocalDate(resultSet, "ra_arrived_dateFact"),
                        trimToNull(resultSet.getString("ra_returned")),
                        toLocalDate(resultSet, "ra_returned_date"),
                        trimToNull(resultSet.getString("ra_returnedReason")),
                        trimToNull(resultSet.getString("ra_sent")),
                        toLocalDate(resultSet, "ra_sent_date"),
                        resultSet.getBigDecimal("ras_total"),
                        resultSet.getBigDecimal("ras_work"),
                        resultSet.getBigDecimal("ras_equip"),
                        resultSet.getBigDecimal("ras_others")
                );
                byCanonical.computeIfAbsent(key, ignored -> new ArrayList<>()).add(row);
                if (raNum != null) {
                    byPeriodNum.computeIfAbsent(new RaPeriodNumKey(period, raNum), ignored -> new ArrayList<>()).add(row);
                }
            }
        }
        return new DomainRaIndexes(byCanonical, byPeriodNum);
    }

    private boolean isSameAsSource(DomainRaRow domain, StagingRaRow source, ResolvedLookupKeys keys) {
        if (keys == null || keys.ogKey() == null || keys.cstapKey() == null) {
            return false;
        }
        if (!Objects.equals(domain.raOrgSender(), keys.ogKey())) {
            return false;
        }
        if (!Objects.equals(domain.raCac(), keys.cstapKey())) {
            return false;
        }
        if (!equalsNullable(domain.raType(), mapToDomainRaType(trimToNull(source.sign())))) {
            return false;
        }
        if (!equalsNullable(domain.raDate(), source.raDate())) {
            return false;
        }
        if (!equalsNullable(domain.arrived(), trimToNull(source.arrivedNum()))) {
            return false;
        }
        if (!equalsNullable(domain.arrivedDate(), source.arrivedDate())) {
            return false;
        }
        if (!equalsNullable(domain.arrivedDateFact(), source.arrivedDateFact())) {
            return false;
        }
        if (!equalsNullable(domain.returned(), trimToNull(source.returnedNum()))) {
            return false;
        }
        if (!equalsNullable(domain.returnedDate(), source.returnedDate())) {
            return false;
        }
        if (!equalsNullable(domain.returnedReason(), trimToNull(source.returnedReason()))) {
            return false;
        }
        if (!equalsNullable(domain.sent(), trimToNull(source.sendNum()))) {
            return false;
        }
        if (!equalsNullable(domain.sentDate(), source.sendDate())) {
            return false;
        }
        if (!sameAmount(domain.total(), source.ttl())) {
            return false;
        }
        if (!sameAmount(domain.work(), source.work())) {
            return false;
        }
        if (!sameAmount(domain.equip(), source.equip())) {
            return false;
        }
        return sameAmount(domain.others(), source.others());
    }

    private boolean sameAmount(BigDecimal left, BigDecimal right) {
        BigDecimal nLeft = left == null ? BigDecimal.ZERO : left;
        BigDecimal nRight = right == null ? BigDecimal.ZERO : right;
        return nLeft.compareTo(nRight) == 0;
    }

    private <T> boolean equalsNullable(T left, T right) {
        return Objects.equals(left, right);
    }

    /**
     * 1.1.1 Канонический ключ матчинга для type=5:
     * (ra_org_sender, ra_cac, ra_period, ra_num)
     * где:
     * - ra_org_sender <= ogKey (resolved sender key)
     * - ra_cac        <= cstapKey (resolved construction key)
     * - ra_period     <= periodKey (resolved period key)
     * - ra_num        <= trimToNull(rainRaNum)
     */
    private CanonicalMatchKey toCanonicalMatchKey(StagingRaRow row, ResolvedLookupKeys resolvedLookupKeys) {
        if (resolvedLookupKeys == null) {
            return null;
        }
        String raNum = trimToNull(row.raNum());
        Integer senderKey = resolvedLookupKeys.ogKey();
        Integer cacKey = resolvedLookupKeys.cstapKey();
        Integer periodKey = resolvedLookupKeys.periodKey();
        if (senderKey == null || cacKey == null || periodKey == null || raNum == null) {
            return null;
        }
        return new CanonicalMatchKey(senderKey, cacKey, periodKey, raNum);
    }

    private int validateRequiredFields(List<StagingRaRow> rows) {
        int errors = 0;
        for (StagingRaRow row : rows) {
            if (trimToNull(row.raNum()) == null) {
                errors++;
            }
        }
        return errors;
    }

    private int countUnsupportedSign(List<StagingRaRow> rows) {
        int unsupported = 0;
        for (StagingRaRow row : rows) {
            String sign = trimToNull(row.sign());
            if (sign == null) {
                continue;
            }
            if (!signCatalog().isKnown(sign)) {
                unsupported++;
            }
        }
        return unsupported;
    }

    private LocalDate periodDateOfDate(LocalDate date) {
        if (date == null) {
            return null;
        }
        if (date.getDayOfMonth() < 16) {
            return date.withDayOfMonth(15);
        }
        return date.withDayOfMonth(date.lengthOfMonth());
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean isAllowedRaSign(String sign) {
        return signCatalog().isRa(sign);
    }

    private static boolean isRcSign(String sign) {
        return signCatalog().isRc(sign);
    }

    private static RaSignCatalog signCatalog() {
        RaSignCatalog catalog = SIGN_CATALOG.get();
        return catalog != null ? catalog : RaSignCatalog.defaults();
    }

    /**
     * Excel «Признак» → доменный {@code ra_type} через {@link RaSignCatalog}.
     *
     * @param sign Excel-признак
     * @return доменный тип
     */
    private static String mapToDomainRaType(String sign) {
        return signCatalog().toDomain(sign);
    }

    /**
     * 1.3.1 Read-model для ветки изменений (аналог {@code ra_ImpNewQuRc}): парсинг {@code rainRaNum}, поиск {@code ags.ra}
     * по {@code (ra_period, ra_num)}, сопоставление с {@code ags.ra_change} по {@code (ra_period, raс_ra, raс_num)} и сверка полей со staging.
     */
    /**
     * Индекс {@code ags.ra} по (период, №) плюс {@code ra_type} по ключу — для ветки RC (§9.3.8).
     */
    private RaPeriodNumIndex loadRaKeysByPeriodAndRaNum(Connection connection) throws SQLException {
        String sql = """
                SELECT r.ra_key, r.ra_period, r.ra_num, r.ra_type
                FROM ags.ra r
                """;
        Map<PeriodRaNumKey, List<Long>> byKey = new HashMap<>();
        Map<Long, String> typeByKey = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                String raNum = trimToNull(resultSet.getString("ra_num"));
                if (raNum == null) {
                    continue;
                }
                PeriodRaNumKey key = new PeriodRaNumKey(resultSet.getInt("ra_period"), raNum);
                long raKey = resultSet.getLong("ra_key");
                byKey.computeIfAbsent(key, ignored -> new ArrayList<>()).add(raKey);
                typeByKey.put(raKey, trimToNull(resultSet.getString("ra_type")));
            }
        }
        return new RaPeriodNumIndex(byKey, typeByKey);
    }

    private Map<RcChangeMatchKey, List<DomainRcChangeRow>> loadDomainRcChangeRows(Connection connection) throws SQLException {
        String sql = "SELECT c.rac_key, c." + RC_COL_RA_FK + " AS rac_ra_fk, c." + RC_COL_NUM + " AS rac_change_num, c.ra_period, "
                + "c." + RC_COL_DATE + " AS rac_rc_date, c.ra_org_sender, c.ra_arrived, c.ra_arrived_date, c.ra_arrived_dateFact, "
                + "c.ra_returned, c.ra_returned_date, c.ra_returnedReason, c.ra_sent, c.ra_sent_date, "
                + "s." + RACS_TOTAL + " AS racs_total, s." + RACS_WORK + " AS racs_work, s." + RACS_EQUIP + " AS racs_equip, s."
                + RACS_OTHERS + " AS racs_others "
                + "FROM ags.ra_change c "
                + "LEFT JOIN ags.ra_chSmLt s ON c.rac_key = s." + RACS_FK_RAC;
        Map<RcChangeMatchKey, List<DomainRcChangeRow>> byKey = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                String changeNum = normalizeRcChangeNumKey(resultSet.getString("rac_change_num"));
                RcChangeMatchKey key = new RcChangeMatchKey(
                        resultSet.getInt("ra_period"),
                        resultSet.getLong("rac_ra_fk"),
                        changeNum
                );
                DomainRcChangeRow row = new DomainRcChangeRow(
                        resultSet.getLong("rac_key"),
                        resultSet.getLong("rac_ra_fk"),
                        changeNum,
                        resultSet.getInt("ra_period"),
                        toLocalDate(resultSet, "rac_rc_date"),
                        resultSet.getInt("ra_org_sender"),
                        trimToNull(resultSet.getString("ra_arrived")),
                        toLocalDate(resultSet, "ra_arrived_date"),
                        toLocalDate(resultSet, "ra_arrived_dateFact"),
                        trimToNull(resultSet.getString("ra_returned")),
                        toLocalDate(resultSet, "ra_returned_date"),
                        trimToNull(resultSet.getString("ra_returnedReason")),
                        trimToNull(resultSet.getString("ra_sent")),
                        toLocalDate(resultSet, "ra_sent_date"),
                        resultSet.getBigDecimal("racs_total"),
                        resultSet.getBigDecimal("racs_work"),
                        resultSet.getBigDecimal("racs_equip"),
                        resultSet.getBigDecimal("racs_others")
                );
                byKey.computeIfAbsent(key, ignored -> new ArrayList<>()).add(row);
            }
        }
        return byKey;
    }

    private static String normalizeRcChangeNumKey(String raw) {
        String t = raw == null ? "" : raw.trim();
        if (t.isEmpty()) {
            return "";
        }
        // Канонизируем числовые значения, чтобы "01" и "1" считались одним изменением.
        if (t.matches("\\d{1,9}")) {
            try {
                return String.valueOf(Long.parseLong(t));
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        return t;
    }

    private RcChangeReadModelResult buildRcChangeReadModel(
            List<StagingRaRow> rows,
            Map<Long, ResolvedLookupKeys> byRowKey,
            LookupCaches lookupCaches,
            Map<PeriodRaNumKey, List<Long>> raByPeriodAndNum,
            Map<Long, String> raTypeByKey,
            Map<RcChangeMatchKey, List<DomainRcChangeRow>> domainRcByKey,
            ReconcileContext context
    ) {
        int considered = 0;
        int parseInvalid = 0;
        int missingRcPeriod = 0;
        int missingReportPeriod = 0;
        int missingLookupForCompare = 0;
        int missingBaseRa = 0;
        int ambiguousBaseRa = 0;
        int ambiguousRac = 0;
        int categoryNew = 0;
        int categoryUnchanged = 0;
        int categoryChanged = 0;
        int oaTotal = 0;
        int oaNew = 0;
        int oaChanged = 0;
        int otherTotal = 0;
        int otherNew = 0;
        int otherChanged = 0;
        int orphanTotal = 0;
        List<RcNewApplyRow> newRows = new ArrayList<>();
        List<RcChangedApplyRow> changedRows = new ArrayList<>();
        List<Type5ReconcileErrorGrouper.ErrorHit> errorHits = new ArrayList<>();
        Map<LocalDate, Integer> periodByDate = lookupCaches.periodByDate();
        Map<Long, String> types = raTypeByKey != null ? raTypeByKey : Map.of();
        for (StagingRaRow row : rows) {
            if (!isRcSign(trimToNull(row.sign()))) {
                continue;
            }
            considered++;
            Optional<RcStagingLineParser.ParsedRcLine> parsedOpt = RcStagingLineParser.parse(row.raNum());
            if (parsedOpt.isEmpty()) {
                parseInvalid++;
                orphanTotal++;
                String detail = "Не удалось разобрать строку изменения в rain_ra_num.";
                appendRcValidationFail(context, row, "RC_PARSE_INVALID", detail);
                errorHits.add(rcErrorHit(row, Type5ReconcileErrorGrouper.PRIMARY_OTHER, null, null,
                        "RC_PARSE_INVALID", detail));
                continue;
            }
            RcStagingLineParser.ParsedRcLine parsed = parsedOpt.get();
            Integer rcPeriod = resolvePeriodKey(row.raDate(), periodByDate);
            if (rcPeriod == null) {
                missingRcPeriod++;
                orphanTotal++;
                String detail = "Не найден ключ периода по дате строки изменения.";
                appendRcValidationFail(context, row, "RC_MISSING_RC_PERIOD", detail);
                errorHits.add(rcErrorHit(row, Type5ReconcileErrorGrouper.PRIMARY_OTHER, null, null,
                        "RC_MISSING_RC_PERIOD", detail));
                continue;
            }
            Integer reportPeriodKey = resolvePeriodKey(parsed.reportDate(), periodByDate);
            if (reportPeriodKey == null) {
                missingReportPeriod++;
                orphanTotal++;
                String detail = "Не найден ключ периода по дате отчёта из строки изменения.";
                appendRcValidationFail(context, row, "RC_MISSING_REPORT_PERIOD", detail);
                errorHits.add(rcErrorHit(row, Type5ReconcileErrorGrouper.PRIMARY_OTHER, null, null,
                        "RC_MISSING_REPORT_PERIOD", detail));
                continue;
            }
            String reportNum = trimToNull(parsed.reportNumber());
            if (reportNum == null) {
                missingBaseRa++;
                orphanTotal++;
                String detail = "В строке изменения отсутствует номер базового отчёта.";
                appendRcValidationFail(context, row, "RC_MISSING_REPORT_NUM", detail);
                errorHits.add(rcErrorHit(row, Type5ReconcileErrorGrouper.PRIMARY_OTHER, null, null,
                        "RC_MISSING_REPORT_NUM", detail));
                continue;
            }
            PeriodRaNumKey raLookup = new PeriodRaNumKey(reportPeriodKey, reportNum);
            List<Long> raKeys = raByPeriodAndNum.getOrDefault(raLookup, List.of());
            if (raKeys.isEmpty()) {
                missingBaseRa++;
                orphanTotal++;
                String detail = "В домене нет RA для пары (период отчёта, ra_num) из строки изменения.";
                appendRcValidationFail(context, row, "RC_MISSING_BASE_RA", detail);
                errorHits.add(rcErrorHit(row, Type5ReconcileErrorGrouper.PRIMARY_OTHER, reportNum, null,
                        "RC_MISSING_BASE_RA", detail));
                continue;
            }
            if (raKeys.size() > 1) {
                ambiguousBaseRa++;
                orphanTotal++;
                String detail = "Найдено " + raKeys.size() + " записей ags.ra по ключу период+номер отчёта.";
                appendRcValidationFail(context, row, "RC_AMBIGUOUS_BASE_RA", detail);
                errorHits.add(rcErrorHit(row, Type5ReconcileErrorGrouper.PRIMARY_AMBIGUOUS, reportNum, null,
                        "RC_AMBIGUOUS_BASE_RA", detail));
                continue;
            }
            long raKey = raKeys.get(0);
            String baseType = types.get(raKey);
            ResolvedLookupKeys keys = byRowKey.get(row.key());
            if (keys == null || keys.ogKey() == null) {
                missingLookupForCompare++;
                if (baseType == null) {
                    orphanTotal++;
                }
                String detail = "Не разрешён отправитель (ra_org_sender / og) для строки изменения.";
                appendRcValidationFail(context, row, "RC_MISSING_LOOKUP", detail);
                String sender = trimToNull(row.sender());
                errorHits.add(rcErrorHit(
                        row,
                        Type5ReconcileErrorGrouper.PRIMARY_MISSING_SENDER,
                        sender == null ? "(пусто)" : sender,
                        baseType,
                        "RC_MISSING_LOOKUP",
                        detail
                ));
                continue;
            }
            String changeNumKey = normalizeRcChangeNumKey(String.valueOf(parsed.changeNumber()));
            RcChangeMatchKey rcKey = new RcChangeMatchKey(rcPeriod, raKey, changeNumKey);
            List<DomainRcChangeRow> racList = domainRcByKey.getOrDefault(rcKey, List.of());
            if (racList.isEmpty()) {
                categoryNew++;
                if (Type5ReconcileTreeLogger.DOMAIN_OA_OTHER.equals(baseType)) {
                    otherTotal++;
                    otherNew++;
                } else if (Type5ReconcileTreeLogger.DOMAIN_OA.equals(baseType)) {
                    oaTotal++;
                    oaNew++;
                } else {
                    orphanTotal++;
                }
                newRows.add(new RcNewApplyRow(
                        row.key(),
                        raKey,
                        rcPeriod,
                        changeNumKey,
                        row.raDate(),
                        keys.ogKey(),
                        trimToNull(row.arrivedNum()),
                        row.arrivedDate(),
                        row.arrivedDateFact(),
                        trimToNull(row.returnedNum()),
                        row.returnedDate(),
                        trimToNull(row.returnedReason()),
                        trimToNull(row.sendNum()),
                        row.sendDate(),
                        row.ttl(),
                        row.work(),
                        row.equip(),
                        row.others()
                ));
                continue;
            }
            if (racList.size() > 1) {
                ambiguousRac++;
                String detail = "Найдено " + racList.size()
                        + " записей ags.ra_change по ключу (период изменения, ra_key, № изм.).";
                appendRcValidationFail(context, row, "RC_AMBIGUOUS_RAC", detail);
                if (baseType == null) {
                    orphanTotal++;
                }
                errorHits.add(rcErrorHit(
                        row,
                        Type5ReconcileErrorGrouper.PRIMARY_AMBIGUOUS,
                        changeNumKey,
                        baseType,
                        "RC_AMBIGUOUS_RAC",
                        detail
                ));
                continue;
            }
            DomainRcChangeRow domain = racList.get(0);
            if (isRcRowMatchingStaging(domain, row, keys)) {
                categoryUnchanged++;
                if (Type5ReconcileTreeLogger.DOMAIN_OA_OTHER.equals(baseType)) {
                    otherTotal++;
                } else if (Type5ReconcileTreeLogger.DOMAIN_OA.equals(baseType)) {
                    oaTotal++;
                } else {
                    orphanTotal++;
                }
            } else {
                categoryChanged++;
                if (Type5ReconcileTreeLogger.DOMAIN_OA_OTHER.equals(baseType)) {
                    otherTotal++;
                    otherChanged++;
                } else if (Type5ReconcileTreeLogger.DOMAIN_OA.equals(baseType)) {
                    oaTotal++;
                    oaChanged++;
                } else {
                    orphanTotal++;
                }
                changedRows.add(new RcChangedApplyRow(
                        row.key(),
                        domain.racKey(),
                        domain,
                        raKey,
                        rcPeriod,
                        changeNumKey,
                        row.raDate(),
                        keys.ogKey(),
                        trimToNull(row.arrivedNum()),
                        row.arrivedDate(),
                        row.arrivedDateFact(),
                        trimToNull(row.returnedNum()),
                        row.returnedDate(),
                        trimToNull(row.returnedReason()),
                        trimToNull(row.sendNum()),
                        row.sendDate(),
                        row.ttl(),
                        row.work(),
                        row.equip(),
                        row.others()
                ));
            }
        }
        RcChangeReadModelStats stats = new RcChangeReadModelStats(
                considered,
                parseInvalid,
                missingRcPeriod,
                missingReportPeriod,
                missingLookupForCompare,
                missingBaseRa,
                ambiguousBaseRa,
                ambiguousRac,
                categoryNew,
                categoryUnchanged,
                categoryChanged
        );
        RcTreePartition treePartition = new RcTreePartition(
                oaTotal, oaNew, oaChanged,
                otherTotal, otherNew, otherChanged,
                orphanTotal
        );
        return new RcChangeReadModelResult(stats, newRows, changedRows, treePartition, List.copyOf(errorHits));
    }

    private static Type5ReconcileErrorGrouper.ErrorHit rcErrorHit(
            StagingRaRow row,
            String primary,
            String groupValue,
            String domainRaType,
            String reasonCode,
            String detail
    ) {
        String sign = trimToNullStatic(row.sign());
        return new Type5ReconcileErrorGrouper.ErrorHit(
                sign != null ? sign : "ОА изм",
                row.excelRow(),
                primary,
                groupValue,
                reasonCode,
                detail,
                domainRaType
        );
    }

    /**
     * 1.3.2 Создание `ags.ra_change` + одной версии сумм в `ags.ra_change_summ` для NEW-строк RC.
     * <p>
     * {@code ags.ra_chSmLt} является {@code VIEW}, поэтому запись всегда делается в базовую таблицу истории
     * {@code ags.ra_change_summ}.
     * </p>
     */
    private RcChangeApplyStats insertNewRcChanges(
            Connection connection, ReconcileContext context, List<RcNewApplyRow> newRows)
            throws SQLException {
        if (newRows == null || newRows.isEmpty()) {
            return new RcChangeApplyStats(0, 0);
        }

        Timestamp now = new Timestamp(System.currentTimeMillis());
        Map<RcNaturalKey, Long> keysByNatural = bulkLoadRacKeysByNatural(connection, newRows);
        // Несколько Excel-строк с одним (period, ra, № изм.) — одно ra_change; представления → ra_change_au.
        LinkedHashMap<RcNaturalKey, RcNewApplyRow> pendingInsertByNatural = new LinkedHashMap<>();
        for (RcNewApplyRow row : newRows) {
            RcNaturalKey naturalKey = toRcNaturalKey(row);
            if (!keysByNatural.containsKey(naturalKey)) {
                pendingInsertByNatural.putIfAbsent(naturalKey, row);
            }
        }
        List<RcNewApplyRow> pendingInsert = new ArrayList<>(pendingInsertByNatural.values());
        Set<RcNaturalKey> pendingInsertKeys = pendingInsertByNatural.keySet();
        int rcChangesInserted = batchInsertNewRcChanges(connection, pendingInsert, keysByNatural, now);

        Set<Long> racKeys = new HashSet<>();
        List<RcResolvedApplyRow> resolved = new ArrayList<>(newRows.size());
        boolean rowAudit = emitReconcileRowAudit(context);
        for (RcNewApplyRow row : newRows) {
            RcNaturalKey naturalKey = toRcNaturalKey(row);
            Long racKey = keysByNatural.get(naturalKey);
            if (racKey == null) {
                continue;
            }
            boolean insertedNewRc = pendingInsertKeys.contains(naturalKey)
                    && Objects.equals(pendingInsertByNatural.get(naturalKey), row);
            racKeys.add(racKey);
            resolved.add(new RcResolvedApplyRow(row, racKey, insertedNewRc));
            if (rowAudit && insertedNewRc) {
                appendRcNewCreatedAudit(context, row, racKey, true);
            } else if (rowAudit) {
                appendRcNewCreatedAudit(context, row, racKey, false);
            }
        }

        Map<Long, RaSumSnapshot> latestRcSums = loadLatestRcSumsBulk(connection, racKeys);
        String insertSumSql = """
                INSERT INTO ags.ra_change_summ (
                    %s, %s, %s, %s, %s, %s
                ) VALUES (?, ?, ?, ?, ?, ?)
                """.formatted(RACS_FK_RAC, RACS_TOTAL, RACS_WORK, RACS_EQUIP, RACS_OTHERS, RACS_DATE);

        int rcSumsInserted = 0;
        int rcSumsSkipped = 0;
        // Суммы на ra_change_summ — по одному evolve на rac_key (первая строка группы).
        Set<Long> sumEvolvedRac = new HashSet<>();
        try (PreparedStatement insertSum = connection.prepareStatement(insertSumSql)) {
            for (RcResolvedApplyRow item : resolved) {
                RcNewApplyRow row = item.row();
                if (!sumEvolvedRac.add(item.racKey())) {
                    continue;
                }
                RaSummUpsertOutcome sumOutcome = evolveRcSumsWithOutcome(
                        insertSum,
                        item.racKey(),
                        row.total(),
                        row.work(),
                        row.equip(),
                        row.others(),
                        now,
                        latestRcSums.get(item.racKey()));
                if (sumOutcome.versionInserted()) {
                    rcSumsInserted++;
                } else {
                    rcSumsSkipped++;
                }
                if (rowAudit) {
                    appendRcNewSumsAudit(context, row.stagingRowKey(), item.racKey(), row, sumOutcome);
                }
            }
            insertSum.executeBatch();
        }

        upsertRcAusFromNewRows(connection, resolved, now);
        refreshRcMirrors(connection, racKeys);

        if (rcChangesInserted != pendingInsert.size()) {
            log.warning(() -> "[Type5] RC insert count mismatch: counter=" + rcChangesInserted
                    + " pending=" + pendingInsert.size());
        }
        return new RcChangeApplyStats(rcChangesInserted, rcSumsInserted);
    }

    private int batchInsertNewRcChanges(
            Connection connection,
            List<RcNewApplyRow> pendingInsert,
            Map<RcNaturalKey, Long> keysByNatural,
            Timestamp now
    ) throws SQLException {
        if (pendingInsert.isEmpty()) {
            return 0;
        }
        String insertRcSql = """
                INSERT INTO ags.ra_change (
                    ra_period, %s, %s, %s,
                    ra_arrived, ra_arrived_date, ra_arrived_dateFact,
                    ra_returned, ra_returned_date, ra_returnedReason,
                    ra_sent, ra_sent_date,
                    ra_note_t, ra_created, ra_org_sender, ra_note
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, NULL)
                """.formatted(RC_COL_RA_FK, RC_COL_NUM, RC_COL_DATE);

        int inserted = 0;
        try (PreparedStatement insertRc = connection.prepareStatement(insertRcSql)) {
            int batchCount = 0;
            List<RcNewApplyRow> batchRows = new ArrayList<>();
            for (RcNewApplyRow row : pendingInsert) {
                bindNewRcRowInsert(insertRc, row, now);
                insertRc.addBatch();
                batchRows.add(row);
                batchCount++;
                if (batchCount >= APPLY_BATCH_SIZE) {
                    inserted += executeRcInsertBatch(connection, insertRc, batchRows, keysByNatural);
                    batchRows.clear();
                    batchCount = 0;
                }
            }
            if (batchCount > 0) {
                inserted += executeRcInsertBatch(connection, insertRc, batchRows, keysByNatural);
            }
        }
        return inserted;
    }

    /**
     * JDBC batch INSERT в {@code ags.ra_change}; ключи {@code rac_key} — post-batch lookup по натуральному ключу.
     */
    private int executeRcInsertBatch(
            Connection connection,
            PreparedStatement insertRc,
            List<RcNewApplyRow> batchRows,
            Map<RcNaturalKey, Long> keysByNatural
    ) throws SQLException {
        if (batchRows.isEmpty()) {
            return 0;
        }
        insertRc.executeBatch();
        insertRc.clearBatch();
        List<RcNaturalKey> naturalKeys = batchRows.stream().map(this::toRcNaturalKey).toList();
        Map<RcNaturalKey, Long> loaded = bulkLoadRacKeysByNaturalKeys(connection, naturalKeys);
        int found = 0;
        for (RcNaturalKey key : naturalKeys) {
            Long racKey = loaded.get(key);
            if (racKey == null) {
                throw new SQLException(
                        "RC batch insert: key not found after insert for period=" + key.period()
                                + " raFk=" + key.raFk() + " num=" + key.changeNum());
            }
            keysByNatural.put(key, racKey);
            found++;
        }
        return found;
    }

    private void bindNewRcRowInsert(PreparedStatement insertRc, RcNewApplyRow row, Timestamp now) throws SQLException {
        int idx = 1;
        insertRc.setInt(idx++, row.raPeriod());
        insertRc.setLong(idx++, row.raFk());
        insertRc.setString(idx++, row.changeNum());
        insertRc.setObject(idx++, row.rcDate());
        insertRc.setString(idx++, row.arrived());
        insertRc.setObject(idx++, row.arrivedDate());
        insertRc.setObject(idx++, row.arrivedDateFact());
        insertRc.setString(idx++, row.returned());
        insertRc.setObject(idx++, row.returnedDate());
        insertRc.setString(idx++, row.returnedReason());
        insertRc.setString(idx++, row.sent());
        insertRc.setObject(idx++, row.sentDate());
        insertRc.setTimestamp(idx++, now);
        insertRc.setInt(idx++, row.raOrgSender());
    }

    private RcNaturalKey toRcNaturalKey(RcNewApplyRow row) {
        return new RcNaturalKey(row.raPeriod(), row.raFk(), trimToNull(row.changeNum()));
    }

    private Map<RcNaturalKey, Long> bulkLoadRacKeysByNatural(Connection connection, List<RcNewApplyRow> newRows)
            throws SQLException {
        Set<RcNaturalKey> keys = new HashSet<>();
        for (RcNewApplyRow row : newRows) {
            RcNaturalKey key = toRcNaturalKey(row);
            if (key.changeNum() != null) {
                keys.add(key);
            }
        }
        return bulkLoadRacKeysByNaturalKeys(connection, keys);
    }

    private Map<RcNaturalKey, Long> bulkLoadRacKeysByNaturalKeys(
            Connection connection,
            Collection<RcNaturalKey> keys
    ) throws SQLException {
        Map<RcNaturalKey, Long> result = new HashMap<>();
        if (keys == null || keys.isEmpty()) {
            return result;
        }
        List<RcNaturalKey> list = keys.stream()
                .filter(k -> k != null && k.changeNum() != null && !k.changeNum().isBlank())
                .distinct()
                .sorted(Comparator.comparing(RcNaturalKey::period)
                        .thenComparing(RcNaturalKey::raFk)
                        .thenComparing(RcNaturalKey::changeNum))
                .toList();
        for (int offset = 0; offset < list.size(); offset += BULK_IN_CHUNK) {
            List<RcNaturalKey> chunk = list.subList(offset, Math.min(offset + BULK_IN_CHUNK, list.size()));
            String valuesClause = String.join(", ", Collections.nCopies(chunk.size(), "(?,?,?)"));
            String sql = """
                    SELECT c.ra_period, c.%s AS ra_fk, c.%s AS change_num, c.rac_key
                    FROM ags.ra_change c
                    INNER JOIN (VALUES %s) AS v(period_key, ra_fk, change_num)
                        ON c.ra_period = v.period_key AND c.%s = v.ra_fk AND c.%s = v.change_num
                    """.formatted(RC_COL_RA_FK, RC_COL_NUM, valuesClause, RC_COL_RA_FK, RC_COL_NUM);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                int idx = 1;
                for (RcNaturalKey key : chunk) {
                    statement.setInt(idx++, key.period());
                    statement.setLong(idx++, key.raFk());
                    statement.setString(idx++, key.changeNum());
                }
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        result.put(
                                new RcNaturalKey(
                                        resultSet.getInt("ra_period"),
                                        resultSet.getLong("ra_fk"),
                                        resultSet.getString("change_num")),
                                resultSet.getLong("rac_key"));
                    }
                }
            }
        }
        return result;
    }

    private record RcResolvedApplyRow(RcNewApplyRow row, long racKey, boolean insertedNewRc) {
    }

    /**
     * 1.3.3 Обновление существующих строк `ags.ra_change` + эволюция сумм в `ags.ra_change_summ` только при отличии от latest.
     */
    private RcChangeUpdateStats updateChangedRcChanges(
            Connection connection, ReconcileContext context, List<RcChangedApplyRow> changedRows)
            throws SQLException {
        if (changedRows == null || changedRows.isEmpty()) {
            return new RcChangeUpdateStats(0, 0, 0);
        }

        String updateSql = """
                UPDATE ags.ra_change
                SET
                    %s = ?,
                    ra_org_sender = ?,
                    ra_arrived = ?,
                    ra_arrived_date = ?,
                    ra_arrived_dateFact = ?,
                    ra_returned = ?,
                    ra_returned_date = ?,
                    ra_returnedReason = ?,
                    ra_sent = ?,
                    ra_sent_date = ?
                WHERE rac_key = ?
                """.formatted(RC_COL_DATE);

        int updated = 0;
        int sumsInserted = 0;
        int sumsUnchangedSkipped = 0;
        Timestamp now = new Timestamp(System.currentTimeMillis());
        boolean rowAudit = emitReconcileRowAudit(context);
        Set<Long> racKeys = new HashSet<>();
        for (RcChangedApplyRow row : changedRows) {
            racKeys.add(row.racKey());
        }
        Map<Long, RaSumSnapshot> latestRcSums = loadLatestRcSumsBulk(connection, racKeys);
        String insertSumSql = """
                INSERT INTO ags.ra_change_summ (
                    %s, %s, %s, %s, %s, %s
                ) VALUES (?, ?, ?, ?, ?, ?)
                """.formatted(RACS_FK_RAC, RACS_TOTAL, RACS_WORK, RACS_EQUIP, RACS_OTHERS, RACS_DATE);

        try (PreparedStatement updateStmt = connection.prepareStatement(updateSql);
             PreparedStatement insertSum = connection.prepareStatement(insertSumSql)) {
            int batchCount = 0;
            for (RcChangedApplyRow row : changedRows) {
                int idx = 1;
                updateStmt.setObject(idx++, row.rcDate());
                updateStmt.setInt(idx++, row.raOrgSender());
                updateStmt.setString(idx++, row.arrived());
                updateStmt.setObject(idx++, row.arrivedDate());
                updateStmt.setObject(idx++, row.arrivedDateFact());
                updateStmt.setString(idx++, row.returned());
                updateStmt.setObject(idx++, row.returnedDate());
                updateStmt.setString(idx++, row.returnedReason());
                updateStmt.setString(idx++, row.sent());
                updateStmt.setObject(idx++, row.sentDate());
                updateStmt.setLong(idx++, row.racKey());
                updateStmt.addBatch();
                batchCount++;
                if (batchCount >= APPLY_BATCH_SIZE) {
                    updated += sumBatchUpdateCounts(updateStmt.executeBatch());
                    batchCount = 0;
                }
                if (rowAudit) {
                    appendRcFieldMismatchAndUpdatedAudit(context, row.domainBefore(), row);
                }

                RaSummUpsertOutcome sumOutcome = evolveRcSumsWithOutcome(
                        insertSum, row.racKey(), row.total(), row.work(), row.equip(), row.others(), now,
                        latestRcSums.get(row.racKey()));
                if (sumOutcome.versionInserted()) {
                    sumsInserted++;
                } else {
                    sumsUnchangedSkipped++;
                }
                if (rowAudit) {
                    appendRcSumMismatchAudit(context, row, sumOutcome);
                }
            }
            if (batchCount > 0) {
                updated += sumBatchUpdateCounts(updateStmt.executeBatch());
            }
            insertSum.executeBatch();
        }

        upsertRcAusFromChangedRows(connection, changedRows, now);
        refreshRcMirrors(connection, racKeys);

        return new RcChangeUpdateStats(updated, sumsInserted, sumsUnchangedSkipped);
    }

    /** Нормализация ключа представления (письмо поступления); пусто → {@code ""}. */
    private String normalizeRcArrivedKey(String arrived) {
        String t = trimToNull(arrived);
        return t == null ? "" : t;
    }

    private void upsertRcAusFromNewRows(Connection connection, List<RcResolvedApplyRow> resolved, Timestamp now)
            throws SQLException {
        List<RcAuApplyRow> auRows = new ArrayList<>(resolved.size());
        for (RcResolvedApplyRow item : resolved) {
            RcNewApplyRow row = item.row();
            auRows.add(new RcAuApplyRow(
                    item.racKey(),
                    normalizeRcArrivedKey(row.arrived()),
                    row.arrivedDate(),
                    row.arrivedDateFact(),
                    row.returned(),
                    row.returnedDate(),
                    row.returnedReason(),
                    row.sent(),
                    row.sentDate(),
                    row.total(),
                    row.work(),
                    row.equip(),
                    row.others()
            ));
        }
        upsertRcAus(connection, auRows, now);
    }

    private void upsertRcAusFromChangedRows(Connection connection, List<RcChangedApplyRow> changedRows, Timestamp now)
            throws SQLException {
        List<RcAuApplyRow> auRows = new ArrayList<>(changedRows.size());
        for (RcChangedApplyRow row : changedRows) {
            auRows.add(new RcAuApplyRow(
                    row.racKey(),
                    normalizeRcArrivedKey(row.arrived()),
                    row.arrivedDate(),
                    row.arrivedDateFact(),
                    row.returned(),
                    row.returnedDate(),
                    row.returnedReason(),
                    row.sent(),
                    row.sentDate(),
                    row.total(),
                    row.work(),
                    row.equip(),
                    row.others()
            ));
        }
        upsertRcAus(connection, auRows, now);
    }

    /**
     * INSERT/UPDATE {@code ags.ra_change_au} по ключу {@code (racAu_rac, racAu_arrived)}.
     */
    private void upsertRcAus(Connection connection, List<RcAuApplyRow> auRows, Timestamp now) throws SQLException {
        if (auRows == null || auRows.isEmpty()) {
            return;
        }
        // Дедуп внутри batch по ключу Au (последняя Excel-строка побеждает).
        LinkedHashMap<RcAuMatchKey, RcAuApplyRow> unique = new LinkedHashMap<>();
        for (RcAuApplyRow row : auRows) {
            unique.put(new RcAuMatchKey(row.racKey(), row.arrivedKey()), row);
        }
        List<RcAuApplyRow> rows = new ArrayList<>(unique.values());
        Map<RcAuMatchKey, Long> existing = loadRacAuKeys(connection, rows);

        String insertSql = """
                INSERT INTO ags.ra_change_au (
                    racAu_rac, racAu_arrived, racAu_arrived_date, racAu_arrived_dateFact,
                    racAu_returned, racAu_returned_date, racAu_returnedReason,
                    racAu_sent, racAu_sent_date,
                    racAu_total, racAu_work, racAu_equip, racAu_others, racAu_created
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        String updateSql = """
                UPDATE ags.ra_change_au SET
                    racAu_arrived_date = ?,
                    racAu_arrived_dateFact = ?,
                    racAu_returned = ?,
                    racAu_returned_date = ?,
                    racAu_returnedReason = ?,
                    racAu_sent = ?,
                    racAu_sent_date = ?,
                    racAu_total = ?,
                    racAu_work = ?,
                    racAu_equip = ?,
                    racAu_others = ?
                WHERE racAu_key = ?
                """;

        try (PreparedStatement insertStmt = connection.prepareStatement(insertSql);
             PreparedStatement updateStmt = connection.prepareStatement(updateSql)) {
            int insertBatch = 0;
            int updateBatch = 0;
            for (RcAuApplyRow row : rows) {
                Optional<MoneyAxisRub> axis = moneyAxisRub(
                        "ra_change_au", row.racKey(), row.total(), row.work(), row.equip(), row.others());
                if (axis.isEmpty()) {
                    continue;
                }
                MoneyAxisRub amounts = axis.get();
                RcAuMatchKey key = new RcAuMatchKey(row.racKey(), row.arrivedKey());
                Long auKey = existing.get(key);
                if (auKey == null) {
                    int i = 1;
                    insertStmt.setLong(i++, row.racKey());
                    insertStmt.setString(i++, row.arrivedKey());
                    insertStmt.setObject(i++, row.arrivedDate());
                    insertStmt.setObject(i++, row.arrivedDateFact());
                    insertStmt.setString(i++, row.returned());
                    insertStmt.setObject(i++, row.returnedDate());
                    insertStmt.setString(i++, row.returnedReason());
                    insertStmt.setString(i++, row.sent());
                    insertStmt.setObject(i++, row.sentDate());
                    insertStmt.setBigDecimal(i++, amounts.total());
                    insertStmt.setBigDecimal(i++, amounts.work());
                    insertStmt.setBigDecimal(i++, amounts.equip());
                    insertStmt.setBigDecimal(i++, amounts.others());
                    insertStmt.setTimestamp(i++, now);
                    insertStmt.addBatch();
                    insertBatch++;
                    if (insertBatch >= APPLY_BATCH_SIZE) {
                        insertStmt.executeBatch();
                        insertBatch = 0;
                    }
                } else {
                    int i = 1;
                    updateStmt.setObject(i++, row.arrivedDate());
                    updateStmt.setObject(i++, row.arrivedDateFact());
                    updateStmt.setString(i++, row.returned());
                    updateStmt.setObject(i++, row.returnedDate());
                    updateStmt.setString(i++, row.returnedReason());
                    updateStmt.setString(i++, row.sent());
                    updateStmt.setObject(i++, row.sentDate());
                    updateStmt.setBigDecimal(i++, amounts.total());
                    updateStmt.setBigDecimal(i++, amounts.work());
                    updateStmt.setBigDecimal(i++, amounts.equip());
                    updateStmt.setBigDecimal(i++, amounts.others());
                    updateStmt.setLong(i++, auKey);
                    updateStmt.addBatch();
                    updateBatch++;
                    if (updateBatch >= APPLY_BATCH_SIZE) {
                        updateStmt.executeBatch();
                        updateBatch = 0;
                    }
                }
            }
            if (insertBatch > 0) {
                insertStmt.executeBatch();
            }
            if (updateBatch > 0) {
                updateStmt.executeBatch();
            }
        }
        log.info(() -> "[Type5] RC Au upsert: rows=" + rows.size());
    }

    private Map<RcAuMatchKey, Long> loadRacAuKeys(Connection connection, List<RcAuApplyRow> rows) throws SQLException {
        Map<RcAuMatchKey, Long> out = new HashMap<>();
        if (rows.isEmpty()) {
            return out;
        }
        Set<Long> racKeys = new HashSet<>();
        for (RcAuApplyRow row : rows) {
            racKeys.add(row.racKey());
        }
        List<Long> list = new ArrayList<>(racKeys);
        for (int from = 0; from < list.size(); from += BULK_IN_CHUNK) {
            int to = Math.min(from + BULK_IN_CHUNK, list.size());
            List<Long> chunk = list.subList(from, to);
            String placeholders = String.join(",", Collections.nCopies(chunk.size(), "?"));
            String sql = "SELECT racAu_key, racAu_rac, racAu_arrived FROM ags.ra_change_au WHERE racAu_rac IN ("
                    + placeholders + ")";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                int i = 1;
                for (Long racKey : chunk) {
                    ps.setLong(i++, racKey);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.put(
                                new RcAuMatchKey(rs.getLong("racAu_rac"), normalizeRcArrivedKey(rs.getString("racAu_arrived"))),
                                rs.getLong("racAu_key")
                        );
                    }
                }
            }
        }
        return out;
    }

    /**
     * Зеркало на {@code ra_change}: поля рассмотрения с Au с максимальной {@code racAu_arrived_date}
     * (при равенстве — больший {@code racAu_key}).
     */
    private void refreshRcMirrors(Connection connection, Set<Long> racKeys) throws SQLException {
        if (racKeys == null || racKeys.isEmpty()) {
            return;
        }
        List<Long> list = new ArrayList<>(racKeys);
        String updateSql = """
                UPDATE c SET
                    c.ra_arrived = a.racAu_arrived,
                    c.ra_arrived_date = a.racAu_arrived_date,
                    c.ra_arrived_dateFact = a.racAu_arrived_dateFact,
                    c.ra_returned = a.racAu_returned,
                    c.ra_returned_date = a.racAu_returned_date,
                    c.ra_returnedReason = a.racAu_returnedReason,
                    c.ra_sent = a.racAu_sent,
                    c.ra_sent_date = a.racAu_sent_date
                FROM ags.ra_change c
                INNER JOIN ags.ra_change_au a ON a.racAu_key = (
                    SELECT TOP 1 a2.racAu_key
                    FROM ags.ra_change_au a2
                    WHERE a2.racAu_rac = c.rac_key
                    ORDER BY a2.racAu_arrived_date DESC, a2.racAu_key DESC
                )
                WHERE c.rac_key = ?
                """;
        try (PreparedStatement ps = connection.prepareStatement(updateSql)) {
            int batch = 0;
            for (Long racKey : list) {
                ps.setLong(1, racKey);
                ps.addBatch();
                batch++;
                if (batch >= APPLY_BATCH_SIZE) {
                    ps.executeBatch();
                    batch = 0;
                }
            }
            if (batch > 0) {
                ps.executeBatch();
            }
        }
    }

    /**
     * 1.3.4 Эволюция сумм RC: вставить новую версию в {@code ags.ra_change_summ} только если отличается от latest.
     * Latest читается через {@code ags.ra_chSmLt} (это VIEW).
     */
    private RaSummUpsertOutcome evolveRcSumsWithOutcome(
            Connection connection,
            long racKey,
            BigDecimal total,
            BigDecimal work,
            BigDecimal equip,
            BigDecimal others,
            Timestamp now,
            RaSumSnapshot preloadedLatest
    ) throws SQLException {
        String selectLatestSumSql = """
                SELECT %s AS total, %s AS work, %s AS equip, %s AS others
                FROM ags.ra_chSmLt
                WHERE %s = ?
                """.formatted(RACS_TOTAL, RACS_WORK, RACS_EQUIP, RACS_OTHERS, RACS_FK_RAC);
        String insertSumSql = """
                INSERT INTO ags.ra_change_summ (
                    %s, %s, %s, %s, %s, %s
                ) VALUES (?, ?, ?, ?, ?, ?)
                """.formatted(RACS_FK_RAC, RACS_TOTAL, RACS_WORK, RACS_EQUIP, RACS_OTHERS, RACS_DATE);

        RaSumSnapshot latest = preloadedLatest;
        if (latest == null) {
            try (PreparedStatement selectLatest = connection.prepareStatement(selectLatestSumSql)) {
                selectLatest.setLong(1, racKey);
                try (ResultSet rs = selectLatest.executeQuery()) {
                    if (rs.next()) {
                        latest = new RaSumSnapshot(
                                rs.getBigDecimal("total"),
                                rs.getBigDecimal("work"),
                                rs.getBigDecimal("equip"),
                                rs.getBigDecimal("others"));
                    }
                }
            }
        }
        boolean hasLatest = latest != null;
        BigDecimal dbTotal = hasLatest ? latest.total() : null;
        BigDecimal dbWork = hasLatest ? latest.work() : null;
        BigDecimal dbEquip = hasLatest ? latest.equip() : null;
        BigDecimal dbOthers = hasLatest ? latest.others() : null;
        Optional<MoneyAxisRub> axis = moneyAxisRub("ra_change_summ", racKey, total, work, equip, others);
        if (axis.isEmpty()) {
            return new RaSummUpsertOutcome(false, hasLatest, dbTotal, dbWork, dbEquip, dbOthers);
        }
        MoneyAxisRub amounts = axis.get();
        if (hasLatest
                && sameAmount(dbTotal, amounts.total())
                && sameAmount(dbWork, amounts.work())
                && sameAmount(dbEquip, amounts.equip())
                && sameAmount(dbOthers, amounts.others())) {
            return new RaSummUpsertOutcome(false, true, dbTotal, dbWork, dbEquip, dbOthers);
        }
        try (PreparedStatement insertSum = connection.prepareStatement(insertSumSql)) {
            insertSum.setLong(1, racKey);
            setNullableMoney(insertSum, 2, amounts.total());
            setNullableMoney(insertSum, 3, amounts.work());
            setNullableMoney(insertSum, 4, amounts.equip());
            setNullableMoney(insertSum, 5, amounts.others());
            insertSum.setTimestamp(6, now);
            insertSum.executeUpdate();
            return new RaSummUpsertOutcome(true, hasLatest, dbTotal, dbWork, dbEquip, dbOthers);
        }
    }

    private RaSummUpsertOutcome evolveRcSumsWithOutcome(
            PreparedStatement insertSum,
            long racKey,
            BigDecimal total,
            BigDecimal work,
            BigDecimal equip,
            BigDecimal others,
            Timestamp now,
            RaSumSnapshot preloadedLatest
    ) throws SQLException {
        boolean hasLatest = preloadedLatest != null;
        BigDecimal dbTotal = hasLatest ? preloadedLatest.total() : null;
        BigDecimal dbWork = hasLatest ? preloadedLatest.work() : null;
        BigDecimal dbEquip = hasLatest ? preloadedLatest.equip() : null;
        BigDecimal dbOthers = hasLatest ? preloadedLatest.others() : null;
        Optional<MoneyAxisRub> axis = moneyAxisRub("ra_change_summ", racKey, total, work, equip, others);
        if (axis.isEmpty()) {
            return new RaSummUpsertOutcome(false, hasLatest, dbTotal, dbWork, dbEquip, dbOthers);
        }
        MoneyAxisRub amounts = axis.get();
        if (hasLatest
                && sameAmount(dbTotal, amounts.total())
                && sameAmount(dbWork, amounts.work())
                && sameAmount(dbEquip, amounts.equip())
                && sameAmount(dbOthers, amounts.others())) {
            return new RaSummUpsertOutcome(false, true, dbTotal, dbWork, dbEquip, dbOthers);
        }
        insertSum.setLong(1, racKey);
        setNullableMoney(insertSum, 2, amounts.total());
        setNullableMoney(insertSum, 3, amounts.work());
        setNullableMoney(insertSum, 4, amounts.equip());
        setNullableMoney(insertSum, 5, amounts.others());
        insertSum.setTimestamp(6, now);
        insertSum.addBatch();
        return new RaSummUpsertOutcome(true, hasLatest, dbTotal, dbWork, dbEquip, dbOthers);
    }

    /**
     * Round + AggAxis для оси Ttl/Wrk/Equ/Oth в ₽ (ADR 012). A-hard → empty (без INSERT).
     *
     * @param tableLabel метка таблицы в логе ({@code ra_summ} / {@code ra_change_summ})
     * @param rowKey     ra_key / rac_key (−1 если неизвестен)
     */
    private Optional<MoneyAxisRub> moneyAxisRub(
            String tableLabel,
            long rowKey,
            BigDecimal total,
            BigDecimal work,
            BigDecimal equip,
            BigDecimal others
    ) {
        AggAxisResult agg = AggAxis.reconcileRub(total, work, equip, others);
        if (!agg.writable()) {
            log.log(Level.WARNING,
                    "AGG_BLOCK {0} key={1} δ={2} ttl={3} work={4} equip={5} others={6}",
                    new Object[]{tableLabel, rowKey, agg.deltaBefore(), agg.ttl(), agg.wrk(), agg.equ(), agg.oth()});
            return Optional.empty();
        }
        if (agg.kind() == AggAxisKind.QUANTUM_FIX || agg.kind() == AggAxisKind.AUTHOR_FIX) {
            log.log(Level.INFO,
                    "{0} {1} key={2} δ={3} → ttl={4} work={5} equip={6} others={7}",
                    new Object[]{
                            agg.logCode(), tableLabel, rowKey, agg.deltaBefore(),
                            agg.ttl(), agg.wrk(), agg.equ(), agg.oth()
                    });
        }
        return Optional.of(new MoneyAxisRub(agg.ttl(), agg.wrk(), agg.equ(), agg.oth()));
    }

    /**
     * 1.4.1 Планирование delete-ветки RA: доменные строки, которые есть в БД, но отсутствуют в текущем источнике (staging) для exec_key.
     * <p>Delete применяется только при {@code addRa=true} и включённом флаге {@link #ENABLE_DELETES}.</p>
     */
    private RaDeletePlan planRaDeletes(
            Connection connection,
            List<StagingRaRow> rows,
            Map<Long, ResolvedLookupKeys> byRowKey
    ) throws SQLException {
        // Source set: только кондиционные строки RA-ветки (ОА/ОА прочие) с валидным canonical key.
        Set<CanonicalMatchKey> sourceKeys = new HashSet<>();
        Set<Integer> sourcePeriods = new HashSet<>();
        for (StagingRaRow row : rows) {
            String sign = trimToNull(row.sign());
            if (!isAllowedRaSign(sign)) {
                continue;
            }
            CanonicalMatchKey key = toCanonicalMatchKey(row, byRowKey.get(row.key()));
            if (key == null) {
                continue;
            }
            sourceKeys.add(key);
            sourcePeriods.add(key.raPeriod());
        }

        // Domain set, grouped by canonical key.
        Map<CanonicalMatchKey, List<DomainRaRow>> domainByKey = loadDomainRaRows(connection).byCanonical();

        List<RaExcessPlanned> excessItems = new ArrayList<>();
        int skippedAmbiguous = 0;
        for (Map.Entry<CanonicalMatchKey, List<DomainRaRow>> entry : domainByKey.entrySet()) {
            CanonicalMatchKey key = entry.getKey();
            if (!sourcePeriods.contains(key.raPeriod())) {
                continue; // out of current exec_key scope
            }
            if (sourceKeys.contains(key)) {
                continue; // present in source
            }
            List<DomainRaRow> candidates = entry.getValue();
            if (candidates.size() != 1) {
                skippedAmbiguous++;
                continue;
            }
            Integer period = key.raPeriod();
            if (period == null) {
                continue;
            }
            excessItems.add(new RaExcessPlanned(candidates.get(0).raKey(), period, key.raNum()));
        }

        return new RaDeletePlan(excessItems, skippedAmbiguous);
    }

    /**
     * 1.4.2 Планирование delete-ветки RC: доменные изменения, которые есть в БД, но отсутствуют в текущем источнике (staging) для exec_key.
     */
    private RcDeletePlan planRcDeletes(
            List<StagingRaRow> rows,
            Map<Long, ResolvedLookupKeys> byRowKey,
            LookupCaches lookupCaches,
            Map<PeriodRaNumKey, List<Long>> raByPeriodAndNum,
            Map<RcChangeMatchKey, List<DomainRcChangeRow>> domainRcByKey
    ) {
        Set<RcChangeMatchKey> sourceKeys = new HashSet<>();
        Set<Integer> rcPeriodsInSource = new HashSet<>();
        Map<LocalDate, Integer> periodByDate = lookupCaches.periodByDate();
        for (StagingRaRow row : rows) {
            if (!isRcSign(trimToNull(row.sign()))) {
                continue;
            }
            Optional<RcStagingLineParser.ParsedRcLine> parsedOpt = RcStagingLineParser.parse(row.raNum());
            if (parsedOpt.isEmpty()) {
                continue;
            }
            RcStagingLineParser.ParsedRcLine parsed = parsedOpt.get();
            Integer rcPeriod = resolvePeriodKey(row.raDate(), periodByDate);
            if (rcPeriod == null) {
                continue;
            }
            Integer reportPeriodKey = resolvePeriodKey(parsed.reportDate(), periodByDate);
            if (reportPeriodKey == null) {
                continue;
            }
            String reportNum = trimToNull(parsed.reportNumber());
            if (reportNum == null) {
                continue;
            }
            PeriodRaNumKey raLookup = new PeriodRaNumKey(reportPeriodKey, reportNum);
            List<Long> raKeys = raByPeriodAndNum.getOrDefault(raLookup, List.of());
            if (raKeys.size() != 1) {
                continue;
            }
            long raKey = raKeys.get(0);
            String changeNumKey = normalizeRcChangeNumKey(String.valueOf(parsed.changeNumber()));
            sourceKeys.add(new RcChangeMatchKey(rcPeriod, raKey, changeNumKey));
            rcPeriodsInSource.add(rcPeriod);
        }

        List<RcExcessPlanned> excessItems = new ArrayList<>();
        int skippedAmbiguous = 0;
        for (Map.Entry<RcChangeMatchKey, List<DomainRcChangeRow>> entry : domainRcByKey.entrySet()) {
            RcChangeMatchKey key = entry.getKey();
            if (!rcPeriodsInSource.contains(key.rcPeriod())) {
                continue;
            }
            if (sourceKeys.contains(key)) {
                continue;
            }
            List<DomainRcChangeRow> candidates = entry.getValue();
            if (candidates.size() != 1) {
                skippedAmbiguous++;
                continue;
            }
            DomainRcChangeRow ex = candidates.get(0);
            excessItems.add(new RcExcessPlanned(ex.racKey(), key.rcPeriod(), key.raKey(), key.changeNum()));
        }

        return new RcDeletePlan(excessItems, skippedAmbiguous);
    }

    private int applyRcDeletes(Connection connection, List<Long> racKeys) throws SQLException {
        if (racKeys == null || racKeys.isEmpty()) {
            return 0;
        }
        int deleted = 0;
        String delAus = "DELETE FROM ags.ra_change_au WHERE racAu_rac = ?";
        String delSums = "DELETE FROM ags.ra_change_summ WHERE " + RACS_FK_RAC + " = ?";
        String delRc = "DELETE FROM ags.ra_change WHERE rac_key = ?";
        try (PreparedStatement psAus = connection.prepareStatement(delAus);
             PreparedStatement psSums = connection.prepareStatement(delSums);
             PreparedStatement psRc = connection.prepareStatement(delRc)) {
            for (Long racKey : racKeys) {
                psAus.setLong(1, racKey);
                psAus.executeUpdate();
                psSums.setLong(1, racKey);
                psSums.executeUpdate();
                psRc.setLong(1, racKey);
                deleted += psRc.executeUpdate();
            }
        }
        return deleted;
    }

    private int applyRaDeletes(Connection connection, List<Long> raKeys) throws SQLException {
        if (raKeys == null || raKeys.isEmpty()) {
            return 0;
        }
        int deleted = 0;
        String delAusByRa = "DELETE a FROM ags.ra_change_au a INNER JOIN ags.ra_change c ON a.racAu_rac = c.rac_key WHERE c."
                + RC_COL_RA_FK + " = ?";
        String delRcSumsByRa = "DELETE s FROM ags.ra_change_summ s INNER JOIN ags.ra_change c ON s."
                + RACS_FK_RAC + " = c.rac_key WHERE c." + RC_COL_RA_FK + " = ?";
        String delRcByRa = "DELETE FROM ags.ra_change WHERE " + RC_COL_RA_FK + " = ?";
        String delRaSums = "DELETE FROM ags.ra_summ WHERE ras_ra = ?";
        String delRa = "DELETE FROM ags.ra WHERE ra_key = ?";
        try (PreparedStatement psAus = connection.prepareStatement(delAusByRa);
             PreparedStatement psRcSums = connection.prepareStatement(delRcSumsByRa);
             PreparedStatement psRc = connection.prepareStatement(delRcByRa);
             PreparedStatement psRaSums = connection.prepareStatement(delRaSums);
             PreparedStatement psRa = connection.prepareStatement(delRa)) {
            for (Long raKey : raKeys) {
                psAus.setLong(1, raKey);
                psAus.executeUpdate();
                psRcSums.setLong(1, raKey);
                psRcSums.executeUpdate();
                psRc.setLong(1, raKey);
                psRc.executeUpdate();
                psRaSums.setLong(1, raKey);
                psRaSums.executeUpdate();
                psRa.setLong(1, raKey);
                deleted += psRa.executeUpdate();
            }
        }
        return deleted;
    }

    private void ensureMarkerTableExists(Connection connection) throws SQLException {
        String sql = """
                IF OBJECT_ID(N'%s', N'U') IS NULL
                BEGIN
                    CREATE TABLE %s (
                        rm_key BIGINT IDENTITY(1,1) PRIMARY KEY,
                        exec_key BIGINT NOT NULL,
                        file_type INT NOT NULL,
                        step_code NVARCHAR(64) NOT NULL,
                        created_at DATETIME2 NOT NULL CONSTRAINT DF_ra_reconcile_marker_created_at DEFAULT SYSUTCDATETIME(),
                        details NVARCHAR(4000) NULL
                    );
                    CREATE UNIQUE INDEX UX_ra_reconcile_marker_exec_step
                        ON %s(exec_key, file_type, step_code);
                    CREATE INDEX IX_ra_reconcile_marker_created_at
                        ON %s(created_at);
                END
                """.formatted(MARKER_TABLE, MARKER_TABLE, MARKER_TABLE, MARKER_TABLE);
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.execute();
        }
    }

    private void maybeSimulateFailure(String stepCode) throws SQLException {
        String configured = System.getProperty(SIMULATE_FAILURE_STEP_PROP, "");
        if (configured == null || configured.isBlank()) {
            return;
        }
        if (configured.equals(stepCode)) {
            throw new SQLException("Simulated failure for " + stepCode + " (prop " + SIMULATE_FAILURE_STEP_PROP + ")");
        }
    }

    private boolean markerStepExists(Connection connection, long execKey, int fileType, String stepCode) throws SQLException {
        String sql = "SELECT 1 FROM " + MARKER_TABLE + " WHERE exec_key = ? AND file_type = ? AND step_code = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, execKey);
            ps.setInt(2, fileType);
            ps.setString(3, stepCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void markMarkerDone(Connection connection, long execKey, int fileType, String stepCode, String details) throws SQLException {
        String sql = """
                MERGE %s AS t
                USING (SELECT ? AS exec_key, ? AS file_type, ? AS step_code, ? AS details) s
                    ON t.exec_key = s.exec_key AND t.file_type = s.file_type AND t.step_code = s.step_code
                WHEN NOT MATCHED THEN
                    INSERT (exec_key, file_type, step_code, details)
                    VALUES (s.exec_key, s.file_type, s.step_code, s.details);
                """.formatted(MARKER_TABLE);

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, execKey);
            ps.setInt(2, fileType);
            ps.setString(3, stepCode);
            if (details == null) {
                ps.setNull(4, Types.VARCHAR);
            } else {
                ps.setString(4, details);
            }
            ps.execute();
        }
    }

    /**
     * Кандидаты на удаление RA: ключ + идентификаторы для row-level аудита {@code RA_EXCESS_ITEM}.
     */
    private record RaExcessPlanned(long raKey, int raPeriod, String raNum) {
    }

    private record RaDeletePlan(List<RaExcessPlanned> excessItems, int skippedAmbiguous) {
        List<Long> raKeysToDelete() {
            if (excessItems == null || excessItems.isEmpty()) {
                return List.of();
            }
            return excessItems.stream().map(RaExcessPlanned::raKey).toList();
        }

        int planned() {
            return excessItems == null ? 0 : excessItems.size();
        }
    }

    /** Кандидаты на удаление RC для row-level аудита {@code RC_EXCESS_ITEM}. */
    private record RcExcessPlanned(long racKey, int rcPeriod, long raFk, String changeNum) {
    }

    private record RcDeletePlan(List<RcExcessPlanned> excessItems, int skippedAmbiguous) {
        List<Long> racKeysToDelete() {
            if (excessItems == null || excessItems.isEmpty()) {
                return List.of();
            }
            return excessItems.stream().map(RcExcessPlanned::racKey).toList();
        }

        int planned() {
            return excessItems == null ? 0 : excessItems.size();
        }
    }

    /**
     * Сверка полей изменения с листом (как {@code rs*} в {@code ra_ImpNewQuRc}), включая суммы из {@code ra_chSmLt}.
     */
    private boolean isRcRowMatchingStaging(DomainRcChangeRow domain, StagingRaRow source, ResolvedLookupKeys keys) {
        if (!Objects.equals(domain.raOrgSender(), keys.ogKey())) {
            return false;
        }
        if (!equalsNullable(domain.rcDate(), source.raDate())) {
            return false;
        }
        if (!equalsNullable(domain.arrived(), trimToNull(source.arrivedNum()))) {
            return false;
        }
        if (!equalsNullable(domain.arrivedDate(), source.arrivedDate())) {
            return false;
        }
        if (!equalsNullable(domain.arrivedDateFact(), source.arrivedDateFact())) {
            return false;
        }
        if (!equalsNullable(domain.returned(), trimToNull(source.returnedNum()))) {
            return false;
        }
        if (!equalsNullable(domain.returnedDate(), source.returnedDate())) {
            return false;
        }
        if (!equalsNullable(domain.returnedReason(), trimToNull(source.returnedReason()))) {
            return false;
        }
        if (!equalsNullable(domain.sent(), trimToNull(source.sendNum()))) {
            return false;
        }
        if (!equalsNullable(domain.sentDate(), source.sendDate())) {
            return false;
        }
        if (!sameAmount(domain.total(), source.ttl())) {
            return false;
        }
        if (!sameAmount(domain.work(), source.work())) {
            return false;
        }
        if (!sameAmount(domain.equip(), source.equip())) {
            return false;
        }
        return sameAmount(domain.others(), source.others());
    }

    /**
     * Режим сверки type=5 в журнале (диагностика / применение).
     */
    private void appendType5ModeAuditLog(ReconcileContext context, boolean addRa) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null) {
            return;
        }
        String modeToken = addRa ? "APPLY" : "DIAGNOSTIC";
        String modeHtml = addRa
                ? "<P>Режим: <b>применение</b> (addRa=true)</P>"
                : "<P>Режим: <b>диагностика</b> (addRa=false)</P>";
        audit.append(
                AuditLogLevel.INFO,
                AuditLogScope.FILE,
                "RECONCILE_TYPE5_MODE",
                modeHtml,
                withPresentationMeta(
                        Map.of(
                                "auditId", String.valueOf(context.auditId()),
                                "execKey", String.valueOf(context.executionKey()),
                                "fileType", String.valueOf(context.fileType()),
                                "addRa", String.valueOf(addRa),
                                "mode", modeToken
                        ),
                        "INFO",
                        "BLUE",
                        "NORMAL"
                )
        );
    }

    /**
     * Дерево сверки type=5 (§9.3.8.1–9.3.8.3): каркас + списки NEW/CHANGED + группировка ошибок.
     */
    private void appendType5ReconcileTreeScaffold(
            ReconcileContext context,
            List<StagingRaRow> stagingRows,
            RaReadModelResult raRead,
            RcChangeReadModelResult rcRead,
            Map<Long, String> raTypeByKey
    ) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null) {
            return;
        }
        int stagingTotal = stagingRows == null ? 0 : stagingRows.size();
        int detailLimit = Type5ReconcileTreeLineFormatter.detailLimit(resolveStagingLogLevel(audit));
        Map<Long, StagingRaRow> stagingByKey = indexStagingByKey(stagingRows);
        Map<Long, String> types = raTypeByKey != null ? raTypeByKey : Map.of();

        Type5ReconcileTreeLogger.BranchCounts oaRaCounts =
                countRaBranchByDomain(stagingRows, raRead, Type5ReconcileTreeLogger.DOMAIN_OA);
        Type5ReconcileTreeLogger.BranchCounts otherRaCounts =
                countRaBranchByDomain(stagingRows, raRead, Type5ReconcileTreeLogger.DOMAIN_OA_OTHER);
        RcTreePartition part = rcRead.treePartition() != null ? rcRead.treePartition() : RcTreePartition.empty();

        Type5ReconcileTreeLogger.TreeCounts counts = new Type5ReconcileTreeLogger.TreeCounts(
                stagingTotal,
                buildRaBranchDetailByDomain(raRead, Type5ReconcileTreeLogger.DOMAIN_OA, oaRaCounts, detailLimit),
                buildRcBranchDetail(
                        rcRead,
                        stagingByKey,
                        types,
                        Type5ReconcileTreeLogger.DOMAIN_OA,
                        new Type5ReconcileTreeLogger.BranchCounts(part.oaTotal(), part.oaNew(), part.oaChanged()),
                        detailLimit
                ),
                buildRaBranchDetailByDomain(
                        raRead, Type5ReconcileTreeLogger.DOMAIN_OA_OTHER, otherRaCounts, detailLimit),
                buildRcBranchDetail(
                        rcRead,
                        stagingByKey,
                        types,
                        Type5ReconcileTreeLogger.DOMAIN_OA_OTHER,
                        new Type5ReconcileTreeLogger.BranchCounts(
                                part.otherTotal(), part.otherNew(), part.otherChanged()),
                        detailLimit
                ),
                buildOrphanRcBranchDetail(rcRead, part.orphanTotal(), detailLimit)
        );
        Type5ReconcileTreeLogger.appendScaffold(
                audit,
                context.auditId(),
                context.executionKey(),
                counts,
                context.addRa()
        );
    }

    private static StagingLogLevel resolveStagingLogLevel(AuditExecutionContext audit) {
        StagingLogLevel level = audit.getStagingLogLevel();
        return level != null ? level : StagingLogLevel.SUMMARY;
    }

    private static Map<Long, StagingRaRow> indexStagingByKey(List<StagingRaRow> stagingRows) {
        if (stagingRows == null || stagingRows.isEmpty()) {
            return Map.of();
        }
        Map<Long, StagingRaRow> byKey = new HashMap<>();
        for (StagingRaRow row : stagingRows) {
            byKey.put(row.key(), row);
        }
        return byKey;
    }

    private static Type5ReconcileTreeLogger.BranchDetail buildRaBranchDetailByDomain(
            RaReadModelResult raRead,
            String domainRaType,
            Type5ReconcileTreeLogger.BranchCounts counts,
            int detailLimit
    ) {
        List<String> newLines = new ArrayList<>();
        List<String> changedLines = new ArrayList<>();
        if (raRead != null && detailLimit > 0) {
            int idx = 0;
            for (NewRaRow row : raRead.newRows()) {
                if (!signCatalog().isRaForDomain(trimToNullStatic(row.stagingRow().sign()), domainRaType)) {
                    continue;
                }
                idx++;
                StagingRaRow s = row.stagingRow();
                newLines.add(Type5ReconcileTreeLineFormatter.formatRaNewLine(
                        idx,
                        s.excelRow(),
                        s.raNum(),
                        s.raDate(),
                        s.ttl(),
                        s.work(),
                        s.equip(),
                        s.others()
                ));
            }
            idx = 0;
            for (ChangedRaRow row : raRead.changedRows()) {
                if (!signCatalog().isRaForDomain(trimToNullStatic(row.stagingRow().sign()), domainRaType)) {
                    continue;
                }
                idx++;
                StagingRaRow s = row.stagingRow();
                changedLines.add(Type5ReconcileTreeLineFormatter.formatRaChangedLine(
                        idx,
                        s.excelRow(),
                        s.raNum(),
                        buildRaTreeFieldDiffs(row.domainBefore(), s, row.lookupKeys())
                ));
            }
        }
        List<Type5ReconcileErrorGrouper.ErrorHit> hits = raRead == null || raRead.errorHits() == null
                ? List.of()
                : filterRaErrorHitsByDomain(raRead.errorHits(), domainRaType);
        Type5ReconcileErrorGrouper.ErrorTree errors = Type5ReconcileErrorGrouper.group(hits, detailLimit);
        return new Type5ReconcileTreeLogger.BranchDetail(
                counts,
                Type5ReconcileTreeLineFormatter.limitLines(newLines, detailLimit),
                Type5ReconcileTreeLineFormatter.limitLines(changedLines, detailLimit),
                errors
        );
    }

    private static Type5ReconcileTreeLogger.BranchDetail buildRcBranchDetail(
            RcChangeReadModelResult rcRead,
            Map<Long, StagingRaRow> stagingByKey,
            Map<Long, String> raTypeByKey,
            String domainRaType,
            Type5ReconcileTreeLogger.BranchCounts counts,
            int detailLimit
    ) {
        List<String> newLines = new ArrayList<>();
        List<String> changedLines = new ArrayList<>();
        if (rcRead != null && detailLimit > 0) {
            int idx = 0;
            for (RcNewApplyRow row : rcRead.newRows()) {
                if (!domainRaType.equals(raTypeByKey.get(row.raFk()))) {
                    continue;
                }
                idx++;
                StagingRaRow stg = stagingByKey.get(row.stagingRowKey());
                Integer excelRow = stg != null ? stg.excelRow() : null;
                Optional<RcStagingLineParser.ParsedRcLine> parsed = RcStagingLineParser.parse(
                        stg != null ? stg.raNum() : null);
                String changeNum = row.changeNum();
                String reportNum = parsed.map(RcStagingLineParser.ParsedRcLine::reportNumber).orElse(null);
                LocalDate reportDate = parsed.map(RcStagingLineParser.ParsedRcLine::reportDate).orElse(null);
                newLines.add(Type5ReconcileTreeLineFormatter.formatRcNewLine(
                        idx,
                        excelRow,
                        changeNum,
                        reportNum,
                        reportDate,
                        row.rcDate(),
                        row.total(),
                        row.work(),
                        row.equip(),
                        row.others()
                ));
            }
            idx = 0;
            for (RcChangedApplyRow row : rcRead.changedRows()) {
                if (!domainRaType.equals(raTypeByKey.get(row.raFk()))) {
                    continue;
                }
                idx++;
                StagingRaRow stg = stagingByKey.get(row.stagingRowKey());
                Integer excelRow = stg != null ? stg.excelRow() : null;
                String hint = stg != null ? trimToNullStatic(stg.raNum()) : null;
                changedLines.add(Type5ReconcileTreeLineFormatter.formatRcChangedLine(
                        idx,
                        excelRow,
                        row.changeNum(),
                        hint,
                        buildRcTreeFieldDiffs(row.domainBefore(), row)
                ));
            }
        }
        List<Type5ReconcileErrorGrouper.ErrorHit> hits = rcRead == null || rcRead.errorHits() == null
                ? List.of()
                : Type5ReconcileErrorGrouper.filterByDomainRaType(rcRead.errorHits(), domainRaType);
        Type5ReconcileErrorGrouper.ErrorTree errors = Type5ReconcileErrorGrouper.group(hits, detailLimit);
        return new Type5ReconcileTreeLogger.BranchDetail(
                counts,
                Type5ReconcileTreeLineFormatter.limitLines(newLines, detailLimit),
                Type5ReconcileTreeLineFormatter.limitLines(changedLines, detailLimit),
                errors
        );
    }

    /**
     * Ветка RC без определённой базы + её ошибки.
     */
    private static Type5ReconcileTreeLogger.BranchDetail buildOrphanRcBranchDetail(
            RcChangeReadModelResult rcRead,
            int orphanTotal,
            int detailLimit
    ) {
        List<Type5ReconcileErrorGrouper.ErrorHit> hits = rcRead == null || rcRead.errorHits() == null
                ? List.of()
                : Type5ReconcileErrorGrouper.filterByDomainRaType(rcRead.errorHits(), null);
        Type5ReconcileErrorGrouper.ErrorTree errors = Type5ReconcileErrorGrouper.group(hits, detailLimit);
        int total = Math.max(orphanTotal, errors.totalHits());
        return new Type5ReconcileTreeLogger.BranchDetail(
                new Type5ReconcileTreeLogger.BranchCounts(total, 0, 0),
                Type5ReconcileTreeLogger.ListedBlock.empty(),
                Type5ReconcileTreeLogger.ListedBlock.empty(),
                errors
        );
    }

    private static List<Type5ReconcileTreeLineFormatter.FieldDiff> buildRaTreeFieldDiffs(
            DomainRaRow d,
            StagingRaRow s,
            ResolvedLookupKeys keys
    ) {
        List<Type5ReconcileTreeLineFormatter.FieldDiff> diffs = new ArrayList<>();
        if (d == null || s == null) {
            return diffs;
        }
        if (keys != null) {
            Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                    diffs,
                    "Отправитель",
                    formatAuditIntKey(d.raOrgSender()),
                    formatAuditIntKey(keys.ogKey()));
            Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                    diffs,
                    "Стройка",
                    formatAuditIntKey(d.raCac()),
                    formatAuditIntKey(keys.cstapKey()));
        }
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Тип", d.raType(), mapToDomainRaType(trimToNullStatic(s.sign())));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Дата", formatAuditDate(d.raDate()), formatAuditDate(s.raDate()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Поступило", d.arrived(), trimToNullStatic(s.arrivedNum()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Дата поступления", formatAuditDate(d.arrivedDate()), formatAuditDate(s.arrivedDate()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs,
                "Дата факт. поступления",
                formatAuditDate(d.arrivedDateFact()),
                formatAuditDate(s.arrivedDateFact()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Возврат", d.returned(), trimToNullStatic(s.returnedNum()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Дата возврата", formatAuditDate(d.returnedDate()), formatAuditDate(s.returnedDate()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Причина возврата", d.returnedReason(), trimToNullStatic(s.returnedReason()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Письмо направления", d.sent(), trimToNullStatic(s.sendNum()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Дата направления", formatAuditDate(d.sentDate()), formatAuditDate(s.sendDate()));
        return diffs;
    }

    private static List<Type5ReconcileTreeLineFormatter.FieldDiff> buildRcTreeFieldDiffs(
            DomainRcChangeRow d,
            RcChangedApplyRow s
    ) {
        List<Type5ReconcileTreeLineFormatter.FieldDiff> diffs = new ArrayList<>();
        if (d == null || s == null) {
            return diffs;
        }
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Дата изменения", formatAuditDate(d.rcDate()), formatAuditDate(s.rcDate()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Поступило", d.arrived(), s.arrived());
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Дата поступления", formatAuditDate(d.arrivedDate()), formatAuditDate(s.arrivedDate()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs,
                "Дата факт. поступления",
                formatAuditDate(d.arrivedDateFact()),
                formatAuditDate(s.arrivedDateFact()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(diffs, "Возврат", d.returned(), s.returned());
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Дата возврата", formatAuditDate(d.returnedDate()), formatAuditDate(s.returnedDate()));
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Причина возврата", d.returnedReason(), s.returnedReason());
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(diffs, "Письмо направления", d.sent(), s.sent());
        Type5ReconcileTreeLineFormatter.addDiffIfChanged(
                diffs, "Дата направления", formatAuditDate(d.sentDate()), formatAuditDate(s.sentDate()));
        return diffs;
    }

    private static List<Type5ReconcileErrorGrouper.ErrorHit> filterRaErrorHitsByDomain(
            List<Type5ReconcileErrorGrouper.ErrorHit> hits,
            String domainRaType
    ) {
        if (hits == null || hits.isEmpty()) {
            return List.of();
        }
        RaSignCatalog catalog = signCatalog();
        List<Type5ReconcileErrorGrouper.ErrorHit> out = new ArrayList<>();
        for (Type5ReconcileErrorGrouper.ErrorHit hit : hits) {
            if (catalog.isRaForDomain(hit.excelSign(), domainRaType)) {
                out.add(hit);
            }
        }
        return out;
    }

    /**
     * Считает NEW/CHANGED собственно RA по доменному {@code ra_type} (алиасы Excel из {@code ra_sign_map}).
     */
    private static Type5ReconcileTreeLogger.BranchCounts countRaBranchByDomain(
            List<StagingRaRow> stagingRows,
            RaReadModelResult raRead,
            String domainRaType
    ) {
        RaSignCatalog catalog = signCatalog();
        int total = 0;
        if (stagingRows != null) {
            for (StagingRaRow row : stagingRows) {
                if (catalog.isRaForDomain(trimToNullStatic(row.sign()), domainRaType)) {
                    total++;
                }
            }
        }
        if (raRead == null) {
            return new Type5ReconcileTreeLogger.BranchCounts(total, 0, 0);
        }
        int neu = 0;
        for (NewRaRow row : raRead.newRows()) {
            if (catalog.isRaForDomain(trimToNullStatic(row.stagingRow().sign()), domainRaType)) {
                neu++;
            }
        }
        int changed = 0;
        for (ChangedRaRow row : raRead.changedRows()) {
            if (catalog.isRaForDomain(trimToNullStatic(row.stagingRow().sign()), domainRaType)) {
                changed++;
            }
        }
        return new Type5ReconcileTreeLogger.BranchCounts(total, neu, changed);
    }

    /**
     * Row-level события аудита для ветки RA (1.8.11.5.1–5.7): NEW / validation / CHANGED поля и суммы / excess.
     * Все вызовы no-op при {@code context.auditExecutionContext() == null}.
     */
    /* ---- Row-level RA audit (1.8.11.5.1–5.7) ---- */

    private static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String describeMissingCanonicalParts(StagingRaRow row, ResolvedLookupKeys keys) {
        List<String> parts = new ArrayList<>();
        if (trimToNullStatic(row.raNum()) == null) {
            parts.add("нет номера отчёта");
        }
        if (keys == null) {
            parts.add("lookup не разрешён");
        } else {
            if (keys.ogKey() == null) {
                String sender = trimToNullStatic(row.sender());
                parts.add(sender == null
                        ? "нет отправителя"
                        : "отправитель «" + sender + "» не найден");
            }
            if (keys.cstapKey() == null) {
                String cst = trimToNullStatic(row.cstAgPnStr());
                parts.add(cst == null
                        ? "нет стройки"
                        : "стройка «" + cst + "» не найдена");
            }
            if (keys.periodKey() == null) {
                parts.add(row.raDate() == null
                        ? "нет даты/периода отчёта"
                        : "период по дате " + row.raDate() + " не найден");
            }
        }
        return parts.isEmpty() ? "неизвестная причина" : String.join("; ", parts);
    }

    private static String trimToNullStatic(String value) {
        if (value == null) {
            return null;
        }
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }

    private static String formatAuditDate(LocalDate d) {
        return d == null ? "—" : d.toString();
    }

    private static String formatAuditMoney(BigDecimal v) {
        if (v == null) {
            return "—";
        }
        return v.stripTrailingZeros().toPlainString();
    }

    private static String formatAuditString(String s) {
        return s == null ? "—" : escapeHtml(s);
    }

    private void appendRaValidationFail(ReconcileContext context, StagingRaRow row, String reasonCode, String detailText) {
        if (!emitValidationAnomalies(context)) {
            return;
        }
        AuditExecutionContext audit = context.auditExecutionContext();
        String html = Type5RowAnomalyFormatter.formatRaFailHtml(
                row.excelRow(),
                trimToNull(row.raNum()),
                row.raDate(),
                reasonCode,
                detailText
        );
        Map<String, String> meta = new HashMap<>();
        meta.put("auditId", String.valueOf(context.auditId()));
        meta.put("execKey", String.valueOf(context.executionKey()));
        meta.put("fileType", String.valueOf(context.fileType()));
        meta.put("stagingKey", String.valueOf(row.key()));
        if (row.excelRow() != null) {
            meta.put("rowIndex", String.valueOf(row.excelRow()));
        }
        meta.put("raNum", trimToNull(row.raNum()) == null ? "" : trimToNull(row.raNum()));
        meta.put("reason", reasonCode);
        meta.put("detail", detailText);
        audit.append(
                AuditLogLevel.WARNING,
                AuditLogScope.FILE,
                "RA_VALIDATION_FAIL",
                html,
                withPresentationMeta(meta, "WARNING", "CRIMSON", "NORMAL")
        );
    }

    private void appendRaNewCreatedAudit(
            ReconcileContext context,
            StagingRaRow source,
            ResolvedLookupKeys keys,
            long raKey,
            boolean insertedNewRow
    ) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null) {
            return;
        }
        String mode = insertedNewRow ? "Создана новая запись ags.ra" : "Запись ags.ra уже существовала (идемпотентность)";
        String html = "<P>" + mode + ": <b>ra_key=" + raKey + "</b>, staging key=" + source.key()
                + ", ra_num=<b>" + formatAuditString(trimToNull(source.raNum())) + "</b>, период="
                + (keys.periodKey() != null ? keys.periodKey() : "—")
                + ", cac=" + (keys.cstapKey() != null ? keys.cstapKey() : "—")
                + ", og=" + (keys.ogKey() != null ? keys.ogKey() : "—") + ".</P>";
        Map<String, String> meta = new HashMap<>();
        meta.put("auditId", String.valueOf(context.auditId()));
        meta.put("execKey", String.valueOf(context.executionKey()));
        meta.put("fileType", String.valueOf(context.fileType()));
        meta.put("rowIndex", String.valueOf(source.key()));
        meta.put("raKey", String.valueOf(raKey));
        meta.put("raNum", trimToNull(source.raNum()) == null ? "" : trimToNull(source.raNum()));
        meta.put("period", keys.periodKey() != null ? String.valueOf(keys.periodKey()) : "");
        meta.put("cstap", keys.cstapKey() != null ? String.valueOf(keys.cstapKey()) : "");
        meta.put("insertedNewRow", String.valueOf(insertedNewRow));
        audit.append(
                AuditLogLevel.INFO,
                AuditLogScope.FILE,
                "RA_NEW_CREATED",
                html,
                withPresentationMeta(meta, "INFO", "BLUE", "NORMAL")
        );
    }

    private void appendRaNewSumsAudit(
            ReconcileContext context,
            StagingRaRow source,
            long raKey,
            RaSummUpsertOutcome outcome
    ) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null) {
            return;
        }
        String sumsLine = "итого=" + formatAuditMoney(source.ttl()) + ", работы=" + formatAuditMoney(source.work())
                + ", оборуд.=" + formatAuditMoney(source.equip()) + ", прочие=" + formatAuditMoney(source.others());
        String html;
        if (outcome.versionInserted()) {
            html = "<P>RA суммы: добавлена новая версия в ags.ra_summ для <b>ra_key=" + raKey + "</b> (staging key="
                    + source.key() + "): " + sumsLine + ".</P>";
        } else {
            html = "<P>RA суммы: совпадают с последней версией ags.ra_summ для <b>ra_key=" + raKey
                    + "</b> (staging key=" + source.key() + "), вставка пропущена: " + sumsLine + ".</P>";
        }
        Map<String, String> meta = new HashMap<>();
        meta.put("auditId", String.valueOf(context.auditId()));
        meta.put("execKey", String.valueOf(context.executionKey()));
        meta.put("fileType", String.valueOf(context.fileType()));
        meta.put("rowIndex", String.valueOf(source.key()));
        meta.put("raKey", String.valueOf(raKey));
        meta.put("ttl", formatAuditMoney(source.ttl()));
        meta.put("work", formatAuditMoney(source.work()));
        meta.put("equip", formatAuditMoney(source.equip()));
        meta.put("others", formatAuditMoney(source.others()));
        meta.put("versionInserted", String.valueOf(outcome.versionInserted()));
        audit.append(
                AuditLogLevel.INFO,
                AuditLogScope.FILE,
                "RA_NEW_SUMS",
                html,
                withPresentationMeta(meta, "INFO", "BLUE", "NORMAL")
        );
    }

    private void appendRaFieldMismatchAndUpdatedAudit(
            ReconcileContext context,
            DomainRaRow d,
            StagingRaRow s,
            ResolvedLookupKeys keys,
            long raKey
    ) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null) {
            return;
        }
        String html = buildRaFieldMismatchUpdatedParagraphHtml(raKey, d, s, keys);
        if (html.isEmpty()) {
            return;
        }
        Map<String, String> base = new HashMap<>();
        base.put("auditId", String.valueOf(context.auditId()));
        base.put("execKey", String.valueOf(context.executionKey()));
        base.put("fileType", String.valueOf(context.fileType()));
        base.put("rowIndex", String.valueOf(s.key()));
        base.put("raKey", String.valueOf(raKey));
        base.put("fieldsTouched", listRaFieldNamesChanged(d, s, keys));
        base.put("pairedEventKey", "RA_FIELD_UPDATED");
        audit.append(
                AuditLogLevel.WARNING,
                AuditLogScope.FILE,
                "RA_FIELD_MISMATCH",
                html,
                withPresentationMeta(new HashMap<>(base), "WARNING", "CRIMSON", "NORMAL")
        );
        Map<String, String> updatedMeta = new HashMap<>(base);
        updatedMeta.put("pairedEventKey", "RA_FIELD_MISMATCH");
        updatedMeta.put("detailInEvent", "RA_FIELD_MISMATCH");
        /* Одна визуальная <P> в RA_FIELD_MISMATCH; отдельная запись для учёта eventKey 5.5 (мета + пустой HTML). */
        audit.append(
                AuditLogLevel.INFO,
                AuditLogScope.FILE,
                "RA_FIELD_UPDATED",
                "",
                withPresentationMeta(updatedMeta, "INFO", "SEA_GREEN", "NORMAL")
        );
    }

    private static String listRaFieldNamesChanged(DomainRaRow d, StagingRaRow s, ResolvedLookupKeys keys) {
        List<String> names = new ArrayList<>();
        if (keys != null) {
            if (!Objects.equals(d.raOrgSender(), keys.ogKey())) {
                names.add("ra_org_sender");
            }
            if (!Objects.equals(d.raCac(), keys.cstapKey())) {
                names.add("ra_cac");
            }
        }
        if (!Objects.equals(d.raType(), mapToDomainRaType(trimToNullStatic(s.sign())))) {
            names.add("ra_type");
        }
        if (!Objects.equals(d.raDate(), s.raDate())) {
            names.add("ra_date");
        }
        if (!Objects.equals(d.arrived(), trimToNullStatic(s.arrivedNum()))) {
            names.add("ra_arrived");
        }
        if (!Objects.equals(d.arrivedDate(), s.arrivedDate())) {
            names.add("ra_arrived_date");
        }
        if (!Objects.equals(d.arrivedDateFact(), s.arrivedDateFact())) {
            names.add("ra_arrived_dateFact");
        }
        if (!Objects.equals(d.returned(), trimToNullStatic(s.returnedNum()))) {
            names.add("ra_returned");
        }
        if (!Objects.equals(d.returnedDate(), s.returnedDate())) {
            names.add("ra_returned_date");
        }
        if (!Objects.equals(d.returnedReason(), trimToNullStatic(s.returnedReason()))) {
            names.add("ra_returnedReason");
        }
        if (!Objects.equals(d.sent(), trimToNullStatic(s.sendNum()))) {
            names.add("ra_sent");
        }
        if (!Objects.equals(d.sentDate(), s.sendDate())) {
            names.add("ra_sent_date");
        }
        return String.join(",", names);
    }

    private static String buildRaFieldMismatchUpdatedParagraphHtml(
            long raKey,
            DomainRaRow d,
            StagingRaRow s,
            ResolvedLookupKeys keys
    ) {
        List<String> segments = new ArrayList<>();
        if (keys != null) {
            addRaFieldTripleIfDiff(
                    segments,
                    "ra_org_sender",
                    formatAuditIntKey(d.raOrgSender()),
                    formatAuditIntKey(keys.ogKey()));
            addRaFieldTripleIfDiff(
                    segments,
                    "ra_cac",
                    formatAuditIntKey(d.raCac()),
                    formatAuditIntKey(keys.cstapKey()));
        }
        addRaFieldTripleIfDiff(
                segments, "ra_type", d.raType(), mapToDomainRaType(trimToNullStatic(s.sign())));
        addRaFieldTripleIfDiff(segments, "ra_date", formatAuditDate(d.raDate()), formatAuditDate(s.raDate()));
        addRaFieldTripleIfDiff(segments, "ra_arrived", d.arrived(), trimToNullStatic(s.arrivedNum()));
        addRaFieldTripleIfDiff(segments, "ra_arrived_date", formatAuditDate(d.arrivedDate()), formatAuditDate(s.arrivedDate()));
        addRaFieldTripleIfDiff(
                segments, "ra_arrived_dateFact", formatAuditDate(d.arrivedDateFact()), formatAuditDate(s.arrivedDateFact()));
        addRaFieldTripleIfDiff(segments, "ra_returned", d.returned(), trimToNullStatic(s.returnedNum()));
        addRaFieldTripleIfDiff(segments, "ra_returned_date", formatAuditDate(d.returnedDate()), formatAuditDate(s.returnedDate()));
        addRaFieldTripleIfDiff(segments, "ra_returnedReason", d.returnedReason(), trimToNullStatic(s.returnedReason()));
        addRaFieldTripleIfDiff(segments, "ra_sent", d.sent(), trimToNullStatic(s.sendNum()));
        addRaFieldTripleIfDiff(segments, "ra_sent_date", formatAuditDate(d.sentDate()), formatAuditDate(s.sendDate()));
        if (segments.isEmpty()) {
            return "";
        }
        return "<P><b>ra_key=" + raKey + "</b> (staging key=" + s.key() + "): "
                + String.join(" ", segments) + "</P>";
    }

    private static String formatAuditIntKey(Integer key) {
        return key == null ? null : String.valueOf(key);
    }

    private static void addRaFieldTripleIfDiff(List<String> segments, String label, String oldRaw, String newRaw) {
        String oldNorm = oldRaw == null || "—".equals(oldRaw) ? null : oldRaw;
        String newNorm = newRaw == null || "—".equals(newRaw) ? null : newRaw;
        if (Objects.equals(oldNorm, newNorm)) {
            return;
        }
        String oldDisp = oldRaw == null ? "—" : escapeHtml(oldRaw);
        String newDisp = newRaw == null ? "—" : escapeHtml(newRaw);
        segments.add(
                "<b>" + escapeHtml(label) + "</b>: БД <font color=\"" + HTML_CRIMSON_FIELD + "\">" + oldDisp
                        + "</font> ожид. <font color=\"" + HTML_PERU_EXPECTED + "\">" + newDisp
                        + "</font> → <font color=\"" + HTML_SEA_GREEN + "\">" + newDisp + "</font>");
    }

    private void appendRaSumMismatchAudit(
            ReconcileContext context,
            StagingRaRow source,
            long raKey,
            RaSummUpsertOutcome outcome
    ) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null) {
            return;
        }
        String html = "<P><b>ra_key=" + raKey + "</b> (staging key=" + source.key()
                + "): расхождение сумм — добавлена новая версия в ags.ra_summ. "
                + buildSumComponentDiffHtml("итого", outcome.oldTotal(), source.ttl())
                + " " + buildSumComponentDiffHtml("работы", outcome.oldWork(), source.work())
                + " " + buildSumComponentDiffHtml("оборуд.", outcome.oldEquip(), source.equip())
                + " " + buildSumComponentDiffHtml("прочие", outcome.oldOthers(), source.others())
                + "</P>";
        Map<String, String> meta = new HashMap<>();
        meta.put("auditId", String.valueOf(context.auditId()));
        meta.put("execKey", String.valueOf(context.executionKey()));
        meta.put("fileType", String.valueOf(context.fileType()));
        meta.put("rowIndex", String.valueOf(source.key()));
        meta.put("raKey", String.valueOf(raKey));
        meta.put("ttlOld", formatAuditMoney(outcome.oldTotal()));
        meta.put("ttlNew", formatAuditMoney(source.ttl()));
        meta.put("workOld", formatAuditMoney(outcome.oldWork()));
        meta.put("workNew", formatAuditMoney(source.work()));
        meta.put("equipOld", formatAuditMoney(outcome.oldEquip()));
        meta.put("equipNew", formatAuditMoney(source.equip()));
        meta.put("othersOld", formatAuditMoney(outcome.oldOthers()));
        meta.put("othersNew", formatAuditMoney(source.others()));
        audit.append(
                AuditLogLevel.WARNING,
                AuditLogScope.FILE,
                "RA_SUM_MISMATCH",
                html,
                withPresentationMeta(meta, "WARNING", "CRIMSON", "NORMAL")
        );
    }

    private static String buildSumComponentDiffHtml(String label, BigDecimal oldV, BigDecimal newV) {
        return "<b>" + escapeHtml(label) + "</b>: БД <font color=\"" + HTML_CRIMSON_FIELD + "\">"
                + formatAuditMoney(oldV) + "</font> → источник <font color=\"" + HTML_PERU_EXPECTED + "\">"
                + formatAuditMoney(newV) + "</font> <font color=\"" + HTML_SEA_GREEN + "\">(применено)</font>";
    }

    private void appendRaExcessItemsAudit(ReconcileContext context, RaDeletePlan plan) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null || plan.excessItems() == null || plan.excessItems().isEmpty()) {
            return;
        }
        for (RaExcessPlanned item : plan.excessItems()) {
            String raName = "RA № " + formatAuditString(item.raNum()) + ", период " + item.raPeriod();
            String html = "<P>Лишняя запись в домене (кандидат на удаление): <b>" + raName + "</b>, <b>ra_key="
                    + item.raKey() + "</b>.</P>";
            Map<String, String> meta = new HashMap<>();
            meta.put("auditId", String.valueOf(context.auditId()));
            meta.put("execKey", String.valueOf(context.executionKey()));
            meta.put("fileType", String.valueOf(context.fileType()));
            meta.put("rowIndex", "");
            meta.put("raKey", String.valueOf(item.raKey()));
            meta.put("raNum", item.raNum() == null ? "" : item.raNum());
            meta.put("raPeriod", String.valueOf(item.raPeriod()));
            meta.put("raName", "RA № " + (item.raNum() == null ? "" : item.raNum()) + ", период " + item.raPeriod());
            audit.append(
                    AuditLogLevel.WARNING,
                    AuditLogScope.FILE,
                    "RA_EXCESS_ITEM",
                    html,
                    withPresentationMeta(meta, "WARNING", "CRIMSON", "NORMAL")
            );
        }
    }

    /**
     * Row-level события аудита для ветки RC (1.8.11.6.1–6.7). При {@code audit == null} — без записей.
     */
    private void appendRcValidationFail(ReconcileContext context, StagingRaRow row, String reasonCode, String detailText) {
        if (!emitValidationAnomalies(context)) {
            return;
        }
        AuditExecutionContext audit = context.auditExecutionContext();
        String html = Type5RowAnomalyFormatter.formatRcFailHtml(
                row.excelRow(),
                trimToNull(row.raNum()),
                row.raDate(),
                reasonCode,
                detailText
        );
        Map<String, String> meta = new HashMap<>();
        meta.put("auditId", String.valueOf(context.auditId()));
        meta.put("execKey", String.valueOf(context.executionKey()));
        meta.put("fileType", String.valueOf(context.fileType()));
        meta.put("stagingKey", String.valueOf(row.key()));
        if (row.excelRow() != null) {
            meta.put("rowIndex", String.valueOf(row.excelRow()));
        }
        meta.put("raNum", trimToNull(row.raNum()) == null ? "" : trimToNull(row.raNum()));
        meta.put("reason", reasonCode);
        meta.put("detail", detailText);
        audit.append(
                AuditLogLevel.WARNING,
                AuditLogScope.FILE,
                "RC_VALIDATION_FAIL",
                html,
                withPresentationMeta(meta, "WARNING", "CRIMSON", "NORMAL")
        );
    }

    private void appendRcNewCreatedAudit(ReconcileContext context, RcNewApplyRow row, long racKey, boolean insertedNewRc) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null) {
            return;
        }
        String mode = insertedNewRc ? "Создана новая запись ags.ra_change" : "Запись ags.ra_change уже существовала (идемпотентность)";
        String html = "<P>" + mode + ": <b>rac_key=" + racKey + "</b>, staging key=" + row.stagingRowKey()
                + ", ra_key=" + row.raFk() + ", период изменения=" + row.raPeriod() + ", № изм.=<b>"
                + formatAuditString(trimToNull(row.changeNum())) + "</b>.</P>";
        Map<String, String> meta = new HashMap<>();
        meta.put("auditId", String.valueOf(context.auditId()));
        meta.put("execKey", String.valueOf(context.executionKey()));
        meta.put("fileType", String.valueOf(context.fileType()));
        meta.put("rowIndex", String.valueOf(row.stagingRowKey()));
        meta.put("racKey", String.valueOf(racKey));
        meta.put("raKey", String.valueOf(row.raFk()));
        meta.put("period", String.valueOf(row.raPeriod()));
        meta.put("num", row.changeNum() == null ? "" : row.changeNum());
        meta.put("insertedNewRc", String.valueOf(insertedNewRc));
        audit.append(
                AuditLogLevel.INFO,
                AuditLogScope.FILE,
                "RC_NEW_CREATED",
                html,
                withPresentationMeta(meta, "INFO", "BLUE", "NORMAL")
        );
    }

    private void appendRcNewSumsAudit(
            ReconcileContext context,
            long stagingRowKey,
            long racKey,
            RcNewApplyRow row,
            RaSummUpsertOutcome outcome
    ) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null) {
            return;
        }
        String sumsLine = "итого=" + formatAuditMoney(row.total()) + ", работы=" + formatAuditMoney(row.work())
                + ", оборуд.=" + formatAuditMoney(row.equip()) + ", прочие=" + formatAuditMoney(row.others());
        String html;
        if (outcome.versionInserted()) {
            html = "<P>RC суммы: добавлена новая версия в ags.ra_change_summ для <b>rac_key=" + racKey
                    + "</b> (staging key=" + stagingRowKey + "): " + sumsLine + ".</P>";
        } else {
            html = "<P>RC суммы: совпадают с последней версией для <b>rac_key=" + racKey + "</b> (staging key="
                    + stagingRowKey + "), вставка пропущена: " + sumsLine + ".</P>";
        }
        Map<String, String> meta = new HashMap<>();
        meta.put("auditId", String.valueOf(context.auditId()));
        meta.put("execKey", String.valueOf(context.executionKey()));
        meta.put("fileType", String.valueOf(context.fileType()));
        meta.put("rowIndex", String.valueOf(stagingRowKey));
        meta.put("racKey", String.valueOf(racKey));
        meta.put("raKey", String.valueOf(row.raFk()));
        meta.put("ttl", formatAuditMoney(row.total()));
        meta.put("work", formatAuditMoney(row.work()));
        meta.put("equip", formatAuditMoney(row.equip()));
        meta.put("others", formatAuditMoney(row.others()));
        meta.put("versionInserted", String.valueOf(outcome.versionInserted()));
        audit.append(
                AuditLogLevel.INFO,
                AuditLogScope.FILE,
                "RC_NEW_SUMS",
                html,
                withPresentationMeta(meta, "INFO", "BLUE", "NORMAL")
        );
    }

    private void appendRcFieldMismatchAndUpdatedAudit(ReconcileContext context, DomainRcChangeRow d, RcChangedApplyRow row) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null) {
            return;
        }
        String html = buildRcFieldMismatchUpdatedParagraphHtml(row.racKey(), row.stagingRowKey(), d, row);
        if (html.isEmpty()) {
            return;
        }
        Map<String, String> base = new HashMap<>();
        base.put("auditId", String.valueOf(context.auditId()));
        base.put("execKey", String.valueOf(context.executionKey()));
        base.put("fileType", String.valueOf(context.fileType()));
        base.put("rowIndex", String.valueOf(row.stagingRowKey()));
        base.put("racKey", String.valueOf(row.racKey()));
        base.put("raKey", String.valueOf(row.raFk()));
        base.put("fieldsTouched", listRcFieldNamesChanged(d, row));
        base.put("pairedEventKey", "RC_FIELD_UPDATED");
        audit.append(
                AuditLogLevel.WARNING,
                AuditLogScope.FILE,
                "RC_FIELD_MISMATCH",
                html,
                withPresentationMeta(new HashMap<>(base), "WARNING", "CRIMSON", "NORMAL")
        );
        Map<String, String> updatedMeta = new HashMap<>(base);
        updatedMeta.put("pairedEventKey", "RC_FIELD_MISMATCH");
        updatedMeta.put("detailInEvent", "RC_FIELD_MISMATCH");
        audit.append(
                AuditLogLevel.INFO,
                AuditLogScope.FILE,
                "RC_FIELD_UPDATED",
                "",
                withPresentationMeta(updatedMeta, "INFO", "SEA_GREEN", "NORMAL")
        );
    }

    private static String listRcFieldNamesChanged(DomainRcChangeRow d, RcChangedApplyRow s) {
        List<String> names = new ArrayList<>();
        if (!Objects.equals(d.rcDate(), s.rcDate())) {
            names.add("rac_rc_date");
        }
        if (d.raOrgSender() != s.raOrgSender()) {
            names.add("ra_org_sender");
        }
        if (!Objects.equals(d.arrived(), s.arrived())) {
            names.add("ra_arrived");
        }
        if (!Objects.equals(d.arrivedDate(), s.arrivedDate())) {
            names.add("ra_arrived_date");
        }
        if (!Objects.equals(d.arrivedDateFact(), s.arrivedDateFact())) {
            names.add("ra_arrived_dateFact");
        }
        if (!Objects.equals(d.returned(), s.returned())) {
            names.add("ra_returned");
        }
        if (!Objects.equals(d.returnedDate(), s.returnedDate())) {
            names.add("ra_returned_date");
        }
        if (!Objects.equals(d.returnedReason(), s.returnedReason())) {
            names.add("ra_returnedReason");
        }
        if (!Objects.equals(d.sent(), s.sent())) {
            names.add("ra_sent");
        }
        if (!Objects.equals(d.sentDate(), s.sentDate())) {
            names.add("ra_sent_date");
        }
        return String.join(",", names);
    }

    private static String buildRcFieldMismatchUpdatedParagraphHtml(
            long racKey,
            long stagingKey,
            DomainRcChangeRow d,
            RcChangedApplyRow s
    ) {
        List<String> segments = new ArrayList<>();
        addRaFieldTripleIfDiff(segments, "rac_rc_date", formatAuditDate(d.rcDate()), formatAuditDate(s.rcDate()));
        addRaFieldTripleIfDiff(
                segments, "ra_org_sender", String.valueOf(d.raOrgSender()), String.valueOf(s.raOrgSender()));
        addRaFieldTripleIfDiff(segments, "ra_arrived", d.arrived(), s.arrived());
        addRaFieldTripleIfDiff(segments, "ra_arrived_date", formatAuditDate(d.arrivedDate()), formatAuditDate(s.arrivedDate()));
        addRaFieldTripleIfDiff(
                segments, "ra_arrived_dateFact", formatAuditDate(d.arrivedDateFact()), formatAuditDate(s.arrivedDateFact()));
        addRaFieldTripleIfDiff(segments, "ra_returned", d.returned(), s.returned());
        addRaFieldTripleIfDiff(segments, "ra_returned_date", formatAuditDate(d.returnedDate()), formatAuditDate(s.returnedDate()));
        addRaFieldTripleIfDiff(segments, "ra_returnedReason", d.returnedReason(), s.returnedReason());
        addRaFieldTripleIfDiff(segments, "ra_sent", d.sent(), s.sent());
        addRaFieldTripleIfDiff(segments, "ra_sent_date", formatAuditDate(d.sentDate()), formatAuditDate(s.sentDate()));
        if (segments.isEmpty()) {
            return "";
        }
        return "<P><b>rac_key=" + racKey + "</b> (staging key=" + stagingKey + ", ra_key=" + s.raFk() + "): "
                + String.join(" ", segments) + "</P>";
    }

    private void appendRcSumMismatchAudit(ReconcileContext context, RcChangedApplyRow row, RaSummUpsertOutcome outcome) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null) {
            return;
        }
        String html = "<P><b>rac_key=" + row.racKey() + "</b> (staging key=" + row.stagingRowKey() + ", ra_key="
                + row.raFk() + "): расхождение сумм RC — добавлена новая версия в ags.ra_change_summ. "
                + buildSumComponentDiffHtml("итого", outcome.oldTotal(), row.total())
                + " " + buildSumComponentDiffHtml("работы", outcome.oldWork(), row.work())
                + " " + buildSumComponentDiffHtml("оборуд.", outcome.oldEquip(), row.equip())
                + " " + buildSumComponentDiffHtml("прочие", outcome.oldOthers(), row.others())
                + "</P>";
        Map<String, String> meta = new HashMap<>();
        meta.put("auditId", String.valueOf(context.auditId()));
        meta.put("execKey", String.valueOf(context.executionKey()));
        meta.put("fileType", String.valueOf(context.fileType()));
        meta.put("rowIndex", String.valueOf(row.stagingRowKey()));
        meta.put("racKey", String.valueOf(row.racKey()));
        meta.put("raKey", String.valueOf(row.raFk()));
        meta.put("ttlOld", formatAuditMoney(outcome.oldTotal()));
        meta.put("ttlNew", formatAuditMoney(row.total()));
        meta.put("workOld", formatAuditMoney(outcome.oldWork()));
        meta.put("workNew", formatAuditMoney(row.work()));
        meta.put("equipOld", formatAuditMoney(outcome.oldEquip()));
        meta.put("equipNew", formatAuditMoney(row.equip()));
        meta.put("othersOld", formatAuditMoney(outcome.oldOthers()));
        meta.put("othersNew", formatAuditMoney(row.others()));
        audit.append(
                AuditLogLevel.WARNING,
                AuditLogScope.FILE,
                "RC_SUM_MISMATCH",
                html,
                withPresentationMeta(meta, "WARNING", "CRIMSON", "NORMAL")
        );
    }

    private void appendRcExcessItemsAudit(ReconcileContext context, RcDeletePlan plan) {
        AuditExecutionContext audit = context.auditExecutionContext();
        if (audit == null || plan.excessItems() == null || plan.excessItems().isEmpty()) {
            return;
        }
        for (RcExcessPlanned item : plan.excessItems()) {
            String rcName = "Изм. № " + formatAuditString(item.changeNum()) + ", ra_key=" + item.raFk()
                    + ", период " + item.rcPeriod();
            String html = "<P>Лишнее изменение в домене (кандидат на удаление): <b>" + rcName + "</b>, <b>rac_key="
                    + item.racKey() + "</b>.</P>";
            Map<String, String> meta = new HashMap<>();
            meta.put("auditId", String.valueOf(context.auditId()));
            meta.put("execKey", String.valueOf(context.executionKey()));
            meta.put("fileType", String.valueOf(context.fileType()));
            meta.put("rowIndex", "");
            meta.put("racKey", String.valueOf(item.racKey()));
            meta.put("raKey", String.valueOf(item.raFk()));
            meta.put("rcPeriod", String.valueOf(item.rcPeriod()));
            meta.put("changeNum", item.changeNum() == null ? "" : item.changeNum());
            meta.put("rcName", "Изм. № " + (item.changeNum() == null ? "" : item.changeNum()) + ", ra_key="
                    + item.raFk() + ", период " + item.rcPeriod());
            audit.append(
                    AuditLogLevel.WARNING,
                    AuditLogScope.FILE,
                    "RC_EXCESS_ITEM",
                    html,
                    withPresentationMeta(meta, "WARNING", "CRIMSON", "NORMAL")
            );
        }
    }

    private static Map<String, String> withPresentationMeta(
            Map<String, String> meta,
            String messageType,
            String colorHint,
            String emphasis
    ) {
        Map<String, String> enriched = new HashMap<>();
        if (meta != null) {
            enriched.putAll(meta);
        }
        enriched.put("messageType", messageType);
        enriched.put("colorHint", colorHint);
        enriched.put("emphasis", emphasis);
        return enriched;
    }

    /**
     * Собирает структурированные счётчики для {@link ReconcileResult#type5AuditCounters()} (meta в журнале аудита).
     */
    private static Type5ReconcileAuditCounters buildType5ReconcileAuditCounters(
            RaReadModelStats readModelStats,
            RcChangeReadModelStats rcReadStats,
            int raInserted,
            int raUpdated,
            int raUnchanged,
            int raDeleted,
            int rcInserted,
            int rcUpdated,
            int rcDeleted,
            int raSumInserted,
            int rcSumsInserted,
            int rcSumsInsertedChanged
    ) {
        int rcInvalid = rcReadStats.rcParseInvalid()
                + rcReadStats.rcMissingRcPeriod()
                + rcReadStats.rcMissingReportPeriod()
                + rcReadStats.rcMissingLookupForCompare()
                + rcReadStats.rcMissingBaseRa();
        int rcAmbiguous = rcReadStats.rcAmbiguousBaseRa() + rcReadStats.rcAmbiguousRac();
        Type5ReconcileAuditCounters.MatchStats match = new Type5ReconcileAuditCounters.MatchStats(
                readModelStats.categoryNew(),
                readModelStats.categoryChanged(),
                readModelStats.categoryUnchanged(),
                readModelStats.categoryInvalid(),
                readModelStats.categoryAmbiguous(),
                rcReadStats.rcCategoryNew(),
                rcReadStats.rcCategoryChanged(),
                rcReadStats.rcCategoryUnchanged(),
                rcInvalid,
                rcAmbiguous
        );
        int sumTotal = raSumInserted + rcSumsInserted + rcSumsInsertedChanged;
        Type5ReconcileAuditCounters.ApplyStats apply = new Type5ReconcileAuditCounters.ApplyStats(
                raInserted,
                raUpdated,
                raUnchanged,
                raDeleted,
                rcInserted,
                rcUpdated,
                rcReadStats.rcCategoryUnchanged(),
                rcDeleted,
                sumTotal
        );
        return new Type5ReconcileAuditCounters(match, apply);
    }

    private String formatCounters(
            int stagingRows,
            int inserted,
            int updated,
            int unchanged,
            int skipped,
            int unsupportedSign,
            int errors,
            CanonicalKeyStats canonicalKeyStats,
            LookupResolutionStats lookupStats,
            RaReadModelStats readModelStats,
            RcChangeReadModelStats rcReadStats,
            boolean applyRequested,
            boolean applyBlocked,
            boolean dryRun,
            int sumInserted,
            int sumUnchangedSkipped
    ) {
        return "stagingRows=" + stagingRows
                + ", inserted=" + inserted
                + ", updated=" + updated
                + ", unchanged=" + unchanged
                + ", skipped=" + skipped
                + ", skippedUnsupportedSign=" + unsupportedSign
                + ", canonicalKeyValid=" + canonicalKeyStats.validKeyRows()
                + ", canonicalKeyInvalid=" + canonicalKeyStats.invalidKeyRows()
                + ", lookupResolvedAll=" + lookupStats.resolvedAll()
                + ", lookupMissingPeriod=" + lookupStats.missingPeriod()
                + ", lookupMissingCstap=" + lookupStats.missingCstap()
                + ", lookupMissingOg=" + lookupStats.missingOg()
                + ", lookupAmbiguous(period/cstap/og)=" + lookupStats.ambiguousPeriod()
                + "/" + lookupStats.ambiguousCstap()
                + "/" + lookupStats.ambiguousOg()
                + ", matchRowsConsidered=" + readModelStats.considered()
                + ", matchFilteredSign=" + readModelStats.filteredSign()
                + ", matchInvalid=" + readModelStats.invalid()
                + ", matchMissing=" + readModelStats.missing()
                + ", matchAmbiguous=" + readModelStats.ambiguous()
                + ", matchSingle=" + readModelStats.matchedSingle()
                + ", matchUnchanged=" + readModelStats.unchanged()
                + ", matchChanged=" + readModelStats.changed()
                + ", matchCategoryNEW=" + readModelStats.categoryNew()
                + ", matchCategoryCHANGED=" + readModelStats.categoryChanged()
                + ", matchCategoryUNCHANGED=" + readModelStats.categoryUnchanged()
                + ", matchCategoryAMBIGUOUS=" + readModelStats.categoryAmbiguous()
                + ", matchCategoryINVALID=" + readModelStats.categoryInvalid()
                + ", rowsEligible=" + readModelStats.rowsEligible()
                + ", rowsRejected=" + readModelStats.rowsRejected()
                + ", rejectedByReason(filteredToRc)=" + readModelStats.rejectedFilteredToRc()
                + ", rejectedByReason(invalidCanonical)=" + readModelStats.rejectedInvalidCanonical()
                + ", rejectedByReason(disallowedSign)=" + readModelStats.rejectedDisallowedSign()
                + ", rejectedByReason(ambiguous)=" + readModelStats.rejectedAmbiguous()
                + ", rcRowsConsidered=" + rcReadStats.rcRowsConsidered()
                + ", rcParseInvalid=" + rcReadStats.rcParseInvalid()
                + ", rcMissingRcPeriod=" + rcReadStats.rcMissingRcPeriod()
                + ", rcMissingReportPeriod=" + rcReadStats.rcMissingReportPeriod()
                + ", rcMissingLookupForCompare=" + rcReadStats.rcMissingLookupForCompare()
                + ", rcMissingBaseRa=" + rcReadStats.rcMissingBaseRa()
                + ", rcAmbiguousBaseRa=" + rcReadStats.rcAmbiguousBaseRa()
                + ", rcAmbiguousRac=" + rcReadStats.rcAmbiguousRac()
                + ", rcCategoryNEW=" + rcReadStats.rcCategoryNew()
                + ", rcCategoryUNCHANGED=" + rcReadStats.rcCategoryUnchanged()
                + ", rcCategoryCHANGED=" + rcReadStats.rcCategoryChanged()
                + ", applyRequested=" + applyRequested
                + ", applyBlocked=" + applyBlocked
                + ", dryRun=" + dryRun
                + ", summInserted=" + sumInserted
                + ", summUnchangedSkipped=" + sumUnchangedSkipped
                + ", errors=" + errors;
    }

    private MissingLookupDiagnostics buildMissingLookupDiagnostics(
            List<StagingRaRow> rows,
            Map<Long, ResolvedLookupKeys> byRowKey
    ) {
        Map<String, Integer> missingSenders = new HashMap<>();
        Map<String, Integer> missingCst = new HashMap<>();
        Map<String, Integer> missingPeriod = new HashMap<>();
        for (StagingRaRow row : rows) {
            ResolvedLookupKeys keys = byRowKey.get(row.key());
            if (keys == null) {
                continue;
            }
            if (keys.ogKey() == null) {
                addCount(missingSenders, trimToNull(row.sender()));
            }
            if (keys.cstapKey() == null) {
                addCount(missingCst, trimToNull(row.cstAgPnStr()));
            }
            if (keys.periodKey() == null) {
                addCount(missingPeriod, row.raDate() != null ? row.raDate().toString() : null);
            }
        }
        return new MissingLookupDiagnostics(
                topN(missingSenders, 12),
                topN(missingCst, 12),
                topN(missingPeriod, 12)
        );
    }

    private void addCount(Map<String, Integer> counts, String raw) {
        String key = raw == null ? "(null)" : raw;
        counts.put(key, counts.getOrDefault(key, 0) + 1);
    }

    private Map<String, Integer> topN(Map<String, Integer> source, int limit) {
        Map<String, Integer> result = new LinkedHashMap<>();
        source.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(limit)
                .forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        return result;
    }

    private String formatMissingDetails(MissingLookupDiagnostics diagnostics) {
        return "Нет отправителя: " + formatNameCounts(diagnostics.missingSenders())
                + "; Нет стройки: " + formatNameCounts(diagnostics.missingCstCodes())
                + "; Нет периода: " + formatNameCounts(diagnostics.missingRaDates());
    }

    private String formatNameCounts(Map<String, Integer> counts) {
        if (counts.isEmpty()) {
            return "0";
        }
        StringBuilder builder = new StringBuilder("[");
        boolean first = true;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (!first) {
                builder.append("; ");
            }
            builder.append(entry.getKey()).append(" x").append(entry.getValue());
            first = false;
        }
        builder.append("]");
        return builder.toString();
    }

    /**
     * Минимальный срез staging-строки для начального reconcile-каркаса.
     */
    private record StagingRaRow(
            long key,
            Integer excelRow,
            String raNum,
            LocalDate raDate,
            String cstAgPnStr,
            String sender,
            String sign,
            BigDecimal ttl,
            BigDecimal work,
            BigDecimal equip,
            BigDecimal others,
            String arrivedNum,
            LocalDate arrivedDate,
            LocalDate arrivedDateFact,
            String returnedNum,
            LocalDate returnedDate,
            String returnedReason,
            String sendNum,
            LocalDate sendDate
    ) {
    }

    private record CanonicalMatchKey(
            Integer raOrgSender,
            Integer raCac,
            Integer raPeriod,
            String raNum
    ) {
    }

    private record CanonicalKeyStats(int validKeyRows, int invalidKeyRows) {
    }

    private record LookupCacheLoadResult(Map<String, Integer> values, int ambiguousCount) {
    }

    private record LookupCaches(
            Map<LocalDate, Integer> periodByDate,
            Map<String, Integer> cstapByCode,
            Map<String, Integer> ogByName,
            int periodAmbiguous,
            int cstapAmbiguous,
            int ogAmbiguous
    ) {
    }

    private record LookupResolutionStats(
            int resolvedAll,
            int missingPeriod,
            int missingCstap,
            int missingOg,
            int ambiguousPeriod,
            int ambiguousCstap,
            int ambiguousOg
    ) {
    }

    private record LookupResolutionResult(
            LookupResolutionStats stats,
            Map<Long, ResolvedLookupKeys> byRowKey
    ) {
    }

    private record ResolvedLookupKeys(
            Integer periodKey,
            Integer cstapKey,
            Integer ogKey
    ) {
    }

    /** Индексы доменных RA: канонический 4-ключ и unique {@code (period, num)}. */
    private record DomainRaIndexes(
            Map<CanonicalMatchKey, List<DomainRaRow>> byCanonical,
            Map<RaPeriodNumKey, List<DomainRaRow>> byPeriodNum
    ) {
    }

    private record DomainRaRow(
            long raKey,
            Integer raOrgSender,
            Integer raCac,
            String raType,
            LocalDate raDate,
            String arrived,
            LocalDate arrivedDate,
            LocalDate arrivedDateFact,
            String returned,
            LocalDate returnedDate,
            String returnedReason,
            String sent,
            LocalDate sentDate,
            BigDecimal total,
            BigDecimal work,
            BigDecimal equip,
            BigDecimal others
    ) {
    }

    /** Ключ поиска {@code ags.ra} для ветки RC: только период отчёта и {@code ra_num} (как в {@code ra_ImpNewQuRc}). */
    private record PeriodRaNumKey(int raPeriod, String raNum) {
    }

    /** Ключ строки {@code ags.ra_change}: период изменения, родительский {@code ra_key}, номер изменения. */
    private record RcChangeMatchKey(int rcPeriod, long raKey, String changeNum) {
    }

    /**
     * Строка {@code ags.ra_change} с последними суммами из {@code ags.ra_chSmLt} (как в {@code ra_ImpNewQuRc}).
     */
    private record DomainRcChangeRow(
            long racKey,
            long raFk,
            String changeNum,
            int raPeriod,
            LocalDate rcDate,
            int raOrgSender,
            String arrived,
            LocalDate arrivedDate,
            LocalDate arrivedDateFact,
            String returned,
            LocalDate returnedDate,
            String returnedReason,
            String sent,
            LocalDate sentDate,
            BigDecimal total,
            BigDecimal work,
            BigDecimal equip,
            BigDecimal others
    ) {
    }

    /** Статистика read-model ветки изменений (1.3.1), без записи в БД. */
    private record RcChangeReadModelStats(
            int rcRowsConsidered,
            int rcParseInvalid,
            int rcMissingRcPeriod,
            int rcMissingReportPeriod,
            int rcMissingLookupForCompare,
            int rcMissingBaseRa,
            int rcAmbiguousBaseRa,
            int rcAmbiguousRac,
            int rcCategoryNew,
            int rcCategoryUnchanged,
            int rcCategoryChanged
    ) {
    }

    /** Результат построения RC read-model: статистика + списки + разбиение для дерева лога (§9.3.8). */
    private record RcChangeReadModelResult(
            RcChangeReadModelStats stats,
            List<RcNewApplyRow> newRows,
            List<RcChangedApplyRow> changedRows,
            RcTreePartition treePartition,
            List<Type5ReconcileErrorGrouper.ErrorHit> errorHits
    ) {
    }

    /**
     * Разбиение RC по {@code ra_type} базы для дерева сверки.
     */
    private record RcTreePartition(
            int oaTotal,
            int oaNew,
            int oaChanged,
            int otherTotal,
            int otherNew,
            int otherChanged,
            int orphanTotal
    ) {
        static RcTreePartition empty() {
            return new RcTreePartition(0, 0, 0, 0, 0, 0, 0);
        }
    }

    /** Индекс ключей {@code ags.ra} и типов для классификации изменений. */
    private record RaPeriodNumIndex(
            Map<PeriodRaNumKey, List<Long>> byPeriodAndNum,
            Map<Long, String> raTypeByKey
    ) {
    }

    /** Модель строки RC, которая относится к категории NEW и будет создана в {@code ags.ra_change}. */
    private record RcNewApplyRow(
            long stagingRowKey,
            long raFk,
            int raPeriod,
            String changeNum,
            LocalDate rcDate,
            int raOrgSender,
            String arrived,
            LocalDate arrivedDate,
            LocalDate arrivedDateFact,
            String returned,
            LocalDate returnedDate,
            String returnedReason,
            String sent,
            LocalDate sentDate,
            BigDecimal total,
            BigDecimal work,
            BigDecimal equip,
            BigDecimal others
    ) {
    }

    /** Модель строки RC, которая относится к категории CHANGED и будет обновлена в {@code ags.ra_change}. */
    private record RcChangedApplyRow(
            long stagingRowKey,
            long racKey,
            DomainRcChangeRow domainBefore,
            long raFk,
            int raPeriod,
            String changeNum,
            LocalDate rcDate,
            int raOrgSender,
            String arrived,
            LocalDate arrivedDate,
            LocalDate arrivedDateFact,
            String returned,
            LocalDate returnedDate,
            String returnedReason,
            String sent,
            LocalDate sentDate,
            BigDecimal total,
            BigDecimal work,
            BigDecimal equip,
            BigDecimal others
    ) {
    }

    /** Ключ представления RC: изменение + письмо поступления ({@code racAu_arrived}). */
    private record RcAuMatchKey(long racKey, String arrivedKey) {
    }

    /** Данные для upsert {@code ags.ra_change_au}. */
    private record RcAuApplyRow(
            long racKey,
            String arrivedKey,
            LocalDate arrivedDate,
            LocalDate arrivedDateFact,
            String returned,
            LocalDate returnedDate,
            String returnedReason,
            String sent,
            LocalDate sentDate,
            BigDecimal total,
            BigDecimal work,
            BigDecimal equip,
            BigDecimal others
    ) {
    }

    /** Счётчики apply-операций для RC (1.3.2). */
    private record RcChangeApplyStats(
            int rcChangesInserted,
            int rcSumsInserted
    ) {
    }

    /** Счётчики apply-операций для RC update (1.3.3). */
    private record RcChangeUpdateStats(
            int rcChangesUpdated,
            int rcSumsInserted,
            int rcSumsUnchangedSkipped
    ) {
    }

    /**
     * @return {@code true}, если построчный аудит apply reconcile пишется в {@code adt_results} (только {@link StagingLogLevel#VERBOSE}).
     */
    private boolean emitReconcileRowAudit(ReconcileContext context) {
        AuditExecutionContext auditContext = context.auditExecutionContext();
        if (auditContext == null || auditContext.getStagingLogLevel() == null) {
            return false;
        }
        return auditContext.getStagingLogLevel().emitReconcileRowAudit();
    }

    /**
     * Построчные WARN invalid/ambiguous/RC (вне дерева сверки).
     * В SUMMARY достаточно дерева (§9.3.8); плоская лента — только VERBOSE.
     */
    private boolean emitValidationAnomalies(ReconcileContext context) {
        AuditExecutionContext auditContext = context.auditExecutionContext();
        if (auditContext == null) {
            return false;
        }
        StagingLogLevel level = auditContext.getStagingLogLevel();
        if (level == null) {
            level = StagingLogLevel.SUMMARY;
        }
        return level == StagingLogLevel.VERBOSE;
    }

    private int sumBatchUpdateCounts(int[] batchResults) {
        int total = 0;
        for (int value : batchResults) {
            if (value >= 0) {
                total += value;
            }
        }
        return total;
    }

    /**
     * Снимок последней версии сумм RA ({@code ags.ra_summ}) для bulk-сравнения.
     */
    private record RaSumSnapshot(BigDecimal total, BigDecimal work, BigDecimal equip, BigDecimal others) {
    }

    /** Натуральный ключ строки {@code ags.ra} для bulk-load. */
    private record RaPeriodNumKey(int period, String num) {
    }

    /** Натуральный ключ строки {@code ags.ra_change} для bulk-load. */
    private record RcNaturalKey(int period, long raFk, String changeNum) {
    }

    private Map<Long, RaSumSnapshot> loadLatestRaSumsBulk(Connection connection, Collection<Long> raKeys) throws SQLException {
        Map<Long, RaSumSnapshot> result = new HashMap<>();
        if (raKeys == null || raKeys.isEmpty()) {
            return result;
        }
        List<Long> keys = raKeys.stream().filter(k -> k != null && k > 0).distinct().sorted().toList();
        for (int offset = 0; offset < keys.size(); offset += BULK_IN_CHUNK) {
            List<Long> chunk = keys.subList(offset, Math.min(offset + BULK_IN_CHUNK, keys.size()));
            String inClause = String.join(",", Collections.nCopies(chunk.size(), "?"));
            String sql = """
                    WITH ranked AS (
                        SELECT ras_ra, ras_total, ras_work, ras_equip, ras_others,
                            ROW_NUMBER() OVER (PARTITION BY ras_ra ORDER BY ras_date DESC, ras_key DESC) AS rn
                        FROM ags.ra_summ
                        WHERE ras_ra IN (%s)
                    )
                    SELECT ras_ra, ras_total, ras_work, ras_equip, ras_others
                    FROM ranked WHERE rn = 1
                    """.formatted(inClause);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (int i = 0; i < chunk.size(); i++) {
                    statement.setLong(i + 1, chunk.get(i));
                }
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        result.put(
                                resultSet.getLong("ras_ra"),
                                new RaSumSnapshot(
                                        resultSet.getBigDecimal("ras_total"),
                                        resultSet.getBigDecimal("ras_work"),
                                        resultSet.getBigDecimal("ras_equip"),
                                        resultSet.getBigDecimal("ras_others")));
                    }
                }
            }
        }
        return result;
    }

    private Map<Long, RaSumSnapshot> loadLatestRcSumsBulk(Connection connection, Collection<Long> racKeys) throws SQLException {
        Map<Long, RaSumSnapshot> result = new HashMap<>();
        if (racKeys == null || racKeys.isEmpty()) {
            return result;
        }
        List<Long> keys = racKeys.stream().filter(k -> k != null && k > 0).distinct().sorted().toList();
        for (int offset = 0; offset < keys.size(); offset += BULK_IN_CHUNK) {
            List<Long> chunk = keys.subList(offset, Math.min(offset + BULK_IN_CHUNK, keys.size()));
            String inClause = String.join(",", Collections.nCopies(chunk.size(), "?"));
            String sql = """
                    SELECT %s AS rac_key, %s AS total, %s AS work, %s AS equip, %s AS others
                    FROM ags.ra_chSmLt
                    WHERE %s IN (%s)
                    """.formatted(RACS_FK_RAC, RACS_TOTAL, RACS_WORK, RACS_EQUIP, RACS_OTHERS, RACS_FK_RAC, inClause);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (int i = 0; i < chunk.size(); i++) {
                    statement.setLong(i + 1, chunk.get(i));
                }
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        result.put(
                                resultSet.getLong("rac_key"),
                                new RaSumSnapshot(
                                        resultSet.getBigDecimal("total"),
                                        resultSet.getBigDecimal("work"),
                                        resultSet.getBigDecimal("equip"),
                                        resultSet.getBigDecimal("others")));
                    }
                }
            }
        }
        return result;
    }

    /**
     * Статистика read-model матчинга RA и eligibility для partial apply (1.1.8–1.1.9).
     * {@code rejectedFilteredToRc} — строки «ОА изм» (ветка RC), не ошибка качества RA.
     * Остальные {@code rejectedByReason*} — отказы RA-apply по данным/неоднозначности.
     */
    private record RaReadModelStats(
            int considered,
            int filteredSign,
            int invalid,
            int matchedSingle,
            int ambiguous,
            int missing,
            int unchanged,
            int changed,
            int categoryNew,
            int categoryChanged,
            int categoryUnchanged,
            int categoryAmbiguous,
            int categoryInvalid,
            int rowsEligible,
            int rowsRejected,
            int rejectedFilteredToRc,
            int rejectedInvalidCanonical,
            int rejectedDisallowedSign,
            int rejectedAmbiguous
    ) {
    }

    private record RaReadModelResult(
            RaReadModelStats stats,
            List<NewRaRow> newRows,
            List<ChangedRaRow> changedRows,
            List<Type5ReconcileErrorGrouper.ErrorHit> errorHits
    ) {
    }

    private record NewRaRow(
            StagingRaRow stagingRow,
            ResolvedLookupKeys lookupKeys
    ) {
    }

    private record ChangedRaRow(
            long raKey,
            DomainRaRow domainBefore,
            StagingRaRow stagingRow,
            ResolvedLookupKeys lookupKeys
    ) {
    }

    private record InsertedRaRow(
            long raKey,
            StagingRaRow stagingRow
    ) {
    }

    private record InsertNewRaResult(
            int insertedCount,
            List<InsertedRaRow> insertedRows
    ) {
    }

    private record SumEvolutionStats(
            int inserted,
            int unchangedSkipped
    ) {
    }

    /**
     * Согласованная ось сумм в ₽ после {@link AggAxis#reconcileRub}.
     */
    private record MoneyAxisRub(
            BigDecimal total,
            BigDecimal work,
            BigDecimal equip,
            BigDecimal others
    ) {
    }

    /**
     * Результат попытки вставить новую версию строки в {@code ags.ra_summ} (для аудита 5.2 и 5.6).
     */
    private record RaSummUpsertOutcome(
            boolean versionInserted,
            boolean hadLatestVersion,
            BigDecimal oldTotal,
            BigDecimal oldWork,
            BigDecimal oldEquip,
            BigDecimal oldOthers
    ) {
    }

    private record DryRunStats(
            int inserted,
            int updated,
            int sumInserted,
            int sumUnchangedSkipped
    ) {
    }

    private record MissingLookupDiagnostics(
            Map<String, Integer> missingSenders,
            Map<String, Integer> missingCstCodes,
            Map<String, Integer> missingRaDates
    ) {
    }
}
