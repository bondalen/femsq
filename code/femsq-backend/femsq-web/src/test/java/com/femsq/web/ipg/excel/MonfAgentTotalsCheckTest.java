package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import com.femsq.database.model.IpgLdMStcPart;
import com.femsq.database.model.IpgLdMStcPartMember;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.11.9.2: внутренняя сверка блока итогов агента.
 */
class MonfAgentTotalsCheckTest {

    private static final BigDecimal ETALON_YEAR = new BigDecimal("1119067.04469625");
    private static final BigDecimal ETALON_MONTHS = new BigDecimal("1119067.04469627");

    @Test
    void etalonRow8YearMonthsIsClassA() {
        MonfAgentTotalsCheck.Result result = MonfAgentTotalsCheck.check(
                List.of(total(8, ETALON_YEAR, ETALON_MONTHS)),
                MonfStcFilterProfile.all(),
                Map.of());
        assertTrue(result.refused());
        assertEquals(1, result.aCount());
        MonfAgentTotalsCheck.Axis axis = result.refuseAxes().get(0);
        assertEquals(MonfAgentTotalsCheck.AxisKind.YEAR_MONTHS, axis.kind());
        assertEquals(8, axis.excelRow());
        assertEquals(0, new BigDecimal("-0.00000002").compareTo(axis.delta()));
        List<String> refuse = MonfAgentTotalsHodLog.refuseLines(result);
        assertTrue(refuse.get(0).contains("строка Excel 8"));
        assertTrue(refuse.get(0).contains(MonfGhpHodLog.YEAR_MONTHS_MISMATCH));
        assertTrue(MonfAgentTotalsHodLog.closing(result).contains("строка Excel 8"));
    }

    @Test
    void quantumYearMonthsIsConsistentWithoutFix() {
        BigDecimal year = new BigDecimal("100.00000000");
        BigDecimal months = new BigDecimal("100.00000001");
        MonfAgentTotalsCheck.Result result = MonfAgentTotalsCheck.check(
                List.of(
                        total(8, year, year),
                        cost(9, "Статья 25", 201, year, months)),
                MonfStcFilterProfile.all(),
                Map.of());
        assertFalse(result.refused());
        assertEquals(1, result.qCount());
        assertTrue(MonfAgentTotalsHodLog.quantumLines(result).get(0).contains("округление"));
        assertEquals("Готово · итоги агента согласованы · округление 1",
                MonfAgentTotalsHodLog.closing(result));
    }

    @Test
    void rootsVersusTotalQuantumYearIsClassQ() {
        List<ImpIpgLoadMonfAggRowInsert> rows = List.of(
                total(8, new BigDecimal("10.00000000"), new BigDecimal("10.00000000")),
                cost(9, "Подрядные работы", 195, new BigDecimal("6.00000000"), new BigDecimal("6.00000000")),
                cost(14, "Оборудование", 172, new BigDecimal("3.00000000"), new BigDecimal("3.00000000")),
                cost(24, "Прочие", 187, new BigDecimal("1.00000001"), new BigDecimal("1.00000001")));
        MonfAgentTotalsCheck.Result result = MonfAgentTotalsCheck.check(
                rows, MonfStcFilterProfile.triplet(), Map.of(195, "Подрядные работы"));
        assertFalse(result.refused());
        assertTrue(result.quantumAxes().stream().anyMatch(
                a -> a.kind() == MonfAgentTotalsCheck.AxisKind.TOTAL_VS_ROOTS
                        && "год".equals(a.period())));
    }

    @Test
    void closedParentsMustEqualSumChildren() {
        List<ImpIpgLoadMonfAggRowInsert> rows = part6Balanced();
        MonfAgentTotalsCheck.Result result = MonfAgentTotalsCheck.check(
                rows, part6(), Map.of());
        assertFalse(result.refused());
        assertTrue(result.axes().stream().anyMatch(
                a -> a.kind() == MonfAgentTotalsCheck.AxisKind.PARENT_SUM
                        && a.klass() == MonfAgentTotalsCheck.Klass.OK
                        && a.label().contains("195")));
        assertTrue(result.axes().stream().anyMatch(
                a -> a.kind() == MonfAgentTotalsCheck.AxisKind.PARENT_SUM
                        && a.klass() == MonfAgentTotalsCheck.Klass.OK
                        && a.label().contains("182")));
    }

    @Test
    void inclusiveChildrenAreNotAddedToParent() {
        List<ImpIpgLoadMonfAggRowInsert> rows = new ArrayList<>(part6Balanced());
        rows.add(cost(23, "Оборудование поставки Подрядчика", 227,
                new BigDecimal("50.00000000"), new BigDecimal("50.00000000")));
        MonfAgentTotalsCheck.Result result = MonfAgentTotalsCheck.check(rows, part6(), Map.of());
        assertFalse(result.refused());
        assertTrue(result.axes().stream().noneMatch(
                a -> a.kind() == MonfAgentTotalsCheck.AxisKind.PARENT_SUM
                        && a.label().contains("172")));
    }

    @Test
    void missingBreakdownIsClassS() {
        List<ImpIpgLoadMonfAggRowInsert> rows = List.of(
                total(8, new BigDecimal("10.00000000"), new BigDecimal("10.00000000")),
                cost(9, "Подрядные работы", 195, new BigDecimal("6.00000000"), new BigDecimal("6.00000000")),
                cost(14, "Оборудование", 172, new BigDecimal("3.00000000"), new BigDecimal("3.00000000")),
                cost(24, "Прочие", 187, new BigDecimal("1.00000000"), new BigDecimal("1.00000000")),
                cost(10, "Подрядные работы: Подрядные работы", 182,
                        new BigDecimal("5.00000000"), new BigDecimal("5.00000000")));
        MonfAgentTotalsCheck.Result result = MonfAgentTotalsCheck.check(rows, part6(), Map.of());
        assertTrue(result.refused());
        assertTrue(result.sCount() > 0);
        assertTrue(MonfAgentTotalsHodLog.refuseLines(result).stream()
                .anyMatch(line -> line.contains(MonfAgentTotalsHodLog.NO_BREAKDOWN)));
    }

    @Test
    void missingTotalIsRefused() {
        MonfAgentTotalsCheck.Result result = MonfAgentTotalsCheck.check(
                List.of(cost(9, "Подрядные работы", 195,
                        new BigDecimal("1.00000000"), new BigDecimal("1.00000000"))),
                MonfStcFilterProfile.all(),
                Map.of());
        assertTrue(result.refused());
        assertTrue(result.axes().stream().anyMatch(
                a -> a.kind() == MonfAgentTotalsCheck.AxisKind.MISSING_TOTAL));
    }

    private static List<ImpIpgLoadMonfAggRowInsert> part6Balanced() {
        BigDecimal work = new BigDecimal("6.00000000");
        BigDecimal nested = new BigDecimal("5.00000000");
        BigDecimal mat = new BigDecimal("1.00000000");
        BigDecimal a = new BigDecimal("4.00000000");
        BigDecimal b = new BigDecimal("1.00000000");
        BigDecimal equ = new BigDecimal("3.00000000");
        BigDecimal oth = new BigDecimal("1.00000000");
        BigDecimal tot = new BigDecimal("10.00000000");
        return List.of(
                total(8, tot, tot),
                cost(9, "Подрядные работы", 195, work, work),
                cost(10, "Подрядные работы: Подрядные работы", 182, nested, nested),
                cost(11, "Подрядные работы (включая материалы)", 226, a, a),
                cost(12, "Материалы поставки Заказчика", 244, b, b),
                cost(13, "Материалы, ОПИ поставки Заказчика", 169, mat, mat),
                cost(14, "Оборудование", 172, equ, equ),
                cost(24, "Прочие", 187, oth, oth));
    }

    private static MonfStcFilterProfile part6() {
        List<IpgLdMStcPartMember> members = List.of(
                new IpgLdMStcPartMember(195, "SUM", 212),
                new IpgLdMStcPartMember(172, "SUM", 212),
                new IpgLdMStcPartMember(187, "SUM", 212),
                new IpgLdMStcPartMember(182, "SUM", 195),
                new IpgLdMStcPartMember(169, "SUM", 195),
                new IpgLdMStcPartMember(226, "SUM", 182),
                new IpgLdMStcPartMember(244, "SUM", 182),
                new IpgLdMStcPartMember(227, "INCLUSIVE", 172),
                new IpgLdMStcPartMember(233, "INCLUSIVE", 172));
        List<Integer> keys = members.stream().map(IpgLdMStcPartMember::stcKey).toList();
        IpgLdMStcPart part = new IpgLdMStcPart(
                6, "051 закрытый 195=182+169", null, null, false, keys, members);
        return MonfStcFilterProfile.fromPart(part);
    }

    private static ImpIpgLoadMonfAggRowInsert total(int excelRow, BigDecimal year, BigDecimal monthSum) {
        return ImpIpgLoadMonfAggRowInsert.auto(
                9, 1, excelRow, "ВСЕГО по ООО\"Газпром инвест\"", null, year,
                null, "OK", "MATCH", monthsOf(monthSum), ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL);
    }

    private static ImpIpgLoadMonfAggRowInsert cost(
            int excelRow, String name, int stc, BigDecimal year, BigDecimal monthSum) {
        return ImpIpgLoadMonfAggRowInsert.auto(
                9, 1, excelRow, name, null, year, stc, "OK", "MATCH",
                monthsOf(monthSum), ImpIpgLoadMonfAggRowInsert.ROLE_COST);
    }

    private static List<BigDecimal> monthsOf(BigDecimal sum) {
        List<BigDecimal> months = new ArrayList<>(12);
        months.add(sum);
        for (int i = 1; i < 12; i++) {
            months.add(BigDecimal.ZERO);
        }
        return months;
    }
}
