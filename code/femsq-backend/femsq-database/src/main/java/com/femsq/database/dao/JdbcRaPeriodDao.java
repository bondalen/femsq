package com.femsq.database.dao;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.RaPeriod;
import com.femsq.database.model.RaPeriodMonthLookup;
import com.femsq.database.model.RaPeriodSender;
import com.femsq.database.model.RaPeriodYearLookup;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC-реализация {@link RaPeriodDao} (C2 §7.2).
 */
public class JdbcRaPeriodDao implements RaPeriodDao {

    private static final Logger log = Logger.getLogger(JdbcRaPeriodDao.class.getName());

    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    /**
     * @param connectionFactory    фабрика
     * @param configurationService схема
     */
    public JdbcRaPeriodDao(
            ConnectionFactory connectionFactory, DatabaseConfigurationService configurationService) {
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory");
        this.configurationService = Objects.requireNonNull(configurationService, "configurationService");
    }

    private String schema() {
        try {
            String value = configurationService.loadConfig().schema();
            if (value == null || value.isBlank()) {
                return "ags";
            }
            return value.trim();
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            log.log(Level.WARNING, "Schema missing, default ags", exception);
            return "ags";
        }
    }

    private String q(String table) {
        return schema() + "." + table;
    }

    private String selectEnriched() {
        return "SELECT p.[key], p.y, p.m, p.p, p.rap_datePeriod, y.yyyy, m.mCs, "
                + "(CAST(y.yyyy AS nvarchar(20)) + N', ' + m.mCs + N', ' + p.p) AS label "
                + "FROM "
                + q("ra_period")
                + " p INNER JOIN "
                + q("yyyy")
                + " y ON p.y = y.yKey INNER JOIN "
                + q("mmmm")
                + " m ON p.m = m.mKey";
    }

    @Override
    public List<RaPeriod> findAll() {
        String sql = selectEnriched() + " ORDER BY p.[key] DESC";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            return mapAll(resultSet);
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось получить периоды отчётов", exception);
        }
    }

    @Override
    public Optional<RaPeriod> findByKey(int key) {
        String sql = selectEnriched() + " WHERE p.[key] = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, key);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать ra_period=" + key, exception);
        }
    }

    @Override
    public boolean existsDuplicate(int y, int m, String p, Integer excludeKey) {
        String sql =
                "SELECT COUNT(*) FROM "
                        + q("ra_period")
                        + " WHERE y = ? AND m = ? AND p = ?"
                        + (excludeKey != null ? " AND [key] <> ?" : "");
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, y);
            statement.setInt(2, m);
            statement.setString(3, p);
            if (excludeKey != null) {
                statement.setInt(4, excludeKey);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1) > 0;
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось проверить дубль ra_period", exception);
        }
    }

    @Override
    public int countRaByPeriod(int periodKey) {
        return countByPeriod(q("ra"), periodKey);
    }

    @Override
    public int countRaChangeByPeriod(int periodKey) {
        return countByPeriod(q("ra_change"), periodKey);
    }

    private int countByPeriod(String table, int periodKey) {
        String sql = "SELECT COUNT(*) FROM " + table + " WHERE ra_period = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, periodKey);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось посчитать ссылки на период=" + periodKey, exception);
        }
    }

    @Override
    public RaPeriod insert(int y, int m, String p) {
        // rap_datePeriod — computed (ags.fnRaPeriodDate), в INSERT не пишем.
        String sql = "INSERT INTO " + q("ra_period") + " (y, m, p) VALUES (?, ?, ?)";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, y);
            statement.setInt(2, m);
            statement.setString(3, p);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new DaoException("INSERT ra_period не вернул key");
                }
                int key = keys.getInt(1);
                return findByKey(key)
                        .orElseThrow(() -> new DaoException("ra_period не найден после insert: " + key));
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось создать ra_period", exception);
        }
    }

    @Override
    public RaPeriod update(int key, int y, int m, String p) {
        String sql = "UPDATE " + q("ra_period") + " SET y = ?, m = ?, p = ? WHERE [key] = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, y);
            statement.setInt(2, m);
            statement.setString(3, p);
            statement.setInt(4, key);
            int updated = statement.executeUpdate();
            if (updated == 0) {
                throw new DaoException("ra_period не найден: " + key);
            }
            return findByKey(key)
                    .orElseThrow(() -> new DaoException("ra_period не найден после update: " + key));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось обновить ra_period=" + key, exception);
        }
    }

    @Override
    public boolean delete(int key) {
        String sql = "DELETE FROM " + q("ra_period") + " WHERE [key] = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, key);
            return statement.executeUpdate() > 0;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось удалить ra_period=" + key, exception);
        }
    }

    @Override
    public List<RaPeriodYearLookup> findYearLookups() {
        String sql = "SELECT yKey, yyyy FROM " + q("yyyy") + " ORDER BY yyyy DESC, yKey DESC";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            List<RaPeriodYearLookup> result = new ArrayList<>();
            while (resultSet.next()) {
                result.add(new RaPeriodYearLookup(resultSet.getInt("yKey"), resultSet.getInt("yyyy")));
            }
            return List.copyOf(result);
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось получить lookup yyyy", exception);
        }
    }

    @Override
    public List<RaPeriodMonthLookup> findMonthLookups() {
        String sql = "SELECT mKey, mCs FROM " + q("mmmm") + " ORDER BY mKey";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            List<RaPeriodMonthLookup> result = new ArrayList<>();
            while (resultSet.next()) {
                result.add(new RaPeriodMonthLookup(resultSet.getInt("mKey"), resultSet.getString("mCs")));
            }
            return List.copyOf(result);
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось получить lookup mmmm", exception);
        }
    }

    @Override
    public List<RaPeriodSender> findSendersByPeriod(int periodKey) {
        // Access ra_period_sender: DISTINCT (period, sender) from ra ∪ ra_change;
        // + counts and ogNm for UI.
        String sql =
                "SELECT ? AS periodKey, x.ra_org_sender AS ogKey, o.ogNm, "
                        + "SUM(CASE WHEN x.src = N'ra' THEN 1 ELSE 0 END) AS raCount, "
                        + "SUM(CASE WHEN x.src = N'rc' THEN 1 ELSE 0 END) AS rcCount "
                        + "FROM ("
                        + "  SELECT ra_org_sender, N'ra' AS src FROM "
                        + q("ra")
                        + " WHERE ra_period = ? AND ra_org_sender IS NOT NULL "
                        + "  UNION ALL "
                        + "  SELECT ra_org_sender, N'rc' AS src FROM "
                        + q("ra_change")
                        + " WHERE ra_period = ? AND ra_org_sender IS NOT NULL"
                        + ") x "
                        + "LEFT JOIN "
                        + q("og")
                        + " o ON o.ogKey = x.ra_org_sender "
                        + "GROUP BY x.ra_org_sender, o.ogNm "
                        + "ORDER BY o.ogNm, x.ra_org_sender";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, periodKey);
            statement.setInt(2, periodKey);
            statement.setInt(3, periodKey);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<RaPeriodSender> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(
                            new RaPeriodSender(
                                    resultSet.getInt("periodKey"),
                                    resultSet.getInt("ogKey"),
                                    resultSet.getString("ogNm"),
                                    resultSet.getInt("raCount"),
                                    resultSet.getInt("rcCount")));
                }
                return List.copyOf(result);
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException(
                    "Не удалось получить отправителей периода=" + periodKey, exception);
        }
    }

    private static List<RaPeriod> mapAll(ResultSet resultSet) throws SQLException {
        List<RaPeriod> result = new ArrayList<>();
        while (resultSet.next()) {
            result.add(mapRow(resultSet));
        }
        return List.copyOf(result);
    }

    private static RaPeriod mapRow(ResultSet resultSet) throws SQLException {
        Date date = resultSet.getDate("rap_datePeriod");
        return new RaPeriod(
                resultSet.getInt("key"),
                resultSet.getInt("y"),
                resultSet.getInt("m"),
                resultSet.getString("p"),
                date != null ? date.toLocalDate() : null,
                resultSet.getString("label"),
                resultSet.getInt("yyyy"),
                resultSet.getString("mCs"));
    }
}
