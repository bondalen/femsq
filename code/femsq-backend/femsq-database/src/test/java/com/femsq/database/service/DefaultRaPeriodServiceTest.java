package com.femsq.database.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.femsq.database.dao.RaPeriodDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.RaPeriod;
import com.femsq.database.model.RaPeriodMonthLookup;
import com.femsq.database.model.RaPeriodSender;
import com.femsq.database.model.RaPeriodYearLookup;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Unit-тесты правил §7.2 (дубль / delete / p).
 */
class DefaultRaPeriodServiceTest {

    @Test
    void requireP_trimsAndRejectsBlank() {
        assertEquals("1-я половина", DefaultRaPeriodService.requireP(" 1-я половина "));
        assertThrows(DaoException.class, () -> DefaultRaPeriodService.requireP("  "));
        assertThrows(DaoException.class, () -> DefaultRaPeriodService.requireP(null));
    }

    @Test
    void create_blocksDuplicate() {
        FakeDao dao = new FakeDao();
        dao.duplicate = true;
        DefaultRaPeriodService service = new DefaultRaPeriodService(dao);
        DaoException ex =
                assertThrows(DaoException.class, () -> service.create(28, 12, "1-я половина"));
        assertTrue(ex.getMessage().contains("уже есть"));
    }

    @Test
    void delete_blocksWhenRaReferencesExist() {
        FakeDao dao = new FakeDao();
        dao.raCount = 3;
        DefaultRaPeriodService service = new DefaultRaPeriodService(dao);
        DaoException ex = assertThrows(DaoException.class, () -> service.delete(233));
        assertTrue(ex.getMessage().contains("ra=3"));
    }

    @Test
    void delete_okWhenNoReferences() {
        FakeDao dao = new FakeDao();
        dao.deleted = true;
        DefaultRaPeriodService service = new DefaultRaPeriodService(dao);
        assertTrue(service.delete(999));
    }

    @Test
    void senders_delegatesToDao() {
        FakeDao dao = new FakeDao();
        dao.senders =
                List.of(new RaPeriodSender(125, 5, "Газпром добыча Ноябрьск, ООО", 1, 0));
        DefaultRaPeriodService service = new DefaultRaPeriodService(dao);
        List<RaPeriodSender> result = service.senders(125);
        assertEquals(1, result.size());
        assertEquals(5, result.get(0).ogKey());
        assertEquals(1, result.get(0).raCount());
    }

    @Test
    void update_rejectsMissingKey() {
        FakeDao dao = new FakeDao();
        DefaultRaPeriodService service = new DefaultRaPeriodService(dao);
        DaoException ex =
                assertThrows(DaoException.class, () -> service.update(404, 28, 12, "1-я половина"));
        assertTrue(ex.getMessage().contains("не найден"));
    }

    private static final class FakeDao implements RaPeriodDao {
        boolean duplicate;
        int raCount;
        int rcCount;
        boolean deleted;
        List<RaPeriodSender> senders = List.of();

        @Override
        public List<RaPeriod> findAll() {
            return List.of();
        }

        @Override
        public Optional<RaPeriod> findByKey(int key) {
            return Optional.empty();
        }

        @Override
        public boolean existsDuplicate(int y, int m, String p, Integer excludeKey) {
            return duplicate;
        }

        @Override
        public int countRaByPeriod(int periodKey) {
            return raCount;
        }

        @Override
        public int countRaChangeByPeriod(int periodKey) {
            return rcCount;
        }

        @Override
        public RaPeriod insert(int y, int m, String p) {
            throw new UnsupportedOperationException();
        }

        @Override
        public RaPeriod update(int key, int y, int m, String p) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean delete(int key) {
            return deleted;
        }

        @Override
        public List<RaPeriodYearLookup> findYearLookups() {
            return List.of();
        }

        @Override
        public List<RaPeriodMonthLookup> findMonthLookups() {
            return List.of();
        }

        @Override
        public List<RaPeriodSender> findSendersByPeriod(int periodKey) {
            return senders;
        }
    }
}
