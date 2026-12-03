package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

/**
 * Unit: пустой branchColumn → колонка филиала не ищется (§6.9.3.7).
 */
class IpgMonfBranchColumnSkipTest {

    @Test
    void blankBranchColumnReturnsMinusOne() throws Exception {
        IpgMonfExcelParser parser = new IpgMonfExcelParser();
        Method method = IpgMonfExcelParser.class.getDeclaredMethod(
                "findBranchColumn", Sheet.class, String.class);
        method.setAccessible(true);
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("t");
            sheet.createRow(0).createCell(0).setCellValue("Филиал");
            int blank = (int) method.invoke(parser, sheet, "  ");
            int nil = (int) method.invoke(parser, sheet, null);
            int found = (int) method.invoke(parser, sheet, "Филиал");
            assertTrue(blank < 0, "blank branchColumn must skip");
            assertTrue(nil < 0, "null branchColumn must skip");
            assertTrue(found >= 0, "configured branchColumn must resolve header");
        }
    }
}
