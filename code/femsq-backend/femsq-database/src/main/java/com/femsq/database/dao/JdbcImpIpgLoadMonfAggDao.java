package com.femsq.database.dao;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoadMonfAgg;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC {@link ImpIpgLoadMonfAggDao} (C2 §6.6.9).
 */
public class JdbcImpIpgLoadMonfAggDao implements ImpIpgLoadMonfAggDao {

    private static final Logger log = Logger.getLogger(JdbcImpIpgLoadMonfAggDao.class.getName());

    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    public JdbcImpIpgLoadMonfAggDao(
            ConnectionFactory connectionFactory,
            DatabaseConfigurationService configurationService) {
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

    private String selectCols() {
        return "SELECT iilmaKey, iilmaMonf, iilmaScheme, iilmaNum, iilmaStart, iilmaEnd,"
                + " iilmaNote, iilmaCreated FROM " + q("impIpgLoadMonfAgg");
    }

    @Override
    public List<ImpIpgLoadMonfAgg> findByMonf(int monfKey) {
        String sql = selectCols() + " WHERE iilmaMonf = ? ORDER BY iilmaNum, iilmaKey";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, monfKey);
            return mapAll(statement);
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать impIpgLoadMonfAgg по monf=" + monfKey, exception);
        }
    }

    @Override
    public Optional<ImpIpgLoadMonfAgg> findByKey(int iilmaKey) {
        String sql = selectCols() + " WHERE iilmaKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iilmaKey);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать impIpgLoadMonfAgg=" + iilmaKey, exception);
        }
    }

    @Override
    public ImpIpgLoadMonfAgg insert(
            int monfKey, Integer schemeKey, int num, int startRow, int endRow, String note) {
        if (endRow < startRow) {
            throw new DaoException("iilmaEnd < iilmaStart");
        }
        String sql = "INSERT INTO " + q("impIpgLoadMonfAgg")
                + " (iilmaMonf, iilmaScheme, iilmaNum, iilmaStart, iilmaEnd, iilmaNote)"
                + " VALUES (?,?,?,?,?,?)";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, monfKey);
            setIntOrNull(statement, 2, schemeKey);
            statement.setInt(3, num);
            statement.setInt(4, startRow);
            statement.setInt(5, endRow);
            setNvarchar(statement, 6, note);
            statement.executeUpdate();
            int key = readGeneratedKey(statement);
            log.info(() -> "insert impIpgLoadMonfAgg key=" + key + " monf=" + monfKey);
            return findByKey(key).orElseThrow(() -> new DaoException("insert Agg: не прочитан key=" + key));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось создать impIpgLoadMonfAgg", exception);
        }
    }

    @Override
    public ImpIpgLoadMonfAgg update(
            int iilmaKey, Integer schemeKey, int num, int startRow, int endRow, String note) {
        if (endRow < startRow) {
            throw new DaoException("iilmaEnd < iilmaStart");
        }
        String sql = "UPDATE " + q("impIpgLoadMonfAgg")
                + " SET iilmaScheme=?, iilmaNum=?, iilmaStart=?, iilmaEnd=?, iilmaNote=? WHERE iilmaKey=?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            setIntOrNull(statement, 1, schemeKey);
            statement.setInt(2, num);
            statement.setInt(3, startRow);
            statement.setInt(4, endRow);
            setNvarchar(statement, 5, note);
            statement.setInt(6, iilmaKey);
            int updated = statement.executeUpdate();
            if (updated == 0) {
                throw new DaoException("impIpgLoadMonfAgg не найден: " + iilmaKey);
            }
            return findByKey(iilmaKey).orElseThrow();
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось обновить impIpgLoadMonfAgg=" + iilmaKey, exception);
        }
    }

    @Override
    public boolean delete(int iilmaKey) {
        String sql = "DELETE FROM " + q("impIpgLoadMonfAgg") + " WHERE iilmaKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iilmaKey);
            return statement.executeUpdate() > 0;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось удалить impIpgLoadMonfAgg=" + iilmaKey, exception);
        }
    }

    private List<ImpIpgLoadMonfAgg> mapAll(PreparedStatement statement) throws SQLException {
        List<ImpIpgLoadMonfAgg> rows = new ArrayList<>();
        try (ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                rows.add(mapRow(resultSet));
            }
        }
        return rows;
    }

    private static ImpIpgLoadMonfAgg mapRow(ResultSet resultSet) throws SQLException {
        Timestamp created = resultSet.getTimestamp("iilmaCreated");
        int scheme = resultSet.getInt("iilmaScheme");
        Integer schemeKey = resultSet.wasNull() ? null : scheme;
        return new ImpIpgLoadMonfAgg(
                resultSet.getInt("iilmaKey"),
                resultSet.getInt("iilmaMonf"),
                schemeKey,
                resultSet.getInt("iilmaNum"),
                resultSet.getInt("iilmaStart"),
                resultSet.getInt("iilmaEnd"),
                resultSet.getString("iilmaNote"),
                created == null ? null : created.toLocalDateTime());
    }

    private static void setIntOrNull(PreparedStatement statement, int index, Integer value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }

    private static void setNvarchar(PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.NVARCHAR);
        } else {
            statement.setString(index, value);
        }
    }

    private static int readGeneratedKey(PreparedStatement statement) throws SQLException {
        try (ResultSet keys = statement.getGeneratedKeys()) {
            if (!keys.next()) {
                throw new DaoException("INSERT без generated key");
            }
            return keys.getInt(1);
        }
    }
}
