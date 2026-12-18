package com.femsq.database.service;

import com.femsq.database.dao.RaSignMapDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.RaSignCatalog;
import com.femsq.database.model.RaSignMap;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Реализация {@link RaSignMapService}.
 */
public class DefaultRaSignMapService implements RaSignMapService {

    private static final Logger log = Logger.getLogger(DefaultRaSignMapService.class.getName());

    private final RaSignMapDao raSignMapDao;

    /**
     * @param raSignMapDao DAO
     */
    public DefaultRaSignMapService(RaSignMapDao raSignMapDao) {
        this.raSignMapDao = Objects.requireNonNull(raSignMapDao, "raSignMapDao");
    }

    @Override
    public List<RaSignMap> listAll() {
        return raSignMapDao.findAll();
    }

    @Override
    public RaSignCatalog loadCatalog() {
        try {
            List<RaSignMap> rows = raSignMapDao.findAll();
            if (rows.isEmpty()) {
                log.warning("ags.ra_sign_map пуст — используем RaSignCatalog.defaults()");
            }
            return RaSignCatalog.fromRows(rows);
        } catch (DaoException exception) {
            log.log(Level.WARNING,
                    "Не удалось прочитать ags.ra_sign_map — fallback на defaults()", exception);
            return RaSignCatalog.defaults();
        }
    }

    @Override
    public RaSignCatalog loadCatalog(Connection connection) throws SQLException {
        try {
            List<RaSignMap> rows = raSignMapDao.findAll(connection);
            if (rows.isEmpty()) {
                log.warning("ags.ra_sign_map пуст (TX) — используем RaSignCatalog.defaults()");
            }
            return RaSignCatalog.fromRows(rows);
        } catch (SQLException exception) {
            // Таблица ещё не создана на старом стенде: не валим reconcile.
            log.log(Level.WARNING,
                    "Ошибка чтения ags.ra_sign_map в TX — fallback на defaults()", exception);
            return RaSignCatalog.defaults();
        }
    }
}