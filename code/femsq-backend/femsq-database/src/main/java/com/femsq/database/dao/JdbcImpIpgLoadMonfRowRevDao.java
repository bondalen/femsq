package com.femsq.database.dao;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoadMonfRowRev;
import com.femsq.database.model.ImpIpgLoadMonfRowRevInsert;
import java.math.BigDecimal;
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
 * JDBC {@link ImpIpgLoadMonfRowRevDao}.
 */
public class JdbcImpIpgLoadMonfRowRevDao implements ImpIpgLoadMonfRowRevDao {

    private static final Logger log = Logger.getLogger(JdbcImpIpgLoadMonfRowRevDao.class.getName());

    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    public JdbcImpIpgLoadMonfRowRevDao(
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
        return "SELECT iilmrrKey, iilmrrMonf, iilmrrSh, iilmrrExcelRow, iilmrrCode, iilmrrName,"
                + " iilmrrLimYear, iilmrrQ1, iilmrrQ2, iilmrrQ3, iilmrrQ4,"
                + " iilmrrM01, iilmrrM02, iilmrrM03, iilmrrM04, iilmrrM05, iilmrrM06,"
                + " iilmrrM07, iilmrrM08, iilmrrM09, iilmrrM10, iilmrrM11, iilmrrM12,"
                + " iilmrrReason, iilmrrNote, iilmrrCreated FROM " + q("impIpgLoadMonfRowRev");
    }

    @Override
    public List<ImpIpgLoadMonfRowRev> findByMonf(int monfKey) {
        String sql = selectCols() + " WHERE iilmrrMonf = ? ORDER BY iilmrrExcelRow, iilmrrKey";
        return queryList(sql, monfKey);
    }

    @Override
    public List<ImpIpgLoadMonfRowRev> findBySh(int shKey) {
        String sql = selectCols() + " WHERE iilmrrSh = ? ORDER BY iilmrrExcelRow, iilmrrKey";
        return queryList(sql, shKey);
    }

    @Override
    public Optional<ImpIpgLoadMonfRowRev> findByKey(int iilmrrKey) {
        String sql = selectCols() + " WHERE iilmrrKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iilmrrKey);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать impIpgLoadMonfRowRev=" + iilmrrKey, exception);
        }
    }

    private static final int BATCH_CHUNK = 500;

    private String insertSql() {
        return "INSERT INTO " + q("impIpgLoadMonfRowRev")
                + " (iilmrrMonf, iilmrrSh, iilmrrExcelRow, iilmrrCode, iilmrrName, iilmrrLimYear,"
                + " iilmrrQ1, iilmrrQ2, iilmrrQ3, iilmrrQ4,"
                + " iilmrrM01, iilmrrM02, iilmrrM03, iilmrrM04, iilmrrM05, iilmrrM06,"
                + " iilmrrM07, iilmrrM08, iilmrrM09, iilmrrM10, iilmrrM11, iilmrrM12,"
                + " iilmrrReason, iilmrrNote)"
                + " VALUES (?,?,?,?,?,?, ?,?,?,?, ?,?,?,?,?,?, ?,?,?,?,?,?, ?,?)";
    }

    @Override
    public ImpIpgLoadMonfRowRev insert(
            int monfKey,
            int shKey,
            int excelRow,
            String code,
            String name,
            BigDecimal limYear,
            BigDecimal[] quarters,
            BigDecimal[] months,
            String reason,
            String note) {
        Objects.requireNonNull(reason, "reason");
        BigDecimal[] quarterVals = pad(quarters, 4);
        BigDecimal[] monthVals = pad(months, 12);
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(
                     insertSql(), Statement.RETURN_GENERATED_KEYS)) {
            bindInsert(
                    statement, monfKey, shKey, excelRow, code, name, limYear, quarterVals, monthVals, reason, note);
            statement.executeUpdate();
            int key = readGeneratedKey(statement);
            return new ImpIpgLoadMonfRowRev(
                    key,
                    monfKey,
                    shKey,
                    excelRow,
                    code,
                    name,
                    limYear,
                    quarterVals[0],
                    quarterVals[1],
                    quarterVals[2],
                    quarterVals[3],
                    monthVals[0],
                    monthVals[1],
                    monthVals[2],
                    monthVals[3],
                    monthVals[4],
                    monthVals[5],
                    monthVals[6],
                    monthVals[7],
                    monthVals[8],
                    monthVals[9],
                    monthVals[10],
                    monthVals[11],
                    reason,
                    note,
                    null);
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось создать impIpgLoadMonfRowRev", exception);
        }
    }

    @Override
    public int insertBatch(List<ImpIpgLoadMonfRowRevInsert> rows) {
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
                for (ImpIpgLoadMonfRowRevInsert row : rows) {
                    Objects.requireNonNull(row.reason(), "reason");
                    BigDecimal[] quarterVals = pad(row.quarters(), 4);
                    BigDecimal[] monthVals = pad(row.months(), 12);
                    bindInsert(
                            statement,
                            row.monfKey(),
                            row.shKey(),
                            row.excelRow(),
                            row.code(),
                            row.name(),
                            row.limYear(),
                            quarterVals,
                            monthVals,
                            row.reason(),
                            row.note());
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
                log.info(() -> "insertBatch impIpgLoadMonfRowRev n=" + inserted);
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
            throw new DaoException("Не удалось пакетно создать impIpgLoadMonfRowRev", exception);
        }
    }

    private static void bindInsert(
            PreparedStatement statement,
            int monfKey,
            int shKey,
            int excelRow,
            String code,
            String name,
            BigDecimal limYear,
            BigDecimal[] quarterVals,
            BigDecimal[] monthVals,
            String reason,
            String note)
            throws SQLException {
        int i = 1;
        statement.setInt(i++, monfKey);
        statement.setInt(i++, shKey);
        statement.setInt(i++, excelRow);
        setNvarchar(statement, i++, code);
        setNvarchar(statement, i++, name);
        setDecimal(statement, i++, limYear);
        for (BigDecimal value : quarterVals) {
            setDecimal(statement, i++, value);
        }
        for (BigDecimal value : monthVals) {
            setDecimal(statement, i++, value);
        }
        setNvarchar(statement, i++, reason);
        setNvarchar(statement, i, note);
    }

    @Override
    public int deleteByMonf(int monfKey) {
        String sql = "DELETE FROM " + q("impIpgLoadMonfRowRev") + " WHERE iilmrrMonf = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, monfKey);
            int n = statement.executeUpdate();
            log.info(() -> "deleteByMonf impIpgLoadMonfRowRev monf=" + monfKey + " n=" + n);
            return n;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось очистить impIpgLoadMonfRowRev monf=" + monfKey, exception);
        }
    }

    @Override
    public int deleteBySh(int shKey) {
        String sql = "DELETE FROM " + q("impIpgLoadMonfRowRev") + " WHERE iilmrrSh = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, shKey);
            return statement.executeUpdate();
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось очистить impIpgLoadMonfRowRev sh=" + shKey, exception);
        }
    }

    private List<ImpIpgLoadMonfRowRev> queryList(String sql, int key) {
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, key);
            List<ImpIpgLoadMonfRowRev> rows = new ArrayList<>();
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(mapRow(resultSet));
                }
            }
            return rows;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать impIpgLoadMonfRowRev", exception);
        }
    }

    private static ImpIpgLoadMonfRowRev mapRow(ResultSet rs) throws SQLException {
        Timestamp created = rs.getTimestamp("iilmrrCreated");
        return new ImpIpgLoadMonfRowRev(
                rs.getInt("iilmrrKey"),
                rs.getInt("iilmrrMonf"),
                rs.getInt("iilmrrSh"),
                rs.getInt("iilmrrExcelRow"),
                rs.getString("iilmrrCode"),
                rs.getString("iilmrrName"),
                rs.getBigDecimal("iilmrrLimYear"),
                rs.getBigDecimal("iilmrrQ1"),
                rs.getBigDecimal("iilmrrQ2"),
                rs.getBigDecimal("iilmrrQ3"),
                rs.getBigDecimal("iilmrrQ4"),
                rs.getBigDecimal("iilmrrM01"),
                rs.getBigDecimal("iilmrrM02"),
                rs.getBigDecimal("iilmrrM03"),
                rs.getBigDecimal("iilmrrM04"),
                rs.getBigDecimal("iilmrrM05"),
                rs.getBigDecimal("iilmrrM06"),
                rs.getBigDecimal("iilmrrM07"),
                rs.getBigDecimal("iilmrrM08"),
                rs.getBigDecimal("iilmrrM09"),
                rs.getBigDecimal("iilmrrM10"),
                rs.getBigDecimal("iilmrrM11"),
                rs.getBigDecimal("iilmrrM12"),
                rs.getString("iilmrrReason"),
                rs.getString("iilmrrNote"),
                created == null ? null : created.toLocalDateTime());
    }

    private static BigDecimal[] pad(BigDecimal[] source, int size) {
        BigDecimal[] out = new BigDecimal[size];
        if (source != null) {
            System.arraycopy(source, 0, out, 0, Math.min(source.length, size));
        }
        return out;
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

    private static int readGeneratedKey(PreparedStatement statement) throws SQLException {
        try (ResultSet keys = statement.getGeneratedKeys()) {
            if (!keys.next()) {
                throw new DaoException("INSERT без generated key");
            }
            return keys.getInt(1);
        }
    }
}
