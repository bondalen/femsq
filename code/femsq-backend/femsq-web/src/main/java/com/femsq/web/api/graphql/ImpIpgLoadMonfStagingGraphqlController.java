package com.femsq.web.api.graphql;

import com.femsq.database.model.ImpIpgLoadMonfAgg;
import com.femsq.database.model.ImpIpgLoadMonfAggRow;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgLoadMonfRowRev;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import com.femsq.database.model.StIpgTreeNode;
import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import com.femsq.database.service.ImpIpgLoadMonfStagingService;
import com.femsq.database.service.StIpgStructureService;
import com.femsq.web.api.dto.ImpIpgLoadMonfAggDto;
import com.femsq.web.api.dto.ImpIpgLoadMonfAggRowDto;
import com.femsq.web.api.dto.ImpIpgLoadMonfRowDto;
import com.femsq.web.api.dto.ImpIpgLoadMonfRowRevDto;
import com.femsq.web.api.dto.ImpIpgLoadMonfShDto;
import com.femsq.web.api.dto.ImpIpgMonfPassportAcceptLimResultDto;
import com.femsq.web.api.dto.ImpIpgMonfPassportBasket2RowDto;
import com.femsq.web.api.dto.ImpIpgMonfPassportBasket4RowDto;
import com.femsq.web.api.dto.ImpIpgMonfPassportBasketsDto;
import com.femsq.web.api.dto.ImpIpgMonfPassportStagingRefDto;
import com.femsq.web.ipg.excel.ImpIpgLoadMonfProgPrepService;
import com.femsq.web.ipg.excel.MonfCostNetLookup;
import com.femsq.web.ipg.excel.MonfAggCostStructureCheck;
import com.femsq.web.ipg.excel.MonfPassportAcceptLimService;
import com.femsq.web.ipg.excel.MonfPassportBaskets;
import com.femsq.web.ipg.excel.MonfPassportBasketsService;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL CRUD staging Monf Sh/Row/Agg/AggRow (C2 §6.6.3 · §6.6.9).
 */
@Controller
public class ImpIpgLoadMonfStagingGraphqlController {

    private static final Logger log =
            Logger.getLogger(ImpIpgLoadMonfStagingGraphqlController.class.getName());

    private final ImpIpgLoadMonfStagingService stagingService;
    private final StIpgStructureService structureService;
    private final ImpIpgLoadMonfProgPrepService progPrepService;
    private final MonfPassportBasketsService passportBasketsService;
    private final MonfPassportAcceptLimService passportAcceptLimService;
    private final MonfCostNetLookup costNetLookup;

    public ImpIpgLoadMonfStagingGraphqlController(
            ImpIpgLoadMonfStagingService stagingService,
            StIpgStructureService structureService,
            ImpIpgLoadMonfProgPrepService progPrepService,
            MonfPassportBasketsService passportBasketsService,
            MonfPassportAcceptLimService passportAcceptLimService,
            MonfCostNetLookup costNetLookup) {
        this.stagingService = stagingService;
        this.structureService = structureService;
        this.progPrepService = progPrepService;
        this.passportBasketsService = passportBasketsService;
        this.passportAcceptLimService = passportAcceptLimService;
        this.costNetLookup = costNetLookup;
    }

    @QueryMapping
    public List<ImpIpgLoadMonfShDto> impIpgLoadMonfShs(@Argument("monfKey") int monfKey) {
        return stagingService.listShByMonf(monfKey).stream()
                .map(this::toShDto)
                .collect(Collectors.toList());
    }

    @QueryMapping
    public ImpIpgLoadMonfShDto impIpgLoadMonfSh(@Argument("id") int id) {
        return stagingService.getSh(id).map(this::toShDto).orElse(null);
    }

    @QueryMapping
    public List<ImpIpgLoadMonfRowDto> impIpgLoadMonfRows(
            @Argument("monfKey") Integer monfKey,
            @Argument("shKey") Integer shKey) {
        if (shKey != null) {
            return stagingService.listRowsBySh(shKey).stream()
                    .map(this::toRowDto)
                    .collect(Collectors.toList());
        }
        if (monfKey == null) {
            throw new IllegalArgumentException("Нужен monfKey или shKey");
        }
        return stagingService.listRowsByMonf(monfKey).stream()
                .map(this::toRowDto)
                .collect(Collectors.toList());
    }

    @QueryMapping
    public ImpIpgLoadMonfRowDto impIpgLoadMonfRow(@Argument("id") int id) {
        return stagingService.getRow(id).map(this::toRowDto).orElse(null);
    }

    /**
     * Ревизии staging Monf (read-only): по shKey, иначе по monfKey.
     */
    @QueryMapping
    public List<ImpIpgLoadMonfRowRevDto> impIpgLoadMonfRowRevs(
            @Argument("monfKey") Integer monfKey,
            @Argument("shKey") Integer shKey) {
        if (shKey != null) {
            return stagingService.listRowRevsBySh(shKey).stream()
                    .map(this::toRowRevDto)
                    .collect(Collectors.toList());
        }
        if (monfKey == null) {
            throw new IllegalArgumentException("Нужен monfKey или shKey");
        }
        return stagingService.listRowRevsByMonf(monfKey).stream()
                .map(this::toRowRevDto)
                .collect(Collectors.toList());
    }

    /**
     * Корзины 2 (очередь паспортов) и 4 (аудит) после ProgPrep (§6.6.9.13.1).
     */
    @QueryMapping
    public ImpIpgMonfPassportBasketsDto impIpgLoadMonfPassportBaskets(
            @Argument("monfKey") int monfKey) {
        return toPassportBasketsDto(passportBasketsService.load(monfKey));
    }

    /**
     * Принять lim из ipgPn + SE + stamp + PART (§6.6.9.13.3).
     */
    @MutationMapping
    public ImpIpgMonfPassportAcceptLimResultDto acceptImpIpgLoadMonfPassportLim(
            @Argument("monfKey") int monfKey,
            @Argument("ipgpKey") int ipgpKey,
            @Argument("stagingRowKey") int stagingRowKey) {
        log.info(() -> "acceptPassportLim monf=" + monfKey
                + " ipgp=" + ipgpKey + " row=" + stagingRowKey);
        return toAcceptLimDto(passportAcceptLimService.accept(monfKey, ipgpKey, stagingRowKey));
    }

    @MutationMapping
    public ImpIpgLoadMonfShDto createImpIpgLoadMonfSh(
            @Argument("input") CreateImpIpgLoadMonfShInput input) {
        log.info(() -> "createImpIpgLoadMonfSh monf=" + input.monfKey());
        return toShDto(stagingService.createSh(
                input.monfKey(),
                input.schemeKey(),
                input.num() == null ? 1 : input.num(),
                input.startRow(),
                input.endRow(),
                input.note()));
    }

    @MutationMapping
    public ImpIpgLoadMonfShDto updateImpIpgLoadMonfSh(
            @Argument("id") int id,
            @Argument("input") UpdateImpIpgLoadMonfShInput input) {
        return toShDto(stagingService.updateSh(
                id,
                input.schemeKey(),
                input.num() == null ? 1 : input.num(),
                input.startRow(),
                input.endRow(),
                input.note()));
    }

    @MutationMapping
    public Boolean deleteImpIpgLoadMonfSh(@Argument("id") int id) {
        return stagingService.deleteSh(id);
    }

    @QueryMapping
    public List<ImpIpgLoadMonfAggDto> impIpgLoadMonfAggs(@Argument("monfKey") int monfKey) {
        return stagingService.listAggByMonf(monfKey).stream()
                .map(this::toAggDto)
                .collect(Collectors.toList());
    }

    @QueryMapping
    public ImpIpgLoadMonfAggDto impIpgLoadMonfAgg(@Argument("id") int id) {
        return stagingService.getAgg(id).map(this::toAggDto).orElse(null);
    }

    /**
     * Обзор AggRow (read-only): по aggKey, иначе по monfKey.
     */
    @QueryMapping
    public List<ImpIpgLoadMonfAggRowDto> impIpgLoadMonfAggRows(
            @Argument("monfKey") Integer monfKey,
            @Argument("aggKey") Integer aggKey) {
        List<ImpIpgLoadMonfAggRow> rows;
        if (aggKey != null) {
            rows = stagingService.listAggRowsByAgg(aggKey);
        } else if (monfKey == null) {
            throw new IllegalArgumentException("Нужен monfKey или aggKey");
        } else {
            rows = stagingService.listAggRowsByMonf(monfKey);
        }
        CostInsightCtx ctx = loadCostInsightCtx(rows);
        return rows.stream().map(r -> toAggRowDto(r, ctx)).collect(Collectors.toList());
    }

    @MutationMapping
    public ImpIpgLoadMonfAggDto createImpIpgLoadMonfAgg(
            @Argument("input") CreateImpIpgLoadMonfAggInput input) {
        log.info(() -> "createImpIpgLoadMonfAgg monf=" + input.monfKey());
        return toAggDto(stagingService.createAgg(
                input.monfKey(),
                input.schemeKey(),
                input.num() == null ? 1 : input.num(),
                input.startRow(),
                input.endRow(),
                input.note()));
    }

    @MutationMapping
    public ImpIpgLoadMonfAggDto updateImpIpgLoadMonfAgg(
            @Argument("id") int id,
            @Argument("input") UpdateImpIpgLoadMonfAggInput input) {
        return toAggDto(stagingService.updateAgg(
                id,
                input.schemeKey(),
                input.num() == null ? 1 : input.num(),
                input.startRow(),
                input.endRow(),
                input.note()));
    }

    @MutationMapping
    public Boolean deleteImpIpgLoadMonfAgg(@Argument("id") int id) {
        return stagingService.deleteAgg(id);
    }

    /**
     * Ручной выбор / сброс stcKey на AggRow (§6.6.9.7).
     */
    @MutationMapping
    public ImpIpgLoadMonfAggRowDto setImpIpgLoadMonfAggRowStc(
            @Argument("id") int id,
            @Argument("stcKey") Integer stcKey,
            @Argument("resetToAuto") Boolean resetToAuto) {
        boolean reset = Boolean.TRUE.equals(resetToAuto);
        log.info(() -> "setImpIpgLoadMonfAggRowStc id=" + id
                + " stcKey=" + stcKey + " reset=" + reset);
        ImpIpgLoadMonfAggRow updated = progPrepService.setAggRowStc(id, stcKey, reset);
        List<ImpIpgLoadMonfAggRow> monfRows = stagingService.listAggRowsByMonf(updated.iilmarMonf());
        CostInsightCtx ctx = loadCostInsightCtx(monfRows);
        return toAggRowDto(updated, ctx);
    }

    @MutationMapping
    public ImpIpgLoadMonfRowDto createImpIpgLoadMonfRow(
            @Argument("input") CreateImpIpgLoadMonfRowInput input) {
        log.info(() -> "createImpIpgLoadMonfRow monf=" + input.monfKey()
                + " excelRow=" + input.excelRow());
        return toRowDto(stagingService.createRow(
                input.monfKey(),
                input.shKey(),
                input.excelRow(),
                input.code(),
                input.name(),
                toBd(input.limYear()),
                toBdArray(input.quarters(), 4),
                toBdArray(input.months(), 12),
                input.role(),
                input.note()));
    }

    @MutationMapping
    public ImpIpgLoadMonfRowDto updateImpIpgLoadMonfRow(
            @Argument("id") int id,
            @Argument("input") UpdateImpIpgLoadMonfRowInput input) {
        ImpIpgLoadMonfRow existing = stagingService.getRow(id)
                .orElseThrow(() -> new IllegalArgumentException("impIpgLoadMonfRow не найден: " + id));
        BigDecimal[] quarters = input.quarters() != null
                ? toBdArray(input.quarters(), 4)
                : new BigDecimal[] {
                    existing.iilmrQ1(), existing.iilmrQ2(), existing.iilmrQ3(), existing.iilmrQ4()
                };
        BigDecimal[] months = input.months() != null
                ? toBdArray(input.months(), 12)
                : new BigDecimal[] {
                    existing.iilmrM01(), existing.iilmrM02(), existing.iilmrM03(), existing.iilmrM04(),
                    existing.iilmrM05(), existing.iilmrM06(), existing.iilmrM07(), existing.iilmrM08(),
                    existing.iilmrM09(), existing.iilmrM10(), existing.iilmrM11(), existing.iilmrM12()
                };
        ImpIpgLoadMonfRow updated = new ImpIpgLoadMonfRow(
                id,
                existing.iilmrMonf(),
                input.shKey() != null ? input.shKey() : existing.iilmrSh(),
                input.excelRow() != null ? input.excelRow() : existing.iilmrExcelRow(),
                input.code() != null ? input.code() : existing.iilmrCode(),
                input.name() != null ? input.name() : existing.iilmrName(),
                input.limYear() != null ? toBd(input.limYear()) : existing.iilmrLimYear(),
                quarters[0], quarters[1], quarters[2], quarters[3],
                months[0], months[1], months[2], months[3],
                months[4], months[5], months[6], months[7],
                months[8], months[9], months[10], months[11],
                input.cstAgPn() != null ? input.cstAgPn() : existing.iilmrCstAgPn(),
                input.stcKey() != null ? input.stcKey() : existing.iilmrStcKey(),
                input.ipgPn() != null ? input.ipgPn() : existing.iilmrIpgPn(),
                input.ogKey() != null ? input.ogKey() : existing.iilmrOgKey(),
                input.role() != null ? input.role() : existing.iilmrRole(),
                input.mergedInto() != null ? input.mergedInto() : existing.iilmrMergedInto(),
                input.blockHard() != null ? input.blockHard() : existing.iilmrBlockHard(),
                input.blockStart() != null ? input.blockStart() : existing.iilmrBlockStart(),
                input.blockEnd() != null ? input.blockEnd() : existing.iilmrBlockEnd(),
                input.note() != null ? input.note() : existing.iilmrNote(),
                existing.iilmrCreated());
        return toRowDto(stagingService.updateRow(updated));
    }

    @MutationMapping
    public Boolean deleteImpIpgLoadMonfRow(@Argument("id") int id) {
        return stagingService.deleteRow(id);
    }

    @MutationMapping
    public Integer clearImpIpgLoadMonfRows(@Argument("monfKey") int monfKey) {
        return stagingService.clearRowsByMonf(monfKey);
    }

    private ImpIpgLoadMonfShDto toShDto(ImpIpgLoadMonfSh row) {
        return new ImpIpgLoadMonfShDto(
                row.iilmsKey(),
                row.iilmsMonf(),
                row.iilmsScheme(),
                row.iilmsNum(),
                row.iilmsStart(),
                row.iilmsEnd(),
                row.iilmsNote(),
                row.iilmsCreated() != null ? row.iilmsCreated().toString() : null);
    }

    private ImpIpgLoadMonfAggDto toAggDto(ImpIpgLoadMonfAgg row) {
        return new ImpIpgLoadMonfAggDto(
                row.iilmaKey(),
                row.iilmaMonf(),
                row.iilmaScheme(),
                row.iilmaNum(),
                row.iilmaStart(),
                row.iilmaEnd(),
                row.iilmaNote(),
                row.iilmaCreated() != null ? row.iilmaCreated().toString() : null);
    }

    private ImpIpgLoadMonfAggRowDto toAggRowDto(ImpIpgLoadMonfAggRow row, CostInsightCtx ctx) {
        Integer stc = row.iilmarStcKey();
        Integer missing = MonfAggCostStructureCheck.missingParentKey(
                stc, ctx.found(), ctx.parentByChild());
        String missingName = missing == null ? null : ctx.nameByKey().get(missing);
        String source = row.iilmarStcSource();
        if (source == null || source.isBlank()) {
            source = ImpIpgLoadMonfAggRowInsert.STC_AUTO;
        }
        String role = row.iilmarRole();
        if (role == null || role.isBlank()) {
            role = ImpIpgLoadMonfAggRowInsert.ROLE_COST;
        }
        java.util.ArrayList<Double> months = new java.util.ArrayList<>(12);
        for (BigDecimal month : row.months()) {
            months.add(toDouble(month));
        }
        return new ImpIpgLoadMonfAggRowDto(
                row.iilmarKey(),
                row.iilmarMonf(),
                row.iilmarAgg(),
                row.iilmarExcelRow(),
                row.iilmarName(),
                row.iilmarCode(),
                toDouble(row.iilmarLimYear()),
                stc,
                source,
                row.iilmarStcAutoKey(),
                row.iilmarNameStatus(),
                row.iilmarGridStatus(),
                row.iilmarCreated() != null ? row.iilmarCreated().toString() : null,
                MonfAggCostStructureCheck.domainPath(stc, ctx.parentByChild(), ctx.nameByKey()),
                MonfAggCostStructureCheck.domainDepth(stc, ctx.parentByChild()),
                missing,
                missingName,
                MonfAggCostStructureCheck.actionHintRu(
                        row.iilmarGridStatus(), missing, missingName),
                role,
                months);
    }

    private CostInsightCtx loadCostInsightCtx(List<ImpIpgLoadMonfAggRow> rows) {
        Set<Integer> found = new HashSet<>();
        for (ImpIpgLoadMonfAggRow row : rows) {
            if (row.iilmarStcKey() != null && row.iilmarExcelRow() >= 0) {
                found.add(row.iilmarStcKey());
            }
        }
        Map<Integer, Integer> parentByChild = new HashMap<>();
        Map<Integer, String> nameByKey = new HashMap<>();
        try {
            int netKey = costNetLookup.resolveKey();
            for (StIpgTreeNode node : structureService.getTree(netKey, null)) {
                if (node.childKey() == null) {
                    continue;
                }
                parentByChild.put(node.childKey(), node.parentKey());
                if (node.name() != null && !node.name().isBlank()) {
                    nameByKey.put(node.childKey(), node.name().trim());
                }
            }
        } catch (RuntimeException ex) {
            log.warning(() -> "cost insight DAG unavailable: " + ex.getMessage());
        }
        return new CostInsightCtx(found, parentByChild, nameByKey);
    }

    private record CostInsightCtx(
            Set<Integer> found,
            Map<Integer, Integer> parentByChild,
            Map<Integer, String> nameByKey) {
    }

    private ImpIpgLoadMonfRowDto toRowDto(ImpIpgLoadMonfRow row) {
        return new ImpIpgLoadMonfRowDto(
                row.iilmrKey(),
                row.iilmrMonf(),
                row.iilmrSh(),
                row.iilmrExcelRow(),
                row.iilmrCode(),
                row.iilmrName(),
                toDouble(row.iilmrLimYear()),
                Arrays.asList(
                        toDouble(row.iilmrQ1()),
                        toDouble(row.iilmrQ2()),
                        toDouble(row.iilmrQ3()),
                        toDouble(row.iilmrQ4())),
                Arrays.asList(
                        toDouble(row.iilmrM01()),
                        toDouble(row.iilmrM02()),
                        toDouble(row.iilmrM03()),
                        toDouble(row.iilmrM04()),
                        toDouble(row.iilmrM05()),
                        toDouble(row.iilmrM06()),
                        toDouble(row.iilmrM07()),
                        toDouble(row.iilmrM08()),
                        toDouble(row.iilmrM09()),
                        toDouble(row.iilmrM10()),
                        toDouble(row.iilmrM11()),
                        toDouble(row.iilmrM12())),
                row.iilmrCstAgPn(),
                row.iilmrStcKey(),
                row.iilmrIpgPn(),
                row.iilmrOgKey(),
                row.iilmrRole(),
                row.iilmrMergedInto(),
                row.iilmrBlockHard(),
                row.iilmrBlockStart(),
                row.iilmrBlockEnd(),
                row.iilmrNote(),
                row.iilmrCreated() != null ? row.iilmrCreated().toString() : null);
    }

    private ImpIpgLoadMonfRowRevDto toRowRevDto(ImpIpgLoadMonfRowRev row) {
        return new ImpIpgLoadMonfRowRevDto(
                row.iilmrrKey(),
                row.iilmrrMonf(),
                row.iilmrrSh(),
                row.iilmrrExcelRow(),
                row.iilmrrCode(),
                row.iilmrrName(),
                toDouble(row.iilmrrLimYear()),
                Arrays.asList(
                        toDouble(row.iilmrrQ1()),
                        toDouble(row.iilmrrQ2()),
                        toDouble(row.iilmrrQ3()),
                        toDouble(row.iilmrrQ4())),
                Arrays.asList(
                        toDouble(row.iilmrrM01()),
                        toDouble(row.iilmrrM02()),
                        toDouble(row.iilmrrM03()),
                        toDouble(row.iilmrrM04()),
                        toDouble(row.iilmrrM05()),
                        toDouble(row.iilmrrM06()),
                        toDouble(row.iilmrrM07()),
                        toDouble(row.iilmrrM08()),
                        toDouble(row.iilmrrM09()),
                        toDouble(row.iilmrrM10()),
                        toDouble(row.iilmrrM11()),
                        toDouble(row.iilmrrM12())),
                row.iilmrrReason(),
                row.iilmrrNote(),
                row.iilmrrCreated() != null ? row.iilmrrCreated().toString() : null);
    }

    private ImpIpgMonfPassportAcceptLimResultDto toAcceptLimDto(
            MonfPassportAcceptLimService.AcceptResult result) {
        return new ImpIpgMonfPassportAcceptLimResultDto(
                result.monfKey(),
                result.ipgpKey(),
                result.stagingRowKey(),
                toDouble(result.limBefore()),
                toDouble(result.limAfter()),
                toDouble(result.deltaApplied()),
                result.seMonthIndex(),
                result.seKind(),
                result.partBound(),
                result.blocked(),
                result.message(),
                toPassportBasketsDto(result.baskets()));
    }

    private ImpIpgMonfPassportBasketsDto toPassportBasketsDto(MonfPassportBaskets.Result result) {
        List<ImpIpgMonfPassportBasket2RowDto> basket2 = result.basket2().stream()
                .map(row -> new ImpIpgMonfPassportBasket2RowDto(
                        row.rowKey(),
                        row.view(),
                        row.code(),
                        row.ipgpKey(),
                        row.ipgPnLabel(),
                        toDouble(row.smTtl()),
                        row.stagingRowKey(),
                        row.stagingExcelRow(),
                        row.stagingShKey(),
                        row.stagingLabel(),
                        toDouble(row.limExcel()),
                        toDouble(row.delta()),
                        row.candidatesCount(),
                        row.candidates().stream()
                                .map(c -> new ImpIpgMonfPassportStagingRefDto(
                                        c.rowKey(),
                                        c.excelRow(),
                                        c.shKey(),
                                        c.name(),
                                        toDouble(c.limYear()),
                                        c.ogKey(),
                                        c.label()))
                                .collect(Collectors.toList()),
                        row.status(),
                        row.schemeKey(),
                        row.schemeName()))
                .collect(Collectors.toList());
        List<ImpIpgMonfPassportBasket4RowDto> basket4 = result.basket4().stream()
                .map(row -> new ImpIpgMonfPassportBasket4RowDto(
                        row.rowKey(),
                        row.excelRow(),
                        row.shKey(),
                        row.role(),
                        row.code(),
                        row.name(),
                        toDouble(row.limYear()),
                        row.stcKey(),
                        row.hint(),
                        row.schemeKey(),
                        row.schemeName()))
                .collect(Collectors.toList());
        return new ImpIpgMonfPassportBasketsDto(
                result.monfKey(),
                result.ipgKey(),
                result.basket2Count(),
                result.basket4Count(),
                basket2,
                basket4);
    }

    private static Double toDouble(BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }

    private static BigDecimal toBd(Double value) {
        return value == null ? null : BigDecimal.valueOf(value);
    }

    private static BigDecimal[] toBdArray(List<Double> values, int size) {
        BigDecimal[] result = new BigDecimal[size];
        if (values == null) {
            return result;
        }
        for (int i = 0; i < size && i < values.size(); i++) {
            result[i] = toBd(values.get(i));
        }
        return result;
    }

    public record CreateImpIpgLoadMonfShInput(
            int monfKey,
            int schemeKey,
            Integer num,
            int startRow,
            int endRow,
            String note) {
    }

    public record UpdateImpIpgLoadMonfShInput(
            int schemeKey,
            Integer num,
            int startRow,
            int endRow,
            String note) {
    }

    public record CreateImpIpgLoadMonfAggInput(
            int monfKey,
            Integer schemeKey,
            Integer num,
            int startRow,
            int endRow,
            String note) {
    }

    public record UpdateImpIpgLoadMonfAggInput(
            Integer schemeKey,
            Integer num,
            int startRow,
            int endRow,
            String note) {
    }

    public record CreateImpIpgLoadMonfRowInput(
            int monfKey,
            int shKey,
            int excelRow,
            String code,
            String name,
            Double limYear,
            List<Double> quarters,
            List<Double> months,
            String role,
            String note) {
    }

    public record UpdateImpIpgLoadMonfRowInput(
            Integer shKey,
            Integer excelRow,
            String code,
            String name,
            Double limYear,
            List<Double> quarters,
            List<Double> months,
            Integer cstAgPn,
            Integer stcKey,
            Integer ipgPn,
            Integer ogKey,
            String role,
            Integer mergedInto,
            Boolean blockHard,
            Integer blockStart,
            Integer blockEnd,
            String note) {
    }
}
