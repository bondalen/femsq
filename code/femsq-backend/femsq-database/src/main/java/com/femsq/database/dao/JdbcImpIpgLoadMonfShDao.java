package com.femsq.database.dao;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC {@link ImpIpgLoadMonfShDao} (C2 §6.6.3).
 */
public class JdbcImpIpgLoadMonfShDao implements ImpIpgLoadMonfShDao {

    private static final Logger log = Logger.getLogger(JdbcImpIpgLoadMonfShDao.class.getName());

    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    public JdbcImpIpgLoadMonfShDao(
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
        return "SELECT iilmsKey, iilmsMonf, iilmsScheme, iilmsNum, iilmsStart, iilmsEnd,"
                + " iilmsNote, iilmsCreated FROM " + q("impIpgLoadMonfSh");
    }

    @Override
    public List<ImpIpgLoadMonfSh> findByMonf(int monfKey) {
        String sql = selectCols() + " WHERE iilmsMonf = ? ORDER BY iilmsNum, iilmsKey";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, monfKey);
            return mapAll(statement);
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать impIpgLoadMonfSh по monf=" + monfKey, exception);
        }
    }

    @Override
    public Optional<ImpIpgLoadMonfSh> findByKey(int iilmsKey) {
        String sql = selectCols() + " WHERE iilmsKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iilmsKey);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать impIpgLoadMonfSh=" + iilmsKey, exception);
        }
    }

    @Override
    public ImpIpgLoadMonfSh insert(
            int monfKey, int schemeKey, int num, int startRow, int endRow, String note) {
        if (endRow < startRow) {
            throw new DaoException("iilmsEnd < iilmsStart");
        }
        String sql = "INSERT INTO " + q("impIpgLoadMonfSh")
                + " (iilmsMonf, iilmsScheme, iilmsNum, iilmsStart, iilmsEnd, iilmsNote)"
                + " VALUES (?,?,?,?,?,?)";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, monfKey);
            statement.setInt(2, schemeKey);
            statement.setInt(3, num);
            statement.setInt(4, startRow);
            statement.setInt(5, endRow);
            setNvarchar(statement, 6, note);
            statement.executeUpdate();
            int key = readGeneratedKey(statement);
            log.info(() -> "insert impIpgLoadMonfSh key=" + key + " monf=" + monfKey);
            return findByKey(key).orElseThrow(() -> new DaoException("insert Sh: не прочитан key=" + key));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось создать impIpgLoadMonfSh", exception);
        }
    }

    @Override
    public ImpIpgLoadMonfSh update(
            int iilmsKey, int schemeKey, int num, int startRow, int endRow, String note) {
        if (endRow < startRow) {
            throw new DaoException("iilmsEnd < iilmsStart");
        }
        String sql = "UPDATE " + q("impIpgLoadMonfSh")
                + " SET iilmsScheme=?, iilmsNum=?, iilmsStart=?, iilmsEnd=?, iilmsNote=? WHERE iilmsKey=?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, schemeKey);
            statement.setInt(2, num);
            statement.setInt(3, startRow);
            statement.setInt(4, endRow);
            setNvarchar(statement, 5, note);
            statement.setInt(6, iilmsKey);
            int updated = statement.executeUpdate();
            if (updated == 0) {
                throw new DaoException("impIpgLoadMonfSh не найден: " + iilmsKey);
            }
            return findByKey(iilmsKey).orElseThrow();
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось обновить impIpgLoadMonfSh=" + iilmsKey, exception);
        }
    }

    @Override
    public boolean delete(int iilmsKey) {
        String sql = "DELETE FROM " + q("impIpgLoadMonfSh") + " WHERE iilmsKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iilmsKey);
            return statement.executeUpdate() > 0;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось удалить impIpgLoadMonfSh=" + iilmsKey, exception);
        }
    }

    private List<ImpIpgLoadMonfSh> mapAll(PreparedStatement statement) throws SQLException {
        List<ImpIpgLoadMonfSh> rows = new ArrayList<>();
        try (ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                rows.add(mapRow(resultSet));
            }
        }
        return rows;
    }

    private static ImpIpgLoadMonfSh mapRow(ResultSet resultSet) throws SQLException {
        Timestamp created = resultSet.getTimestamp("iilmsCreated");
        return new ImpIpgLoadMonfSh(
                resultSet.getInt("iilmsKey"),
                resultSet.getInt("iilmsMonf"),
                resultSet.getInt("iilmsScheme"),
                resultSet.getInt("iilmsNum"),
                resultSet.getInt("iilmsStart"),
                resultSet.getInt("iilmsEnd"),
                resultSet.getString("iilmsNote"),
                created == null ? null : created.toLocalDateTime());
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
