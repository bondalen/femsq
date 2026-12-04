package com.femsq.database.dao;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.IpgUtPl;
import com.femsq.database.model.IpgUtPlGr;
import com.femsq.database.model.IpgUtPlGrMember;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC {@link IpgUtPlGrDao} (C2 §6.13.4).
 */
public class JdbcIpgUtPlGrDao implements IpgUtPlGrDao {

    private static final Logger log = Logger.getLogger(JdbcIpgUtPlGrDao.class.getName());

    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    /**
     * @param connectionFactory    фабрика
     * @param configurationService схема
     */
    public JdbcIpgUtPlGrDao(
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

    private String joinedSql(String whereClause) {
        return "SELECT g.iuplgKey, g.iuplgIpg, g.iuplgNm,"
                + " p.iuplgpKey, p.iuplgpPl,"
                + " u.iuplKey, u.iuplNm, u.iuplDate, u.iuplAg, u.iuplIpg,"
                + " a.ogaCode, o.ogNm AS agNm"
                + " FROM " + q("ipgUtPlGr") + " g"
                + " LEFT JOIN " + q("ipgUtPlGrP") + " p ON p.iuplgpGr = g.iuplgKey"
                + " LEFT JOIN " + q("ipgUtPl") + " u ON u.iuplKey = p.iuplgpPl"
                + " LEFT JOIN " + q("ogAg") + " a ON a.ogaKey = u.iuplAg"
                + " LEFT JOIN " + q("og") + " o ON o.ogKey = a.ogaOg"
                + " WHERE " + whereClause
                + " ORDER BY g.iuplgNm, g.iuplgKey, p.iuplgpKey";
    }

    @Override
    public List<IpgUtPlGr> findByIpg(int ipgKey) {
        String sql = joinedSql("g.iuplgIpg = ?");
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ipgKey);
            return mapJoined(statement);
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать ipgUtPlGr по ipg=" + ipgKey, exception);
        }
    }

    @Override
    public Optional<IpgUtPlGr> findByKey(int iuplgKey) {
        String sql = joinedSql("g.iuplgKey = ?");
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iuplgKey);
            List<IpgUtPlGr> rows = mapJoined(statement);
            if (rows.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(rows.get(0));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать ipgUtPlGr=" + iuplgKey, exception);
        }
    }

    @Override
    public IpgUtPlGr insertGroup(int ipgKey, String name) {
        String sql = "INSERT INTO " + q("ipgUtPlGr") + " (iuplgIpg, iuplgNm) VALUES (?, ?)";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, ipgKey);
            statement.setString(2, name);
            statement.executeUpdate();
            int key = readGeneratedKey(statement);
            log.info(() -> "insertUtPlGr iuplgKey=" + key + " ipg=" + ipgKey);
            return findByKey(key)
                    .orElseThrow(() -> new DaoException("ipgUtPlGr не найден после insert: " + key));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось создать ipgUtPlGr ipg=" + ipgKey, exception);
        }
    }

    @Override
    public IpgUtPlGr updateGroup(int iuplgKey, String name) {
        String sql = "UPDATE " + q("ipgUtPlGr") + " SET iuplgNm = ? WHERE iuplgKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setInt(2, iuplgKey);
            int updated = statement.executeUpdate();
            if (updated == 0) {
                throw new DaoException("ipgUtPlGr не найден: " + iuplgKey);
            }
            return findByKey(iuplgKey)
                    .orElseThrow(() -> new DaoException("ipgUtPlGr пропал после update: " + iuplgKey));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось обновить ipgUtPlGr=" + iuplgKey, exception);
        }
    }

    @Override
    public boolean deleteGroup(int iuplgKey) {
        try (Connection connection = connectionFactory.createConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement deleteP = connection.prepareStatement(
                        "DELETE FROM " + q("ipgUtPlGrP") + " WHERE iuplgpGr = ?")) {
                    deleteP.setInt(1, iuplgKey);
                    deleteP.executeUpdate();
                }
                int deleted;
                try (PreparedStatement deleteHead = connection.prepareStatement(
                        "DELETE FROM " + q("ipgUtPlGr") + " WHERE iuplgKey = ?")) {
                    deleteHead.setInt(1, iuplgKey);
                    deleted = deleteHead.executeUpdate();
                }
                connection.commit();
                log.info(() -> "deleteUtPlGr iuplgKey=" + iuplgKey + " deleted=" + deleted);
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
            throw new DaoException("Не удалось удалить ipgUtPlGr=" + iuplgKey, exception);
        }
    }

    @Override
    public IpgUtPlGrMember addMember(int groupKey, int plKey) {
        String sql = "INSERT INTO " + q("ipgUtPlGrP") + " (iuplgpGr, iuplgpPl) VALUES (?, ?)";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, groupKey);
            statement.setInt(2, plKey);
            statement.executeUpdate();
            int key = readGeneratedKey(statement);
            log.info(() -> "addUtPlGrMember iuplgpKey=" + key + " gr=" + groupKey + " pl=" + plKey);
            IpgUtPlGr group = findByKey(groupKey)
                    .orElseThrow(() -> new DaoException("Группа не найдена: " + groupKey));
            return group.members().stream()
                    .filter(m -> m.iuplgpKey() == key)
                    .findFirst()
                    .orElseThrow(() -> new DaoException("Член не найден после insert: " + key));
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            if (exception.getErrorCode() == 2627 || exception.getErrorCode() == 2601) {
                throw new DaoException("План " + plKey + " уже в группе " + groupKey, exception);
            }
            throw new DaoException(
                    "Не удалось добавить план " + plKey + " в группу " + groupKey, exception);
        }
    }

    @Override
    public boolean removeMember(int iuplgpKey) {
        String sql = "DELETE FROM " + q("ipgUtPlGrP") + " WHERE iuplgpKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iuplgpKey);
            int deleted = statement.executeUpdate();
            log.info(() -> "removeUtPlGrMember iuplgpKey=" + iuplgpKey + " deleted=" + deleted);
            return deleted > 0;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось удалить членство ipgUtPlGrP=" + iuplgpKey, exception);
        }
    }

    private List<IpgUtPlGr> mapJoined(PreparedStatement statement) throws SQLException {
        try (ResultSet rs = statement.executeQuery()) {
            Map<Integer, Acc> byKey = new LinkedHashMap<>();
            while (rs.next()) {
                int key = rs.getInt("iuplgKey");
                Acc acc = byKey.get(key);
                if (acc == null) {
                    acc = new Acc(key, rs.getInt("iuplgIpg"), rs.getString("iuplgNm"));
                    byKey.put(key, acc);
                }
                int memberKey = rs.getInt("iuplgpKey");
                if (!rs.wasNull()) {
                    int plKey = rs.getInt("iuplgpPl");
                    IpgUtPl plan = null;
                    int iuplKey = rs.getInt("iuplKey");
                    if (!rs.wasNull()) {
                        Date date = rs.getDate("iuplDate");
                        LocalDate localDate = date != null ? date.toLocalDate() : null;
                        plan = new IpgUtPl(
                                iuplKey,
                                trimToNull(rs.getNString("iuplNm")),
                                localDate,
                                rs.getInt("iuplAg"),
                                rs.getInt("iuplIpg"),
                                trimToNull(rs.getNString("ogaCode")),
                                trimToNull(rs.getNString("agNm")));
                    }
                    acc.members.add(new IpgUtPlGrMember(memberKey, key, plKey, plan));
                }
            }
            List<IpgUtPlGr> rows = new ArrayList<>(byKey.size());
            for (Acc acc : byKey.values()) {
                rows.add(new IpgUtPlGr(acc.key, acc.ipgKey, acc.name, List.copyOf(acc.members)));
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

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static final class Acc {
        private final int key;
        private final int ipgKey;
        private final String name;
        private final List<IpgUtPlGrMember> members = new ArrayList<>();

        private Acc(int key, int ipgKey, String name) {
            this.key = key;
            this.ipgKey = ipgKey;
            this.name = name;
        }
    }
}
