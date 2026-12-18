package com.femsq.database.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Каталог признаков type=5: Excel ↔ домен / RA|RC.
 */
class RaSignCatalogTest {

    @Test
    void defaultsMapOaProchieToDomainCommaForm() {
        RaSignCatalog catalog = RaSignCatalog.defaults();
        assertEquals("ОА, прочие", catalog.toDomain("ОА прочие"));
        assertEquals("ОА", catalog.toDomain("ОА"));
        assertTrue(catalog.isRa("ОА прочие"));
        assertTrue(catalog.isRc("ОА изм"));
        assertFalse(catalog.isRa("ОА изм"));
    }

    @Test
    void rawExcelSignMustNotEqualDomainWithoutMapping() {
        assertNotEquals("ОА прочие", "ОА, прочие");
        assertEquals("ОА, прочие", RaSignCatalog.defaults().toDomain("ОА прочие"));
    }

    @Test
    void customExcelAliasMapsToSameDomain() {
        RaSignCatalog catalog = RaSignCatalog.fromRows(List.of(
                new RaSignMap(1, "ОА", "ОА", "RA", null),
                new RaSignMap(2, "ОА прочие", "ОА, прочие", "RA", null),
                new RaSignMap(3, "ОА Проч.", "ОА, прочие", "RA", "алиас свода"),
                new RaSignMap(4, "ОА изм", null, "RC", null)
        ));
        assertEquals("ОА, прочие", catalog.toDomain("ОА Проч."));
        assertTrue(catalog.isRaForDomain("ОА Проч.", "ОА, прочие"));
        assertTrue(catalog.isRaForDomain("ОА прочие", "ОА, прочие"));
        assertFalse(catalog.isRaForDomain("ОА", "ОА, прочие"));
    }

    @Test
    void emptyRowsFallBackToDefaults() {
        RaSignCatalog catalog = RaSignCatalog.fromRows(List.of());
        assertTrue(catalog.isKnown("ОА прочие"));
        assertEquals("ОА, прочие", catalog.toDomain("ОА прочие"));
    }
}
