package com.femsq.web.audit.reconcile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.model.RaSignCatalog;
import com.femsq.database.model.RaSignMap;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Регрессия: Excel «ОА прочие» ↔ домен «ОА, прочие» через {@link RaSignCatalog}.
 */
class Type5RaTypeMappingTest {

    @Test
    void excelSignMapsToDomainCommaForm() {
        RaSignCatalog catalog = RaSignCatalog.defaults();
        assertEquals("ОА, прочие", catalog.toDomain("ОА прочие"));
        assertEquals("ОА", catalog.toDomain("ОА"));
    }

    @Test
    void rawExcelSignMustNotEqualDomainWithoutMapping() {
        assertNotEquals("ОА прочие", "ОА, прочие");
        assertEquals("ОА, прочие", RaSignCatalog.defaults().toDomain("ОА прочие"));
    }

    @Test
    void newExcelAliasReusesDomainWithoutForeverChanged() {
        RaSignCatalog catalog = RaSignCatalog.fromRows(List.of(
                new RaSignMap(1, "ОА прочие", "ОА, прочие", "RA", null),
                new RaSignMap(2, "ОА,прочие", "ОА, прочие", "RA", "вариант без пробела")
        ));
        assertEquals("ОА, прочие", catalog.toDomain("ОА,прочие"));
        assertTrue(catalog.isRaForDomain("ОА,прочие", "ОА, прочие"));
        assertEquals(catalog.toDomain("ОА прочие"), catalog.toDomain("ОА,прочие"));
    }
}
