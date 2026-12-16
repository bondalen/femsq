package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Unit ссылок на колонки Excel (§6.6.9.9).
 */
class MonfExcelColumnRefTest {

    @Test
    void parsesLettersAndNumbers() {
        assertEquals(0, MonfExcelColumnRef.parseLetterOrNumber("A").orElseThrow());
        assertEquals(31, MonfExcelColumnRef.parseLetterOrNumber("AF").orElseThrow());
        assertEquals(31, MonfExcelColumnRef.parseLetterOrNumber("32").orElseThrow());
        assertTrue(MonfExcelColumnRef.parseLetterOrNumber("Код стройки").isEmpty());
    }

    @Test
    void lettersRoundTrip() {
        assertEquals("A", MonfExcelColumnRef.toLetters(0));
        assertEquals("AF", MonfExcelColumnRef.toLetters(31));
        assertEquals("Z", MonfExcelColumnRef.toLetters(25));
        assertEquals("AA", MonfExcelColumnRef.toLetters(26));
    }
}
