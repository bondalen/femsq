package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.6.9.13.0.3 I-block C+T.
 */
class MonfBlockIdentityGateTest {

    @Test
    void identifiesRootWhenTOkAndNoCostParts() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root), MonfStcFilterProfile.all());
        assertEquals(1, result.rootsChecked());
        assertEquals(1, result.identified());
        assertTrue(result.identifiedRootKeys().contains(1));
        assertEquals(1, result.tOk() + result.tQuantum() + result.tAuthor());
        assertTrue(result.cSkipped() >= 1);
    }

    @Test
    void blocksWhenYearMonthsHardMismatch() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "100", "1");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root), MonfStcFilterProfile.all());
        assertEquals(1, result.rootsChecked());
        assertEquals(0, result.identified());
        assertTrue(result.tBlocked() >= 1 || result.tStruct() >= 1);
        assertTrue(result.rows().get(0).iilmrBlockHard() || result.tStruct() >= 1);
    }

    /**
     * Квант копейки оси T проходит проверку и пишет читаемую строку «Хода».
     */
    @Test
    void quantumFixYearMonthsWritesReadableHodLine() {
        ImpIpgLoadMonfRow root = new ImpIpgLoadMonfRow(
                1, 1, 1, 9460, "051-2007229", "root", new BigDecimal("10"),
                null, null, null, null,
                new BigDecimal("10.00000001"), null, null, null, null, null, null, null, null, null, null, null,
                1, null, null, 1, "ROOT", null, false, 9460, 9480, null, null);
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root), MonfStcFilterProfile.all());
        assertEquals(1, result.tQuantum(), result.logLines().toString());
        assertTrue(result.identifiedRootKeys().contains(1), result.logLines().toString());
        String hod = String.join("\n", result.logLines());
        assertTrue(hod.contains("051-2007229"), hod);
        assertTrue(hod.contains("строка Excel 9460"), hod);
        assertTrue(hod.contains("разница"), hod);
        assertFalse(hod.contains("I-block row"), hod);
        assertFalse(hod.contains("AGG_QUANTUM_FIX"), hod);
        assertFalse(hod.contains("δ="), hod);
        assertEquals(0, new BigDecimal("10").compareTo(result.rows().get(0).iilmrLimYear()));
    }

    @Test
    void authorFixKeepsYearAndDoesNotIdentify() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10.01");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root), MonfStcFilterProfile.triplet());
        assertEquals(1, result.tAuthor());
        assertEquals(0, result.identified());
        assertEquals(0, new BigDecimal("10").compareTo(result.rows().get(0).iilmrLimYear()));
        assertTrue(result.rows().get(0).iilmrBlockHard());
    }

    @Test
    void nakedAllSkipsAxisCEvenWhenPartsDoNotSum() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10");
        ImpIpgLoadMonfRow c1 = cost(2, 12, 195, "6");
        ImpIpgLoadMonfRow c2 = cost(3, 13, 172, "1");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, c1, c2), MonfStcFilterProfile.all());
        assertTrue(result.identifiedRootKeys().contains(1));
        assertEquals(0, result.cBlocked());
        assertTrue(result.cSkipped() >= 1);
        assertFalse(result.sumCheckPerformed());
        assertTrue(result.logLines().stream().anyMatch(s -> s.contains("не выполнялась")));
    }

    @Test
    void tripletChecksAxisCAndBlocksMismatch() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10");
        ImpIpgLoadMonfRow c1 = cost(2, 12, 195, "3");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, c1), MonfStcFilterProfile.triplet());
        assertFalse(result.identifiedRootKeys().contains(1));
        assertTrue(result.cBlocked() >= 1);
        assertTrue(result.sumCheckPerformed());
        assertTrue(result.logLines().stream().anyMatch(s -> s.contains("слагаемые не равны родителю")));
        assertTrue(result.logLines().stream().noneMatch(s -> s.contains("Всего 0")));
        assertTrue(result.logLines().stream().anyMatch(s -> s.contains("Всего 10")));
    }

    @Test
    void tripletAuthorMismatchDoesNotIdentify() {
        // δ = 0.5 млн: зона A (ε_q < |δ| ≤ ε_block), год не меняем, блок не identified.
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10");
        ImpIpgLoadMonfRow c1 = cost(2, 12, 195, "6");
        ImpIpgLoadMonfRow c2 = cost(3, 13, 172, "3.5");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, c1, c2), MonfStcFilterProfile.triplet());
        assertEquals(1, result.cAuthor());
        assertEquals(0, result.identified());
        assertTrue(result.rows().get(0).iilmrBlockHard());
        assertEquals(0, new BigDecimal("10").compareTo(result.rows().get(0).iilmrLimYear()));
    }

    @Test
    void tripletIdentifiesWhenCanonPartsSum() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10");
        ImpIpgLoadMonfRow c1 = cost(2, 12, 195, "6");
        ImpIpgLoadMonfRow c2 = cost(3, 13, 172, "4");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, c1, c2), MonfStcFilterProfile.triplet());
        assertTrue(result.identifiedRootKeys().contains(1));
        assertEquals(0, result.cBlocked());
    }

    @Test
    void duplicateKeyInBlockIsError() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10");
        ImpIpgLoadMonfRow a = cost(2, 12, 182, "6");
        ImpIpgLoadMonfRow nested = cost(3, 13, 182, "6");
        ImpIpgLoadMonfRow e = cost(4, 14, 172, "4");
        MonfStcFilterProfile profile = MonfStcFilterProfile.fromPart(
                new com.femsq.database.model.IpgLdMStcPart(
                        9, "051", null, null, false,
                        List.of(182, 172, 187),
                        List.of(
                                new com.femsq.database.model.IpgLdMStcPartMember(182, "SUM", 212),
                                new com.femsq.database.model.IpgLdMStcPartMember(172, "SUM", 212),
                                new com.femsq.database.model.IpgLdMStcPartMember(187, "SUM", 212))));
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, a, nested, e), profile);
        assertFalse(result.identifiedRootKeys().contains(1));
        assertTrue(result.cBlocked() >= 1);
        assertTrue(result.logLines().stream().anyMatch(s -> s.contains("повтор ключа")));
        assertTrue(result.logLines().stream().anyMatch(s -> s.contains("Рассогласованность сумм в блоке стройки")));
    }

    @Test
    void nested195And182SumWhenClosed() {
        ImpIpgLoadMonfRow root = rootWithMonths(1, 10, "10", "10");
        ImpIpgLoadMonfRow work = cost(2, 12, 195, "6");
        ImpIpgLoadMonfRow pod = cost(3, 13, 182, "4");
        ImpIpgLoadMonfRow opi = cost(4, 14, 169, "2");
        ImpIpgLoadMonfRow eq = cost(5, 15, 172, "4");
        MonfStcFilterProfile profile = MonfStcFilterProfile.fromPart(
                new com.femsq.database.model.IpgLdMStcPart(
                        9, "051", null, null, false,
                        List.of(195, 182, 169, 172, 187),
                        List.of(
                                new com.femsq.database.model.IpgLdMStcPartMember(195, "SUM", 212),
                                new com.femsq.database.model.IpgLdMStcPartMember(182, "SUM", 195),
                                new com.femsq.database.model.IpgLdMStcPartMember(169, "SUM", 195),
                                new com.femsq.database.model.IpgLdMStcPartMember(172, "SUM", 212),
                                new com.femsq.database.model.IpgLdMStcPartMember(187, "SUM", 212))));
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, work, pod, opi, eq), profile);
        assertTrue(result.identifiedRootKeys().contains(1), result.logLines().toString());
        assertEquals(0, result.cBlocked());
    }

    @Test
    void inclusiveLogisticsOverEmptyParentIsHardAndShowsExcelRows() {
        ImpIpgLoadMonfRow root = rootNamed(1, 13, 99, "051-2002669", "3");
        ImpIpgLoadMonfRow eq = costNamed(2, 13, 105, 172, "Оборудование:", "3");
        ImpIpgLoadMonfRow logi = costNamed(3, 13, 109, 167, "Логистические затраты", "3");
        MonfBlockHodContext ctx = new MonfBlockHodContext(
                List.of(new MonfSkippedCostRow(106, 233, "Оборудование поставки Заказчика")),
                Map.of(13, "ИД"),
                Map.of(233, "Оборудование поставки Заказчика", 167, "Логистические затраты"));
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, eq, logi), filter051Closed(), ctx);
        assertFalse(result.identifiedRootKeys().contains(1), result.logLines().toString());
        assertTrue(result.cBlocked() >= 1);
        String hod = String.join("\n", result.logLines());
        assertTrue(hod.contains("Рассогласованность сумм в блоке стройки"), hod);
        assertTrue(hod.contains("051-2002669"), hod);
        assertTrue(hod.contains("схема ИД"), hod);
        assertTrue(hod.contains("строка Excel 99"), hod);
        assertTrue(hod.contains("строка Excel 106"), hod);
        assertTrue(hod.contains("строка Excel 109"), hod);
        assertTrue(hod.contains("«кроме того» больше родителя"), hod);
        assertTrue(hod.contains("Всего 3"), hod);
        assertFalse(hod.contains("Всего 0"), hod);
        assertTrue(hod.contains("Приложение суммы не подставляет"), hod);
        assertTrue(result.rows().get(0).iilmrBlockHard());
        assertEquals(1, result.failCards().size());
        assertTrue(result.failCards().get(0).title().contains("051-2002669"));
        assertTrue(result.failCards().get(0).title().contains("строка Excel 99"));
    }

    @Test
    void inclusivePassesWhenEmptyParentFilledWithThree() {
        ImpIpgLoadMonfRow root = rootNamed(1, 13, 99, "051-2002669", "3");
        ImpIpgLoadMonfRow eq = costNamed(2, 13, 105, 172, "Оборудование:", "3");
        ImpIpgLoadMonfRow parent = costNamed(4, 13, 106, 233, "Оборудование поставки Заказчика", "3");
        ImpIpgLoadMonfRow logi = costNamed(3, 13, 109, 167, "Логистические затраты", "3");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, eq, parent, logi), filter051Closed());
        assertTrue(result.identifiedRootKeys().contains(1), result.logLines().toString());
        assertEquals(0, result.cBlocked());
    }

    @Test
    void work195Without182PassesWhenEqualsOpi() {
        ImpIpgLoadMonfRow root = rootNamed(1, 12, 11080, "051-2005420", "112.904");
        ImpIpgLoadMonfRow work = costNamed(2, 12, 11081, 195, "Подрядные работы", "0.064");
        ImpIpgLoadMonfRow opi = costNamed(3, 12, 11085, 169, "Материалы, ОПИ поставки Заказчика", "0.064");
        ImpIpgLoadMonfRow eq = costNamed(4, 12, 11086, 172, "Оборудование", "24.19");
        ImpIpgLoadMonfRow oth = costNamed(5, 12, 11096, 187, "Прочие", "88.65");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(root, work, opi, eq, oth), filter051Closed());
        assertTrue(result.identifiedRootKeys().contains(1), result.logLines().toString());
        assertEquals(0, result.cBlocked());
        assertTrue(result.logLines().stream().noneMatch(s -> s.contains("051-2005420")));
    }

    @Test
    void clearsStickyBlockHardWhenAxesPassOnTriplet() {
        ImpIpgLoadMonfRow sticky = new ImpIpgLoadMonfRow(
                1, 1, 1, 10, "051-1", "root", new BigDecimal("10"),
                null, null, null, null,
                new BigDecimal("10"), null, null, null, null, null, null, null, null, null, null, null,
                1, null, null, 1, "ROOT", null, true, 10, 30, null, null);
        ImpIpgLoadMonfRow c1 = cost(2, 12, 195, "6");
        ImpIpgLoadMonfRow c2 = cost(3, 13, 172, "4");
        MonfBlockIdentityGate.Result result = MonfBlockIdentityGate.evaluate(
                List.of(sticky, c1, c2), MonfStcFilterProfile.triplet());
        assertTrue(result.identifiedRootKeys().contains(1));
        assertFalse(result.rows().get(0).iilmrBlockHard());
    }

    private static ImpIpgLoadMonfRow rootWithMonths(
            int key, int excelRow, String year, String m01) {
        BigDecimal y = new BigDecimal(year);
        BigDecimal m = new BigDecimal(m01);
        return new ImpIpgLoadMonfRow(
                key, 1, 1, excelRow, "051-1", "root", y,
                null, null, null, null,
                m, null, null, null, null, null, null, null, null, null, null, null,
                1, null, null, 1, "ROOT", null, false, excelRow, excelRow + 20, null, null);
    }

    private static ImpIpgLoadMonfRow cost(int key, int excelRow, int stc, String lim) {
        return costNamed(key, 1, excelRow, stc, "c", lim);
    }

    private static ImpIpgLoadMonfRow rootNamed(
            int key, int sh, int excelRow, String code, String year) {
        BigDecimal y = new BigDecimal(year);
        return new ImpIpgLoadMonfRow(
                key, 1, sh, excelRow, code, "root", y,
                null, null, null, null,
                y, null, null, null, null, null, null, null, null, null, null, null,
                1, null, null, 1, "ROOT", null, false, excelRow, excelRow + 29, null, null);
    }

    private static ImpIpgLoadMonfRow costNamed(
            int key, int sh, int excelRow, int stc, String name, String lim) {
        BigDecimal l = new BigDecimal(lim);
        return new ImpIpgLoadMonfRow(
                key, 1, sh, excelRow, null, name, l,
                null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, stc, null, null, "COST", null, false, null, null, null, null);
    }

    /** Закрытый фильтр 051: 195=182+169, inclusive 233→167. */
    private static MonfStcFilterProfile filter051Closed() {
        return MonfStcFilterProfile.fromPart(
                new com.femsq.database.model.IpgLdMStcPart(
                        6, "051", null, null, false,
                        List.of(195, 182, 169, 172, 187, 233, 167, 226, 244),
                        List.of(
                                new com.femsq.database.model.IpgLdMStcPartMember(195, "SUM", 212),
                                new com.femsq.database.model.IpgLdMStcPartMember(182, "SUM", 195),
                                new com.femsq.database.model.IpgLdMStcPartMember(169, "SUM", 195),
                                new com.femsq.database.model.IpgLdMStcPartMember(226, "SUM", 182),
                                new com.femsq.database.model.IpgLdMStcPartMember(244, "SUM", 182),
                                new com.femsq.database.model.IpgLdMStcPartMember(172, "SUM", 212),
                                new com.femsq.database.model.IpgLdMStcPartMember(187, "SUM", 212),
                                new com.femsq.database.model.IpgLdMStcPartMember(233, "INCLUSIVE", 172),
                                new com.femsq.database.model.IpgLdMStcPartMember(167, "INCLUSIVE", 233))));
    }
}
