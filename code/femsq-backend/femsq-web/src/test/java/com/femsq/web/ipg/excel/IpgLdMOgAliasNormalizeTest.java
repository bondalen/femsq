package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.femsq.database.service.DefaultIpgLdMOgAliasService;
import org.junit.jupiter.api.Test;

/**
 * Unit: trim алиаса филиала LdM (§6.9.3.7).
 */
class IpgLdMOgAliasNormalizeTest {

    @Test
    void trimsWhitespace() {
        assertEquals("Северо-Запад", DefaultIpgLdMOgAliasService.normalizeAlias("  Северо-Запад  "));
    }

    @Test
    void blankBecomesNull() {
        assertNull(DefaultIpgLdMOgAliasService.normalizeAlias("   "));
        assertNull(DefaultIpgLdMOgAliasService.normalizeAlias(null));
        assertNull(DefaultIpgLdMOgAliasService.normalizeAlias(""));
    }
}
