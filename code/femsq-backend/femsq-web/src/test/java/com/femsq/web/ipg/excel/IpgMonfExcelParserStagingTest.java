package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.web.ipg.excel.IpgMonfExcelParser.StagingLine;
import com.femsq.web.ipg.excel.IpgMonfExcelParser.StagingOutcome;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Классификация parseStaging (§6.10 §4.5): PENDING / DETAIL / REV, без costIts-drop.
 */
class IpgMonfExcelParserStagingTest {

    @TempDir
    Path tempDir;

    @Test
    void parseStaging_classifiesMaskDetailRevAndSkipsObjZero() throws Exception {
        Path file = tempDir.resolve("monf-staging.xlsx");
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("sql");
            Row h = sheet.createRow(0);
            h.createCell(0).setCellValue("Код стройки");
            h.createCell(1).setCellValue("Наименование");
            h.createCell(2).setCellValue("лимит по итогам");
            row(sheet, 1, "014-2000001", "Стройка А", 10.5);
            row(sheet, 2, null, "ПИР под корнем", 2.0);
            row(sheet, 3, "014-2000001.0001", "Объект", 1.0);
            row(sheet, 4, "014-2000002", "СМР", 0.0);
            row(sheet, 5, "T800000101", "Проектные", 3.0);
            row(sheet, 6, "ИТОГО КВ", "свод", 100.0);
            try (var out = Files.newOutputStream(file)) {
                wb.write(out);
            }
        }

        StagingOutcome out = new IpgMonfExcelParser()
                .parseStaging(file, "sql", "по итогам", false, 1, null);

        assertEquals(1, out.objSkipped(), "objSkipped");
        assertTrue(out.zeroLimSkipped() >= 1, "zeroLimSkipped");

        long pending = out.mainRows().stream().filter(l -> "PENDING".equals(l.role())).count();
        long detail = out.mainRows().stream().filter(l -> "DETAIL".equals(l.role())).count();
        assertEquals(1, pending, "PENDING");
        assertEquals(1, detail, "DETAIL");
        assertTrue(out.revRows().size() >= 2, "rev size");

        StagingLine root = out.mainRows().stream()
                .filter(l -> "PENDING".equals(l.role()))
                .findFirst()
                .orElseThrow();
        assertEquals("014-2000001", root.code());
        assertTrue(root.limYear().compareTo(BigDecimal.ZERO) > 0);

        Optional<StagingLine> det = out.mainRows().stream()
                .filter(l -> "DETAIL".equals(l.role()))
                .findFirst();
        assertTrue(det.isPresent());
        assertEquals(null, det.get().code());

        assertTrue(out.revRows().stream().anyMatch(l -> "OTHER_CODE".equals(l.revReason())
                || "HDR_TOTAL".equals(l.revReason())));
        assertTrue(
                out.revRows().stream().anyMatch(l -> l.code() != null && l.code().startsWith("T8")),
                "T8 → rev");
    }

    private static void row(Sheet sheet, int r, String code, String name, double lim) {
        Row row = sheet.createRow(r);
        if (code != null) {
            row.createCell(0).setCellValue(code);
        }
        row.createCell(1).setCellValue(name);
        row.createCell(2).setCellValue(lim);
    }
}
