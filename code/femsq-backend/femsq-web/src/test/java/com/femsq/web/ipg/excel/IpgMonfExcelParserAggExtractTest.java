package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import com.femsq.web.ipg.excel.IpgMonfExcelParser.AggExtractLine;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Extract AGG: строка «Всего» и 12 месяцев, C2 §6.11.9.1.
 */
class IpgMonfExcelParserAggExtractTest {

    @TempDir
    Path tempDir;

    @Test
    void extractKeepsAgentTotalAndMonths() throws Exception {
        Path file = tempDir.resolve("agg-totals.xlsx");
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Свод");
            Row h = sheet.createRow(0);
            h.createCell(0).setCellValue("Код");
            h.createCell(1).setCellValue("Наименование");
            h.createCell(2).setCellValue("Лимит КВ");
            Row total = sheet.createRow(7);
            total.createCell(1).setCellValue("ВСЕГО по ООО\"Газпром инвест\"");
            total.createCell(2).setCellValue(12.0);
            for (int i = 0; i < 12; i++) {
                total.createCell(3 + i).setCellValue(1.0);
            }
            Row cost = sheet.createRow(8);
            cost.createCell(1).setCellValue("Подрядные работы");
            cost.createCell(2).setCellValue(6.0);
            for (int i = 0; i < 12; i++) {
                cost.createCell(3 + i).setCellValue(0.5);
            }
            try (var out = Files.newOutputStream(file)) {
                wb.write(out);
            }
        }

        List<AggExtractLine> lines = new IpgMonfExcelParser().extractAggCostWindows(
                file, "Свод", "Лимит КВ", null, null, false, 1, List.of(new int[] {8, 9, 7}));

        assertEquals(2, lines.size());
        AggExtractLine total = lines.get(0);
        assertEquals(8, total.excelRow());
        assertTrue(total.isAgentTotal(), "name=" + total.name() + " role=" + total.role());
        assertEquals(ImpIpgLoadMonfAggRowInsert.ROLE_TOTAL, total.role());
        assertEquals(0, total.limYear().compareTo(new BigDecimal("12.00000000")));
        assertEquals(12, total.months().size());
        assertEquals(0, total.months().get(0).compareTo(new BigDecimal("1.00000000")));
        AggExtractLine cost = lines.get(1);
        assertEquals(9, cost.excelRow());
        assertEquals(ImpIpgLoadMonfAggRowInsert.ROLE_COST, cost.role());
        assertEquals(0, cost.months().get(11).compareTo(new BigDecimal("0.50000000")));
    }
}
