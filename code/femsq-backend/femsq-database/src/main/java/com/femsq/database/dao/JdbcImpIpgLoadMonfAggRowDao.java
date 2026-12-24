package com.femsq.database.dao;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoadMonfAggRow;
import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC {@link ImpIpgLoadMonfAggRowDao} (C2 §6.6.9.5 / .7 / §6.11.9.1).
 */
public class JdbcImpIpgLoadMonfAggRowDao implements ImpIpgLoadMonfAggRowDao {

    private static final Logger log = Logger.getLogger(JdbcImpIpgLoadMonfAggRowDao.class.getName());

    private static final int BATCH_CHUNK = 500;

    private static final String MONTH_COLS =
            " iilmarM01, iilmarM02, iilmarM03, iilmarM04, iilmarM05, iilmarM06,"
                    + " iilmarM07, iilmarM08, iilmarM09, iilmarM10, iilmarM11, iilmarM12";

    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    public JdbcImpIpgLoadMonfAggRowDao(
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
        return "SELECT iilmarKey, iilmarMonf, iilmarAgg, iilmarExcelRow, iilmarName, iilmarCode,"
                + " iilmarLimYear, iilmarStcKey, iilmarStcSource, iilmarStcAutoKey,"
                + " iilmarNameStatus, iilmarGridStatus, iilmarCreated,"
                + MONTH_COLS
                + ", iilmarRole"
                + " FROM " + q("impIpgLoadMonfAggRow");
    }

    private String insertSql() {
        return "INSERT INTO " + q("impIpgLoadMonfAggRow")
                + " (iilmarMonf, iilmarAgg, iilmarExcelRow, iilmarName, iilmarCode,"
                + " iilmarLimYear, iilmarStcKey, iilmarStcSource, iilmarStcAutoKey,"
                + " iilmarNameStatus, iilmarGridStatus,"
                + MONTH_COLS
                + ", iilmarRole)"
                + " VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
    }

    @Override
    public List<ImpIpgLoadMonfAggRow> findByMonf(int monfKey) {
        String sql = selectCols() + " WHERE iilmarMonf = ? ORDER BY iilmarExcelRow, iilmarKey";
        return queryList(sql, monfKey);
    }

    @Override
    public List<ImpIpgLoadMonfAggRow> findByAgg(int aggKey) {
        String sql = selectCols() + " WHERE iilmarAgg = ? ORDER BY iilmarExcelRow, iilmarKey";
        return queryList(sql, aggKey);
    }

    @Override
    public Optional<ImpIpgLoadMonfAggRow> findByKey(int iilmarKey) {
        String sql = selectCols() + " WHERE iilmarKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iilmarKey);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать impIpgLoadMonfAggRow=" + iilmarKey, exception);
        }
    }

    @Override
    public int insertBatch(List<ImpIpgLoadMonfAggRowInsert> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(insertSql())) {
            boolean prevAuto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                int pending = 0;
                int total = 0;
                for (ImpIpgLoadMonfAggRowInsert row : rows) {
                    Objects.requireNonNull(row.nameStatus(), "nameStatus");
                    Objects.requireNonNull(row.gridStatus(), "gridStatus");
                    bindInsert(statement, row);
                    statement.addBatch();
                    pending++;
                    total++;
                    if (pending >= BATCH_CHUNK) {
                        statement.executeBatch();
                        pending = 0;
                    }
                }
                if (pending > 0) {
                    statement.executeBatch();
                }
                connection.commit();
                final int inserted = total;
                log.info(() -> "insertBatch impIpgLoadMonfAggRow n=" + inserted);
                return inserted;
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(prevAuto);
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось пакетно создать impIpgLoadMonfAggRow", exception);
        }
    }

    @Override
    public int deleteByMonf(int monfKey) {
        String sql = "DELETE FROM " + q("impIpgLoadMonfAggRow") + " WHERE iilmarMonf = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, monfKey);
            int n = statement.executeUpdate();
            log.info(() -> "deleteByMonf impIpgLoadMonfAggRow monf=" + monfKey + " n=" + n);
            return n;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось очистить impIpgLoadMonfAggRow monf=" + monfKey, exception);
        }
    }

    @Override
    public int deleteByAgg(int aggKey) {
        String sql = "DELETE FROM " + q("impIpgLoadMonfAggRow") + " WHERE iilmarAgg = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, aggKey);
            int n = statement.executeUpdate();
            log.info(() -> "deleteByAgg impIpgLoadMonfAggRow agg=" + aggKey + " n=" + n);
            return n;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось очистить impIpgLoadMonfAggRow agg=" + aggKey, exception);
        }
    }

    private List<ImpIpgLoadMonfAggRow> queryList(String sql, int key) {
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, key);
            List<ImpIpgLoadMonfAggRow> rows = new ArrayList<>();
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(mapRow(resultSet));
                }
            }
            return rows;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать impIpgLoadMonfAggRow", exception);
        }
    }

    private static void bindInsert(PreparedStatement statement, ImpIpgLoadMonfAggRowInsert row)
            throws SQLException {
        int i = 1;
        statement.setInt(i++, row.monfKey());
        statement.setInt(i++, row.aggKey());
        statement.setInt(i++, row.excelRow());
        // DDL: name nvarchar(512), code nvarchar(64) — страховка от шапки Excel / HOLE.
        setNvarchar(statement, i++, clampNvarchar(row.name(), 512, "iilmarName"));
        setNvarchar(statement, i++, clampNvarchar(row.code(), 64, "iilmarCode"));
        setDecimal(statement, i++, row.limYear());
        setIntOrNull(statement, i++, row.stcKey());
        statement.setString(i++, row.stcSource());
        setIntOrNull(statement, i++, row.stcAutoKey());
        statement.setString(i++, row.nameStatus());
        statement.setString(i++, row.gridStatus());
        List<BigDecimal> months = row.months();
        for (int m = 0; m < 12; m++) {
            setDecimal(statement, i++, months.get(m));
        }
        statement.setString(i, row.role());
    }

    /**
     * Обрезать строку под DDL; null/короткие без изменений.
     */
    private static String clampNvarchar(String value, int maxChars, String column) {
        if (value == null || value.length() <= maxChars) {
            return value;
        }
        String clipped = value.substring(0, maxChars);
        log.warning(() -> "clamp " + column + " len=" + value.length() + "→" + maxChars
                + " monfAggRow insert");
        return clipped;
    }

    private static ImpIpgLoadMonfAggRow mapRow(ResultSet rs) throws SQLException {
        Timestamp created = rs.getTimestamp("iilmarCreated");
        int stc = rs.getInt("iilmarStcKey");
        Integer stcKey = rs.wasNull() ? null : stc;
        int auto = rs.getInt("iilmarStcAutoKey");
        Integer stcAutoKey = rs.wasNull() ? null : auto;
        String source = rs.getString("iilmarStcSource");
        if (source == null || source.isBlank()) {
            source = ImpIpgLoadMonfAggRowInsert.STC_AUTO;
        }
        List<BigDecimal> months = new ArrayList<>(12);
        months.add(rs.getBigDecimal("iilmarM01"));
        months.add(rs.getBigDecimal("iilmarM02"));
        months.add(rs.getBigDecimal("iilmarM03"));
        months.add(rs.getBigDecimal("iilmarM04"));
        months.add(rs.getBigDecimal("iilmarM05"));
        months.add(rs.getBigDecimal("iilmarM06"));
        months.add(rs.getBigDecimal("iilmarM07"));
        months.add(rs.getBigDecimal("iilmarM08"));
        months.add(rs.getBigDecimal("iilmarM09"));
        months.add(rs.getBigDecimal("iilmarM10"));
        months.add(rs.getBigDecimal("iilmarM11"));
        months.add(rs.getBigDecimal("iilmarM12"));
        String role = rs.getString("iilmarRole");
        return new ImpIpgLoadMonfAggRow(
                rs.getInt("iilmarKey"),
                rs.getInt("iilmarMonf"),
                rs.getInt("iilmarAgg"),
                rs.getInt("iilmarExcelRow"),
                rs.getString("iilmarName"),
                rs.getString("iilmarCode"),
                rs.getBigDecimal("iilmarLimYear"),
                stcKey,
                source,
                stcAutoKey,
                rs.getString("iilmarNameStatus"),
                rs.getString("iilmarGridStatus"),
                created == null ? null : created.toLocalDateTime(),
                months,
                role);
    }

    private static void setNvarchar(PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.NVARCHAR);
        } else {
            statement.setString(index, value);
        }
    }

    private static void setDecimal(PreparedStatement statement, int index, BigDecimal value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.DECIMAL);
        } else {
            statement.setBigDecimal(index, value);
        }
    }

    private static void setIntOrNull(PreparedStatement statement, int index, Integer value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }
}
