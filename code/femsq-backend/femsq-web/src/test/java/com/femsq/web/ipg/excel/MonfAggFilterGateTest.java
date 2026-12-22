package com.femsq.web.ipg.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.exception.DaoException;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Фильтр ⊆ агрегация файла.
 */
class MonfAggFilterGateTest {

    @Test
    void allHasNoExtraKeys() {
        assertTrue(MonfAggFilterGate.extraKeys(MonfStcFilterProfile.all(), Set.of(195)).isEmpty());
    }

    @Test
    void tripletSubsetPasses() {
        MonfAggFilterGate.requireWithin(
                MonfStcFilterProfile.triplet(), Set.of(195, 172, 187, 182));
    }

    @Test
    void extraKeyRejected() {
        DaoException ex = assertThrows(
                DaoException.class,
                () -> MonfAggFilterGate.requireWithin(
                        MonfStcFilterProfile.triplet(), Set.of(172, 187)));
        assertTrue(ex.getMessage().contains("195"));
        assertEquals(1, MonfAggFilterGate.extraKeys(
                MonfStcFilterProfile.triplet(), Set.of(172, 187)).size());
    }
}
