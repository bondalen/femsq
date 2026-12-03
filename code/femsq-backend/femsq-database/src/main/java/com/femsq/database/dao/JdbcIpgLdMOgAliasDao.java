package com.femsq.database.dao;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.IpgLdMOgAlias;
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
 * JDBC {@link IpgLdMOgAliasDao} (C2 §6.9.3).
 */
public class JdbcIpgLdMOgAliasDao implements IpgLdMOgAliasDao {

    private static final Logger log = Logger.getLogger(JdbcIpgLdMOgAliasDao.class.getName());

    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    /**
     * @param connectionFactory    фабрика
     * @param configurationService схема
     */
    public JdbcIpgLdMOgAliasDao(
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
        return "SELECT ildaKey, ildaAg, ildaAlias, ildaOg, ildaNote, ildaCreated FROM "
                + q("ipgLdMOgAlias");
    }

    @Override
    public List<IpgLdMOgAlias> findByAg(int agKey) {
        String sql = selectCols() + " WHERE ildaAg = ? ORDER BY ildaAlias, ildaKey";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, agKey);
            return mapAll(statement);
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать ipgLdMOgAlias по ag=" + agKey, exception);
        }
    }

    @Override
    public Optional<IpgLdMOgAlias> findByKey(int ildaKey) {
        String sql = selectCols() + " WHERE ildaKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ildaKey);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать ipgLdMOgAlias=" + ildaKey, exception);
        }
    }

    @Override
    public Optional<IpgLdMOgAlias> findByAgAndAlias(int agKey, String alias) {
        String sql = selectCols() + " WHERE ildaAg = ? AND ildaAlias = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, agKey);
            statement.setString(2, alias);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException(
                    "Не удалось найти ipgLdMOgAlias ag=" + agKey + " alias=" + alias, exception);
        }
    }

    @Override
    public IpgLdMOgAlias insert(int agKey, String alias, int ogKey, String note) {
        String sql = "INSERT INTO " + q("ipgLdMOgAlias")
                + " (ildaAg, ildaAlias, ildaOg, ildaNote) VALUES (?, ?, ?, ?)";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, agKey);
            statement.setString(2, alias);
            statement.setInt(3, ogKey);
            setNullableString(statement, 4, note);
            statement.executeUpdate();
            int key = readGeneratedKey(statement);
            log.info(() -> "insertLdMOgAlias ildaKey=" + key + " ag=" + agKey + " alias=" + alias);
            return findByKey(key)
                    .orElseThrow(() -> new DaoException("ipgLdMOgAlias не найден после insert: " + key));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            if (isUniqueViolation(exception)) {
                throw new DaoException(
                        "Алиас «" + alias + "» уже есть у агента ag=" + agKey, exception);
            }
            throw new DaoException(
                    "Не удалось создать ipgLdMOgAlias ag=" + agKey + " alias=" + alias, exception);
        }
    }

    @Override
    public IpgLdMOgAlias update(int ildaKey, String alias, int ogKey, String note) {
        String sql = "UPDATE " + q("ipgLdMOgAlias")
                + " SET ildaAlias = ?, ildaOg = ?, ildaNote = ? WHERE ildaKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, alias);
            statement.setInt(2, ogKey);
            setNullableString(statement, 3, note);
            statement.setInt(4, ildaKey);
            int updated = statement.executeUpdate();
            if (updated == 0) {
                throw new DaoException("ipgLdMOgAlias не найден: " + ildaKey);
            }
            return findByKey(ildaKey)
                    .orElseThrow(() -> new DaoException("ipgLdMOgAlias пропал после update: " + ildaKey));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            if (isUniqueViolation(exception)) {
                throw new DaoException("Алиас «" + alias + "» уже занят в зоне агента", exception);
            }
            throw new DaoException("Не удалось обновить ipgLdMOgAlias=" + ildaKey, exception);
        }
    }

    @Override
    public boolean delete(int ildaKey) {
        String sql = "DELETE FROM " + q("ipgLdMOgAlias") + " WHERE ildaKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ildaKey);
            int deleted = statement.executeUpdate();
            log.info(() -> "deleteLdMOgAlias ildaKey=" + ildaKey + " deleted=" + deleted);
            return deleted > 0;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось удалить ipgLdMOgAlias=" + ildaKey, exception);
        }
    }

    private List<IpgLdMOgAlias> mapAll(PreparedStatement statement) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery()) {
            List<IpgLdMOgAlias> rows = new ArrayList<>();
            while (resultSet.next()) {
                rows.add(mapRow(resultSet));
            }
            return List.copyOf(rows);
        }
    }

    private static IpgLdMOgAlias mapRow(ResultSet resultSet) throws SQLException {
        Timestamp created = resultSet.getTimestamp("ildaCreated");
        LocalDateTime createdAt = created != null ? created.toLocalDateTime() : null;
        return new IpgLdMOgAlias(
                resultSet.getInt("ildaKey"),
                resultSet.getInt("ildaAg"),
                resultSet.getString("ildaAlias"),
                resultSet.getInt("ildaOg"),
                resultSet.getString("ildaNote"),
                createdAt);
    }

    private static int readGeneratedKey(PreparedStatement statement) throws SQLException {
        try (ResultSet keys = statement.getGeneratedKeys()) {
            if (!keys.next()) {
                throw new DaoException("IDENTITY key не получен");
            }
            return keys.getInt(1);
        }
    }

    private static void setNullableString(PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.NVARCHAR);
        } else {
            statement.setString(index, value);
        }
    }

    private static boolean isUniqueViolation(SQLException exception) {
        // SQL Server unique constraint / index
        return exception.getErrorCode() == 2627 || exception.getErrorCode() == 2601;
    }
}
