package com.femsq.database.dao;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.IpgLdMStcPart;
import com.femsq.database.model.IpgLdMStcPartMember;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC {@link IpgLdMStcPartDao} (C2 §6.13.3 / §6.10.9.3.2c).
 */
public class JdbcIpgLdMStcPartDao implements IpgLdMStcPartDao {

    private static final Logger log = Logger.getLogger(JdbcIpgLdMStcPartDao.class.getName());

    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    /**
     * @param connectionFactory    фабрика
     * @param configurationService схема
     */
    public JdbcIpgLdMStcPartDao(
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

    private String selectJoined() {
        return "SELECT p.ildspKey, p.ildspNm, p.ildspNote, p.ildspCreated, p.ildspLoadAll,"
                + " pp.ildsppStc, pp.ildsppRole, pp.ildsppParent"
                + " FROM " + q("ipgLdMStcPart") + " p"
                + " LEFT JOIN " + q("ipgLdMStcPartP") + " pp ON pp.ildsppPart = p.ildspKey";
    }

    @Override
    public List<IpgLdMStcPart> findAll() {
        String sql = selectJoined() + " ORDER BY p.ildspNm, p.ildspKey, pp.ildsppStc";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            return mapJoined(statement);
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать ipgLdMStcPart", exception);
        }
    }

    @Override
    public Optional<IpgLdMStcPart> findByKey(int ildspKey) {
        String sql = selectJoined() + " WHERE p.ildspKey = ? ORDER BY pp.ildsppStc";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ildspKey);
            List<IpgLdMStcPart> rows = mapJoined(statement);
            if (rows.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(rows.get(0));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать ipgLdMStcPart=" + ildspKey, exception);
        }
    }

    @Override
    public IpgLdMStcPart insert(String name, String note, List<Integer> stcKeys) {
        String sql = "INSERT INTO " + q("ipgLdMStcPart") + " (ildspNm, ildspNote) VALUES (?, ?)";
        try (Connection connection = connectionFactory.createConnection()) {
            connection.setAutoCommit(false);
            try {
                int key;
                try (PreparedStatement statement =
                        connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, name);
                    setNullableString(statement, 2, note);
                    statement.executeUpdate();
                    key = readGeneratedKey(statement);
                }
                replacePartPKeys(connection, key, stcKeys);
                connection.commit();
                log.info(() -> "insertLdMStcPart ildspKey=" + key + " name=" + name);
                return findByKey(key)
                        .orElseThrow(() -> new DaoException("ipgLdMStcPart не найден после insert: " + key));
            } catch (SQLException | DaoException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось создать ipgLdMStcPart name=" + name, exception);
        }
    }

    @Override
    public IpgLdMStcPart update(int ildspKey, String name, String note, List<Integer> stcKeys) {
        String sql = "UPDATE " + q("ipgLdMStcPart")
                + " SET ildspNm = ?, ildspNote = ? WHERE ildspKey = ?";
        try (Connection connection = connectionFactory.createConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, name);
                    setNullableString(statement, 2, note);
                    statement.setInt(3, ildspKey);
                    int updated = statement.executeUpdate();
                    if (updated == 0) {
                        throw new DaoException("ipgLdMStcPart не найден: " + ildspKey);
                    }
                }
                replacePartPKeys(connection, ildspKey, stcKeys);
                connection.commit();
                return findByKey(ildspKey)
                        .orElseThrow(
                                () -> new DaoException("ipgLdMStcPart пропал после update: " + ildspKey));
            } catch (SQLException | DaoException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось обновить ipgLdMStcPart=" + ildspKey, exception);
        }
    }

    @Override
    public IpgLdMStcPart updateHeader(int ildspKey, String name, String note) {
        String sql = "UPDATE " + q("ipgLdMStcPart")
                + " SET ildspNm = ?, ildspNote = ? WHERE ildspKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            setNullableString(statement, 2, note);
            statement.setInt(3, ildspKey);
            int updated = statement.executeUpdate();
            if (updated == 0) {
                throw new DaoException("ipgLdMStcPart не найден: " + ildspKey);
            }
            return findByKey(ildspKey)
                    .orElseThrow(
                            () -> new DaoException("ipgLdMStcPart пропал после updateHeader: " + ildspKey));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось обновить шапку ipgLdMStcPart=" + ildspKey, exception);
        }
    }

    @Override
    public IpgLdMStcPart addMember(int ildspKey, int stcKey) {
        if (stcKey <= 0) {
            throw new DaoException("stcKey должен быть > 0");
        }
        if (findByKey(ildspKey).isEmpty()) {
            throw new DaoException("ipgLdMStcPart не найден: " + ildspKey);
        }
        String sql = "IF NOT EXISTS (SELECT 1 FROM " + q("ipgLdMStcPartP")
                + " WHERE ildsppPart = ? AND ildsppStc = ?)"
                + " INSERT INTO " + q("ipgLdMStcPartP") + " (ildsppPart, ildsppStc) VALUES (?, ?)";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ildspKey);
            statement.setInt(2, stcKey);
            statement.setInt(3, ildspKey);
            statement.setInt(4, stcKey);
            statement.executeUpdate();
            log.info(() -> "addLdMStcPartMember part=" + ildspKey + " stc=" + stcKey);
            return findByKey(ildspKey)
                    .orElseThrow(() -> new DaoException("ipgLdMStcPart пропал после addMember: " + ildspKey));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException(
                    "Не удалось добавить stc=" + stcKey + " в part=" + ildspKey, exception);
        }
    }

    @Override
    public IpgLdMStcPart removeMember(int ildspKey, int stcKey) {
        if (findByKey(ildspKey).isEmpty()) {
            throw new DaoException("ipgLdMStcPart не найден: " + ildspKey);
        }
        String sql = "DELETE FROM " + q("ipgLdMStcPartP")
                + " WHERE ildsppPart = ? AND ildsppStc = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ildspKey);
            statement.setInt(2, stcKey);
            statement.executeUpdate();
            log.info(() -> "removeLdMStcPartMember part=" + ildspKey + " stc=" + stcKey);
            return findByKey(ildspKey)
                    .orElseThrow(
                            () -> new DaoException("ipgLdMStcPart пропал после removeMember: " + ildspKey));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException(
                    "Не удалось удалить stc=" + stcKey + " из part=" + ildspKey, exception);
        }
    }

    @Override
    public IpgLdMStcPart replaceMembers(int ildspKey, boolean loadAll, List<IpgLdMStcPartMember> members) {
        if (findByKey(ildspKey).isEmpty()) {
            throw new DaoException("ipgLdMStcPart не найден: " + ildspKey);
        }
        try (Connection connection = connectionFactory.createConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE " + q("ipgLdMStcPart") + " SET ildspLoadAll = ? WHERE ildspKey = ?")) {
                    statement.setBoolean(1, loadAll);
                    statement.setInt(2, ildspKey);
                    statement.executeUpdate();
                }
                replacePartPMembers(connection, ildspKey, members);
                connection.commit();
                log.info(() -> "replaceLdMStcPartMembers part=" + ildspKey + " loadAll=" + loadAll);
                return findByKey(ildspKey)
                        .orElseThrow(() -> new DaoException(
                                "ipgLdMStcPart пропал после replaceMembers: " + ildspKey));
            } catch (SQLException | DaoException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось сохранить состав ipgLdMStcPart=" + ildspKey, exception);
        }
    }

    @Override
    public boolean delete(int ildspKey) {
        try (Connection connection = connectionFactory.createConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement deleteP = connection.prepareStatement(
                        "DELETE FROM " + q("ipgLdMStcPartP") + " WHERE ildsppPart = ?")) {
                    deleteP.setInt(1, ildspKey);
                    deleteP.executeUpdate();
                }
                int deleted;
                try (PreparedStatement deleteHead = connection.prepareStatement(
                        "DELETE FROM " + q("ipgLdMStcPart") + " WHERE ildspKey = ?")) {
                    deleteHead.setInt(1, ildspKey);
                    deleted = deleteHead.executeUpdate();
                }
                connection.commit();
                log.info(() -> "deleteLdMStcPart ildspKey=" + ildspKey + " deleted=" + deleted);
                return deleted > 0;
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось удалить ipgLdMStcPart=" + ildspKey, exception);
        }
    }

    private void replacePartPKeys(Connection connection, int partKey, List<Integer> stcKeys)
            throws SQLException {
        List<IpgLdMStcPartMember> members = new ArrayList<>();
        if (stcKeys != null) {
            Set<Integer> unique = new LinkedHashSet<>();
            for (Integer stc : stcKeys) {
                if (stc != null && stc > 0) {
                    unique.add(stc);
                }
            }
            for (Integer stc : unique) {
                members.add(new IpgLdMStcPartMember(stc, null, null));
            }
        }
        replacePartPMembers(connection, partKey, members);
    }

    private void replacePartPMembers(
            Connection connection, int partKey, List<IpgLdMStcPartMember> members) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement(
                "DELETE FROM " + q("ipgLdMStcPartP") + " WHERE ildsppPart = ?")) {
            delete.setInt(1, partKey);
            delete.executeUpdate();
        }
        if (members == null || members.isEmpty()) {
            return;
        }
        Set<Integer> seen = new LinkedHashSet<>();
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO " + q("ipgLdMStcPartP")
                        + " (ildsppPart, ildsppStc, ildsppRole, ildsppParent) VALUES (?, ?, ?, ?)")) {
            for (IpgLdMStcPartMember m : members) {
                if (m == null || m.stcKey() <= 0 || !seen.add(m.stcKey())) {
                    continue;
                }
                insert.setInt(1, partKey);
                insert.setInt(2, m.stcKey());
                if (m.role() == null || m.role().isBlank()) {
                    insert.setNull(3, Types.NVARCHAR);
                } else {
                    insert.setString(3, m.role().trim());
                }
                if (m.parentStc() == null) {
                    insert.setNull(4, Types.INTEGER);
                } else {
                    insert.setInt(4, m.parentStc());
                }
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private List<IpgLdMStcPart> mapJoined(PreparedStatement statement) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery()) {
            Map<Integer, Acc> byKey = new LinkedHashMap<>();
            while (resultSet.next()) {
                int key = resultSet.getInt("ildspKey");
                Acc acc = byKey.get(key);
                if (acc == null) {
                    Timestamp created = resultSet.getTimestamp("ildspCreated");
                    LocalDateTime createdAt = created != null ? created.toLocalDateTime() : null;
                    acc = new Acc(
                            key,
                            resultSet.getString("ildspNm"),
                            resultSet.getString("ildspNote"),
                            createdAt,
                            resultSet.getBoolean("ildspLoadAll"));
                    byKey.put(key, acc);
                }
                int stc = resultSet.getInt("ildsppStc");
                if (!resultSet.wasNull()) {
                    acc.stcKeys.add(stc);
                    String role = resultSet.getString("ildsppRole");
                    int parent = resultSet.getInt("ildsppParent");
                    Integer parentStc = resultSet.wasNull() ? null : parent;
                    acc.members.add(new IpgLdMStcPartMember(stc, role, parentStc));
                }
            }
            List<IpgLdMStcPart> rows = new ArrayList<>(byKey.size());
            for (Acc acc : byKey.values()) {
                rows.add(new IpgLdMStcPart(
                        acc.key,
                        acc.name,
                        acc.note,
                        acc.created,
                        acc.loadAll,
                        List.copyOf(acc.stcKeys),
                        List.copyOf(acc.members)));
            }
            return List.copyOf(rows);
        }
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

    private static final class Acc {
        private final int key;
        private final String name;
        private final String note;
        private final LocalDateTime created;
        private final boolean loadAll;
        private final List<Integer> stcKeys = new ArrayList<>();
        private final List<IpgLdMStcPartMember> members = new ArrayList<>();

        private Acc(int key, String name, String note, LocalDateTime created, boolean loadAll) {
            this.key = key;
            this.name = name;
            this.note = note;
            this.created = created;
            this.loadAll = loadAll;
        }
    }
}
