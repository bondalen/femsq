package com.femsq.web.api.graphql;

import com.femsq.database.model.ImpIpgLoadMonf;
import com.femsq.database.model.ImpIpgMonfApplyResult;
import com.femsq.database.model.ImpIpgMonfCompareResult;
import com.femsq.database.model.ImpIpgMonfCompareRow;
import com.femsq.database.model.ImpIpgMonfCoverageAgShRow;
import com.femsq.database.model.ImpIpgMonfCoverageResult;
import com.femsq.database.model.ImpIpgMonfCoverageRow;
import com.femsq.database.model.ImpIpgMonfParseResult;
import com.femsq.database.model.ImpIpgMonfParseRow;
import com.femsq.database.model.ImpIpgMonfAggCostRecognizeResult;
import com.femsq.database.model.ImpIpgMonfAggCostReviewRow;
import com.femsq.database.model.ImpIpgMonfProgPrepResult;
import com.femsq.database.model.StIpgTreeNode;
import com.femsq.database.model.StNetworkFull;
import com.femsq.database.service.ImpIpgLoadMonfService;
import com.femsq.database.service.StIpgStructureService;
import com.femsq.web.api.dto.ImpIpgLoadMonfDto;
import com.femsq.web.api.dto.MonfLoadableStcNodeDto;
import com.femsq.web.ipg.excel.MonfStcFilterProfile;
import com.femsq.web.api.dto.ImpIpgMonfApplyResultDto;
import com.femsq.web.api.dto.ImpIpgMonfCompareResultDto;
import com.femsq.web.api.dto.ImpIpgMonfCompareRowDto;
import com.femsq.web.api.dto.ImpIpgMonfCoverageAgShRowDto;
import com.femsq.web.api.dto.ImpIpgMonfCoverageResultDto;
import com.femsq.web.api.dto.ImpIpgMonfCoverageRowDto;
import com.femsq.web.api.dto.ImpIpgMonfParseResultDto;
import com.femsq.web.api.dto.ImpIpgMonfParseRowDto;
import com.femsq.web.api.dto.ImpIpgMonfAggCostRecognizeResultDto;
import com.femsq.web.api.dto.ImpIpgMonfAggCostReviewRowDto;
import com.femsq.web.api.dto.ImpIpgMonfProgPrepResultDto;
import com.femsq.web.ipg.excel.ImpIpgLoadMonfApplyService;
import com.femsq.web.ipg.excel.ImpIpgLoadMonfCompareService;
import com.femsq.web.ipg.excel.ImpIpgLoadMonfCoverageService;
import com.femsq.web.ipg.excel.ImpIpgLoadMonfParseService;
import com.femsq.web.ipg.excel.ImpIpgLoadMonfProgPrepService;
import java.math.BigDecimal;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL CRUD + parse {@code impIpgLoadMonf} (C2 §6.4–6.5 LdM).
 */
@Controller
public class ImpIpgLoadMonfGraphqlController {

    private static final Logger log = Logger.getLogger(ImpIpgLoadMonfGraphqlController.class.getName());

    private final ImpIpgLoadMonfService monfService;
    private final ImpIpgLoadMonfParseService parseService;
    private final ImpIpgLoadMonfApplyService applyService;
    private final ImpIpgLoadMonfProgPrepService progPrepService;
    private final ImpIpgLoadMonfCompareService compareService;
    private final ImpIpgLoadMonfCoverageService coverageService;
    private final StIpgStructureService structureService;

    public ImpIpgLoadMonfGraphqlController(
            ImpIpgLoadMonfService monfService,
            ImpIpgLoadMonfParseService parseService,
            ImpIpgLoadMonfApplyService applyService,
            ImpIpgLoadMonfProgPrepService progPrepService,
            ImpIpgLoadMonfCompareService compareService,
            ImpIpgLoadMonfCoverageService coverageService,
            StIpgStructureService structureService) {
        this.monfService = monfService;
        this.parseService = parseService;
        this.applyService = applyService;
        this.progPrepService = progPrepService;
        this.compareService = compareService;
        this.coverageService = coverageService;
        this.structureService = structureService;
    }

    @QueryMapping
    public List<ImpIpgLoadMonfDto> impIpgLoadMonfs(@Argument("ipgKey") int ipgKey) {
        return monfService.listByIpg(ipgKey).stream().map(this::toDto).collect(Collectors.toList());
    }

    @QueryMapping
    public List<ImpIpgLoadMonfDto> impIpgLoadMonfsByLoad(@Argument("loadKey") int loadKey) {
        return monfService.listByLoad(loadKey).stream().map(this::toDto).collect(Collectors.toList());
    }

    @QueryMapping
    public ImpIpgLoadMonfDto impIpgLoadMonf(@Argument("id") int id) {
        return monfService.get(id).map(this::toDto).orElse(null);
    }

    /**
     * §6.9.1.3: узлы cost-сети для фильтра PART (default — первая stNet type=2).
     */
    @QueryMapping
    public List<MonfLoadableStcNodeDto> monfLoadableStCosts(@Argument("stNetKey") Integer stNetKey) {
        int netKey = stNetKey != null ? stNetKey : resolveDefaultCostNet();
        List<StIpgTreeNode> tree = structureService.getTree(netKey, null);
        return tree.stream()
                .filter(n -> n.childKey() != null)
                .map(n -> {
                    List<String> names = structureService.listCostNodeNames(n.childKey()).stream()
                            .map(nm -> nm.stcnNm())
                            .filter(s -> s != null && !s.isBlank())
                            .map(String::trim)
                            .collect(Collectors.toList());
                    if (names.isEmpty() && n.name() != null && !n.name().isBlank()) {
                        names = List.of(n.name().trim());
                    }
                    return new MonfLoadableStcNodeDto(
                            n.childKey(),
                            n.parentKey(),
                            n.name(),
                            n.pnLevel(),
                            MonfStcFilterProfile.TRIPLET_KEYS.contains(n.childKey()),
                            names);
                })
                .collect(Collectors.toList());
    }

    private int resolveDefaultCostNet() {
        for (StNetworkFull net : structureService.listCostNetworks()) {
            if (net.stnType() != null && net.stnType() == 2) {
                return net.stnKey();
            }
        }
        List<StNetworkFull> all = structureService.listCostNetworks();
        if (all.isEmpty()) {
            throw new IllegalStateException("Нет stNet для monfLoadableStCosts");
        }
        return all.get(0).stnKey();
    }

    @MutationMapping
    public ImpIpgLoadMonfDto createImpIpgLoadMonf(@Argument("input") CreateImpIpgLoadMonfInput input) {
        log.info(() -> "createImpIpgLoadMonf load=" + input.loadKey());
        boolean quarter = input.quarter() == null || input.quarter();
        return toDto(monfService.create(
                input.loadKey(),
                input.utPlKey(),
                input.name(),
                input.filePath(),
                input.sheet(),
                input.limColumn(),
                quarter,
                input.sumFirst(),
                input.note(),
                input.branchColumn(),
                input.codeColumn(),
                input.nameColumn()));
    }

    @MutationMapping
    public ImpIpgLoadMonfDto updateImpIpgLoadMonf(
            @Argument("id") int id,
            @Argument("input") UpdateImpIpgLoadMonfInput input) {
        boolean quarter = input.quarter() == null || input.quarter();
        return toDto(monfService.update(
                id,
                input.utPlKey(),
                input.name(),
                input.filePath(),
                input.sheet(),
                input.limColumn(),
                quarter,
                input.sumFirst(),
                input.note(),
                input.branchColumn(),
                input.codeColumn(),
                input.nameColumn()));
    }

    @MutationMapping
    public Boolean deleteImpIpgLoadMonf(@Argument("id") int id) {
        return monfService.delete(id);
    }

    @MutationMapping
    public ImpIpgMonfParseResultDto parseImpIpgLoadMonf(
            @Argument("id") int id,
            @Argument("filePath") String filePath) {
        log.info(() -> "parseImpIpgLoadMonf id=" + id + " filePath=" + filePath);
        return toParseDto(parseService.parse(id, filePath));
    }

    @MutationMapping
    public ImpIpgMonfApplyResultDto applyImpIpgLoadMonf(
            @Argument("id") int id,
            @Argument("dryRun") Boolean dryRun) {
        boolean dry = Boolean.TRUE.equals(dryRun);
        log.info(() -> "applyImpIpgLoadMonf id=" + id + " dryRun=" + dry);
        return toApplyDto(applyService.apply(id, dry));
    }

    @MutationMapping
    public ImpIpgMonfProgPrepResultDto progPrepImpIpgLoadMonf(@Argument("id") int id) {
        log.info(() -> "progPrepImpIpgLoadMonf id=" + id);
        return toProgPrepDto(progPrepService.progPrep(id));
    }

    /**
     * UX C §6.6.9: итеративное распознавание cost ∈ AGG (B0+B1).
     */
    @MutationMapping
    public ImpIpgMonfAggCostRecognizeResultDto recognizeImpIpgLoadMonfAggCost(@Argument("id") int id) {
        log.info(() -> "recognizeImpIpgLoadMonfAggCost id=" + id);
        return toAggCostRecognizeDto(progPrepService.recognizeAggCost(id));
    }

    @MutationMapping
    public ImpIpgMonfCompareResultDto compareImpIpgLoadMonf(@Argument("id") int id) {
        log.info(() -> "compareImpIpgLoadMonf id=" + id);
        return toCompareDto(compareService.compare(id));
    }

    /**
     * §6.11 покрытие Rslt (вариант A, lazy).
     */
    @QueryMapping
    public ImpIpgMonfCoverageResultDto impIpgLoadMonfCoverage(@Argument("id") int id) {
        log.info(() -> "impIpgLoadMonfCoverage id=" + id);
        return toCoverageDto(coverageService.coverage(id));
    }

    private ImpIpgMonfAggCostRecognizeResultDto toAggCostRecognizeDto(
            ImpIpgMonfAggCostRecognizeResult result) {
        return new ImpIpgMonfAggCostRecognizeResultDto(
                result.monfKey(),
                result.filter(),
                result.aggWindowCount(),
                result.inAggCount(),
                result.stampedCount(),
                result.skippedFilter(),
                result.ambiguousCount(),
                result.problems(),
                result.rows().stream().map(this::toAggCostReviewDto).collect(Collectors.toList()),
                result.logHtml());
    }

    private ImpIpgMonfAggCostReviewRowDto toAggCostReviewDto(ImpIpgMonfAggCostReviewRow row) {
        return new ImpIpgMonfAggCostReviewRowDto(
                row.excelRow(),
                row.name(),
                row.stcKey(),
                row.role(),
                row.nameStatus(),
                row.gridStatus(),
                row.aggNum(),
                row.schemeKey());
    }

    private ImpIpgMonfApplyResultDto toApplyDto(ImpIpgMonfApplyResult result) {
        return new ImpIpgMonfApplyResultDto(
                result.monfKey(),
                result.utPlKey(),
                result.ipgKey(),
                result.dryRun(),
                result.parsedCount(),
                result.appliedCount(),
                result.unmatchedCount(),
                result.ambiguousCount(),
                result.errorCount(),
                result.problems(),
                result.logHtml());
    }

    private ImpIpgMonfProgPrepResultDto toProgPrepDto(ImpIpgMonfProgPrepResult result) {
        return new ImpIpgMonfProgPrepResultDto(
                result.monfKey(),
                result.ipgKey(),
                result.shCount(),
                result.persistedCount(),
                result.rootCount(),
                result.costCount(),
                result.skipCount(),
                result.stcStamped(),
                result.cstStamped(),
                result.ipgStamped(),
                result.ogStamped(),
                result.ogUnresolved(),
                result.gGroupCount(),
                result.gMergedCount(),
                result.hProcessed(),
                result.hFixed(),
                result.hBlocked(),
                result.orphanCount(),
                result.problems(),
                result.logHtml());
    }

    private ImpIpgMonfCompareResultDto toCompareDto(ImpIpgMonfCompareResult result) {
        List<ImpIpgMonfCompareRowDto> rows = result.rows().stream()
                .map(this::toCompareRowDto)
                .collect(Collectors.toList());
        return new ImpIpgMonfCompareResultDto(
                result.monfKey(),
                result.utPlKey(),
                result.ipgKey(),
                result.rowCount(),
                result.axisTOkCount(),
                result.excelOkCount(),
                result.gipOkCount(),
                result.partCount(),
                result.partOkCount(),
                result.axisCOkCount(),
                result.axisCChecked(),
                result.monthAxisOkCount(),
                result.monthAxisChecked(),
                rows,
                result.logHtml());
    }

    private ImpIpgMonfCoverageResultDto toCoverageDto(ImpIpgMonfCoverageResult result) {
        List<ImpIpgMonfCoverageRowDto> rows = result.rows().stream()
                .map(this::toCoverageRowDto)
                .collect(Collectors.toList());
        List<ImpIpgMonfCoverageAgShRowDto> agShRows = result.agShRows().stream()
                .map(this::toCoverageAgShRowDto)
                .collect(Collectors.toList());
        return new ImpIpgMonfCoverageResultDto(
                result.monfKey(),
                result.utPlKey(),
                result.ipgKey(),
                result.rowCount(),
                result.coveredCount(),
                result.missingCount(),
                result.okCount(),
                result.deltaCount(),
                result.sitePassCount(),
                result.stubSchemePointCount(),
                result.stubAfterPlanCount(),
                result.excelRowCount(),
                result.excelSitePassCount(),
                result.excelPassportCount(),
                rows,
                agShRows);
    }

    private ImpIpgMonfCoverageRowDto toCoverageRowDto(ImpIpgMonfCoverageRow row) {
        return new ImpIpgMonfCoverageRowDto(
                row.ipgpKey(),
                row.code(),
                row.name(),
                row.agentName(),
                row.schemeKey(),
                row.schemeName(),
                row.smTtl(),
                row.iuplpKey(),
                row.utPlLim(),
                row.diffSm(),
                row.status(),
                row.sumLm212(),
                row.sumParts(),
                row.axisTOk(),
                row.axisCOk(),
                row.sitePass(),
                row.failClass(),
                row.inExcel());
    }

    private ImpIpgMonfCoverageAgShRowDto toCoverageAgShRowDto(ImpIpgMonfCoverageAgShRow row) {
        return new ImpIpgMonfCoverageAgShRowDto(
                row.agentName(),
                row.schemeKey(),
                row.schemeName(),
                row.pointCount(),
                row.coveredCount(),
                row.missingCount(),
                row.sitePassCount(),
                row.sumSmTtl(),
                row.sumUtPlLim(),
                row.diffSm(),
                row.stubScheme(),
                row.stubAfterPlan());
    }

    private ImpIpgMonfCompareRowDto toCompareRowDto(ImpIpgMonfCompareRow row) {
        return new ImpIpgMonfCompareRowDto(
                row.code(),
                row.ipgpKey(),
                row.excelLim(),
                row.utPlLim(),
                row.sumLm212(),
                row.smTtl(),
                row.diffSm(),
                row.axisTOk(),
                row.excelOk(),
                row.gipOk());
    }

    private ImpIpgMonfParseResultDto toParseDto(ImpIpgMonfParseResult result) {
        List<ImpIpgMonfParseRowDto> rows = result.rows().stream()
                .map(this::toParseRowDto)
                .collect(Collectors.toList());
        return new ImpIpgMonfParseResultDto(
                result.monfKey(),
                result.sheetName(),
                result.filePath(),
                result.codeColumn(),
                result.limColumn(),
                result.quarter(),
                result.sumFirst(),
                result.codeHits(),
                result.loadedCount(),
                result.skippedCount(),
                rows,
                result.logHtml());
    }

    private ImpIpgMonfParseRowDto toParseRowDto(ImpIpgMonfParseRow row) {
        return new ImpIpgMonfParseRowDto(
                row.rowNo(),
                row.cstCode(),
                row.name(),
                toDouble(row.limYear()),
                row.quarters().stream().map(this::toDouble).collect(Collectors.toList()),
                row.months().stream().map(this::toDouble).collect(Collectors.toList()),
                row.skipped(),
                row.skipReason());
    }

    private Double toDouble(BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }

    private ImpIpgLoadMonfDto toDto(ImpIpgLoadMonf row) {
        return new ImpIpgLoadMonfDto(
                row.iilmKey(),
                row.iilmLoad(),
                row.iilmUtPl(),
                row.iilmNm(),
                row.iilmFilePath(),
                row.iilmSheet(),
                row.iilmLimColumn(),
                row.iilmQuarter(),
                row.iilmSumFirst(),
                row.iilmNote(),
                row.iilmCreated() != null ? row.iilmCreated().toString() : null,
                row.iilmResults(),
                row.iilmStcFilter(),
                row.iilmBranchColumn(),
                row.iilmCodeColumn(),
                row.iilmNameColumn());
    }

    @MutationMapping
    public ImpIpgLoadMonfDto updateImpIpgLoadMonfStcFilter(
            @Argument("id") int id,
            @Argument("stcFilter") String stcFilter) {
        MonfStcFilterProfile.parse(stcFilter);
        monfService.updateStcFilter(id, stcFilter);
        return monfService.get(id).map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("impIpgLoadMonf не найден: " + id));
    }

    public record CreateImpIpgLoadMonfInput(
            int loadKey,
            Integer utPlKey,
            String name,
            String filePath,
            String sheet,
            String limColumn,
            Boolean quarter,
            Integer sumFirst,
            String note,
            String branchColumn,
            String codeColumn,
            String nameColumn) {
    }

    public record UpdateImpIpgLoadMonfInput(
            Integer utPlKey,
            String name,
            String filePath,
            String sheet,
            String limColumn,
            Boolean quarter,
            Integer sumFirst,
            String note,
            String branchColumn,
            String codeColumn,
            String nameColumn) {
    }
}
