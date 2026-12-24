package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfAggRow;
import com.femsq.database.model.ImpIpgMonfCoverageAgentTotals;
import com.femsq.database.model.ImpIpgMonfCoverageRow;
import com.femsq.database.model.IpgLdMStcPart;
import com.femsq.database.model.IpgLdMStcPartMember;
import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgUtPlP;
import com.femsq.database.model.IpgUtPlPnLmMnCell;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.11.9.3: покрытие итогов агента — противоречие файла и сверка с планом.
 */
class MonfAgentTotalsCoverageTest {

    private static final BigDecimal ETALON_YEAR = new BigDecimal("1119067.04469625");
    private static final BigDecimal ETALON_MONTHS = new BigDecimal("1119067.04469627");

    @Test
    void etalonContradictionWinsOverPlanMatch() {
        ImpIpgMonfCoverageAgentTotals totals = MonfAgentTotalsCoverage.build(
                List.of(total(8, ETALON_YEAR, monthsSplit(ETALON_MONTHS))),
                MonfStcFilterProfile.triplet(),
                List.of(new IpgUtPlP(1, 211, 10, ETALON_YEAR, null)),
                months212(ETALON_YEAR),
                List.of(pn(10, ETALON_YEAR)),
                List.of(excelRow(10)));
        assertEquals(MonfAgentTotalsCoverage.VERDICT_CONTRADICTION, totals.verdict());
        assertEquals(MonfAgentTotalsCoverage.LABEL_CONTRADICTION, totals.verdictLabel());
        assertTrue(totals.fileRefused());
        assertEquals(8, totals.totalExcelRow());
        assertTrue(totals.problemLines().stream().anyMatch(
                line -> line.contains("строка Excel 8")
                        && line.contains(MonfGhpHodLog.YEAR_MONTHS_MISMATCH)
                        && line.contains("разница")));
        assertEquals("A", totals.rows().get(0).klass());
    }

    @Test
    void structureFailMarksParentRowEvenWhenYearEqualsMonths() {
        BigDecimal parent = new BigDecimal("10.00000000");
        ImpIpgMonfCoverageAgentTotals totals = MonfAgentTotalsCoverage.build(
                List.of(
                        total(8, parent, monthsSplit(parent)),
                        cost(14, "Оборудование", 172, parent),
                        cost(15, "Заказчика", 233, new BigDecimal("4.00000000")),
                        cost(23, "Подрядчика", 227, new BigDecimal("3.00000000"))),
                closedEquipmentFilter(),
                List.of(new IpgUtPlP(1, 211, 10, parent, null)),
                months212(parent),
                List.of(pn(10, parent)),
                List.of(excelRow(10)));
        assertEquals(MonfAgentTotalsCoverage.VERDICT_CONTRADICTION, totals.verdict());
        assertTrue(totals.problemLines().stream().anyMatch(
                line -> line.contains("строка Excel 14")
                        && line.contains("сумма статей не сошлась")
                        && line.contains("разница")));
        assertEquals("A", totals.rows().stream()
                .filter(row -> Integer.valueOf(172).equals(row.stcKey()))
                .findFirst()
                .orElseThrow()
                .klass());
        assertEquals("OK", totals.rows().stream()
                .filter(row -> Integer.valueOf(233).equals(row.stcKey()))
                .findFirst()
                .orElseThrow()
                .klass());
    }

    @Test
    void matchedWhenFileAndPlanAgreeWithinQuantum() {
        BigDecimal year = new BigDecimal("10.00000000");
        ImpIpgMonfCoverageAgentTotals totals = MonfAgentTotalsCoverage.build(
                List.of(
                        total(8, year, monthsSplit(year)),
                        cost(9, "Подрядные работы", 195, new BigDecimal("6.00000000")),
                        cost(14, "Оборудование", 172, new BigDecimal("3.00000000")),
                        cost(24, "Прочие", 187, new BigDecimal("1.00000001"))),
                MonfStcFilterProfile.triplet(),
                List.of(new IpgUtPlP(1, 211, 10, year, null)),
                planCells(year, new BigDecimal("6.00000000"),
                        new BigDecimal("3.00000000"), new BigDecimal("1.00000001")),
                List.of(pnParts(10, year, new BigDecimal("6.00000000"),
                        new BigDecimal("3.00000000"), new BigDecimal("1.00000001"))),
                List.of(excelRow(10)));
        assertEquals(MonfAgentTotalsCoverage.VERDICT_MATCHED, totals.verdict());
        assertFalse(totals.fileRefused());
        assertTrue(totals.qCount() >= 1);
    }

    @Test
    void planMismatchWhenUtPlYearDiffers() {
        BigDecimal fileYear = new BigDecimal("10.00000000");
        BigDecimal utYear = new BigDecimal("9.00000000");
        ImpIpgMonfCoverageAgentTotals totals = MonfAgentTotalsCoverage.build(
                List.of(total(8, fileYear, monthsSplit(fileYear))),
                MonfStcFilterProfile.all(),
                List.of(new IpgUtPlP(1, 211, 10, utYear, null)),
                months212(utYear),
                List.of(pn(10, fileYear)),
                List.of(excelRow(10)));
        assertEquals(MonfAgentTotalsCoverage.VERDICT_PLAN_MISMATCH, totals.verdict());
        assertFalse(totals.fileRefused());
        assertTrue(totals.problemLines().stream().anyMatch(line -> line.contains("UtPl")));
    }

    @Test
    void inclusiveWithoutUtPlDoesNotFailPlan() {
        BigDecimal year = new BigDecimal("10.00000000");
        ImpIpgMonfCoverageAgentTotals totals = MonfAgentTotalsCoverage.build(
                List.of(
                        total(8, year, monthsSplit(year)),
                        cost(14, "Оборудование", 172, year),
                        cost(15, "Кроме того", 233, new BigDecimal("3.00000000"))),
                inclusiveFilter(),
                List.of(new IpgUtPlP(1, 211, 10, year, null)),
                planCells(year, BigDecimal.ZERO, year, BigDecimal.ZERO),
                List.of(pnParts(10, year, BigDecimal.ZERO, year, BigDecimal.ZERO)),
                List.of(excelRow(10)));
        assertEquals(MonfAgentTotalsCoverage.VERDICT_MATCHED, totals.verdict());
        assertTrue(totals.rows().stream().anyMatch(
                row -> Integer.valueOf(233).equals(row.stcKey()) && row.diffFileUtPl() == null));
    }

    @Test
    void noFileWhenStagingEmpty() {
        ImpIpgMonfCoverageAgentTotals totals = MonfAgentTotalsCoverage.build(
                List.of(),
                MonfStcFilterProfile.all(),
                List.of(),
                List.of(),
                List.of(),
                List.of());
        assertEquals(MonfAgentTotalsCoverage.VERDICT_NO_FILE, totals.verdict());
        assertTrue(totals.fileRefused());
    }

    private static MonfStcFilterProfile closedEquipmentFilter() {
        List<IpgLdMStcPartMember> members = List.of(
                new IpgLdMStcPartMember(172, "SUM", 212),
                new IpgLdMStcPartMember(233, "SUM", 172),
                new IpgLdMStcPartMember(227, "SUM", 172));
        List<Integer> keys = members.stream().map(IpgLdMStcPartMember::stcKey).toList();
        return MonfStcFilterProfile.fromPart(new IpgLdMStcPart(
                7, "test-closed-172", null, null, false, keys, members));
    }

    private static MonfStcFilterProfile inclusiveFilter() {
        List<IpgLdMStcPartMember> members = List.of(
                new IpgLdMStcPartMember(172, "SUM", 212),
                new IpgLdMStcPartMember(233, "INCLUSIVE", 172));
        List<Integer> keys = members.stream().map(IpgLdMStcPartMember::stcKey).toList();
        return MonfStcFilterProfile.fromPart(new IpgLdMStcPart(
                6, "test", null, null, false, keys, members));
    }

    private static ImpIpgLoadMonfAggRow total(int excelRow, BigDecimal year, List<BigDecimal> months) {
        return new ImpIpgLoadMonfAggRow(
                excelRow, 9, 1, excelRow, "ВСЕГО", null, year, null,
                "AUTO", null, "OK", "MATCH", LocalDateTime.now(), months, "TOTAL");
    }

    private static ImpIpgLoadMonfAggRow cost(int excelRow, String name, int stc, BigDecimal year) {
        return new ImpIpgLoadMonfAggRow(
                excelRow, 9, 1, excelRow, name, null, year, stc,
                "AUTO", stc, "OK", "MATCH", LocalDateTime.now(), monthsSplit(year), "COST");
    }

    private static List<BigDecimal> monthsSplit(BigDecimal yearSum) {
        List<BigDecimal> months = new ArrayList<>(12);
        BigDecimal rest = yearSum;
        BigDecimal unit = yearSum.divide(new BigDecimal("12"), 8, java.math.RoundingMode.DOWN);
        for (int i = 0; i < 11; i++) {
            months.add(unit);
            rest = rest.subtract(unit);
        }
        months.add(rest);
        return months;
    }

    private static List<IpgUtPlPnLmMnCell> months212(BigDecimal yearSum) {
        List<BigDecimal> months = monthsSplit(yearSum);
        List<IpgUtPlPnLmMnCell> cells = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            cells.add(new IpgUtPlPnLmMnCell(i + 1, 1, 212, i + 1, months.get(i)));
        }
        return cells;
    }

    private static List<IpgUtPlPnLmMnCell> planCells(
            BigDecimal total, BigDecimal wrk, BigDecimal equ, BigDecimal oth) {
        List<IpgUtPlPnLmMnCell> cells = new ArrayList<>(months212(total));
        cells.addAll(stcMonths(195, wrk, 100));
        cells.addAll(stcMonths(172, equ, 200));
        cells.addAll(stcMonths(187, oth, 300));
        return cells;
    }

    private static List<IpgUtPlPnLmMnCell> stcMonths(int stc, BigDecimal yearSum, int keyBase) {
        List<BigDecimal> months = monthsSplit(yearSum);
        List<IpgUtPlPnLmMnCell> cells = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            cells.add(new IpgUtPlPnLmMnCell(keyBase + i, 1, stc, i + 1, months.get(i)));
        }
        return cells;
    }

    private static IpgPn pn(int key, BigDecimal sm) {
        return pnParts(key, sm, sm, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private static IpgPn pnParts(
            int key, BigDecimal ttl, BigDecimal wrk, BigDecimal equ, BigDecimal oth) {
        return new IpgPn(
                key, 33, key, 1, "051-1", "n", "Ag",
                ttl, wrk, equ, oth, null, null, null, null, 2, "Агентская");
    }

    private static ImpIpgMonfCoverageRow excelRow(int ipgpKey) {
        return new ImpIpgMonfCoverageRow(
                ipgpKey, "051-1", "n", "Ag", 2, "Агентская",
                BigDecimal.TEN, 1, BigDecimal.TEN, BigDecimal.ZERO, "OK",
                BigDecimal.TEN, BigDecimal.TEN, true, true, true, null, true);
    }
}
