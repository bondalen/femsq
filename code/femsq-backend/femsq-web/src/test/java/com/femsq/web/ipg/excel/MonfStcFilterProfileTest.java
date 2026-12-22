package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Unit §6.9.1.4 filter profile.
 */
class MonfStcFilterProfileTest {

    @Test
    void nullMeansAll() {
        MonfStcFilterProfile p = MonfStcFilterProfile.parse(null);
        assertEquals(MonfStcFilterProfile.Mode.ALL, p.mode());
        assertTrue(p.allowsPart(182));
        assertFalse(p.allowsPart(212));
    }

    @Test
    void tripletAllowsOnlyCanonParts() {
        MonfStcFilterProfile p = MonfStcFilterProfile.parse("TRIPLET");
        assertTrue(p.allowsPart(195));
        assertTrue(p.allowsPart(172));
        assertTrue(p.allowsPart(187));
        assertFalse(p.allowsPart(182));
        assertEquals("TRIPLET", p.serialize());
    }

    @Test
    void customRoundTrip() {
        MonfStcFilterProfile p = MonfStcFilterProfile.custom(Set.of(195, 182));
        assertEquals("CUSTOM:182,195", p.serialize()); // sorted keys
        MonfStcFilterProfile again = MonfStcFilterProfile.parse(p.serialize());
        assertTrue(again.allowsPart(182));
        assertFalse(again.allowsPart(172));
        assertFalse(again.checkEnabled());
    }

    @Test
    void partRefRoundTripWithoutRoles() {
        MonfStcFilterProfile p = MonfStcFilterProfile.parse("PART:7");
        assertEquals(MonfStcFilterProfile.Mode.PART, p.mode());
        assertEquals("PART:7", p.serialize());
        assertFalse(p.checkEnabled());
    }

    @Test
    void tripletEnablesSumCheck() {
        assertTrue(MonfStcFilterProfile.triplet().checkEnabled());
        assertFalse(MonfStcFilterProfile.all().checkEnabled());
    }
}
