package com.femsq.database.dao;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.ImpIpgLoadMonfRowInsert;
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
 * JDBC {@link ImpIpgLoadMonfRowDao} (C2 §6.6.3).
 */
public class JdbcImpIpgLoadMonfRowDao implements ImpIpgLoadMonfRowDao {

    private static final Logger log = Logger.getLogger(JdbcImpIpgLoadMonfRowDao.class.getName());

    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    public JdbcImpIpgLoadMonfRowDao(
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
        return "SELECT iilmrKey, iilmrMonf, iilmrSh, iilmrExcelRow, iilmrCode, iilmrName,"
                + " iilmrLimYear, iilmrQ1, iilmrQ2, iilmrQ3, iilmrQ4,"
                + " iilmrM01, iilmrM02, iilmrM03, iilmrM04, iilmrM05, iilmrM06,"
                + " iilmrM07, iilmrM08, iilmrM09, iilmrM10, iilmrM11, iilmrM12,"
                + " iilmrCstAgPn, iilmrStcKey, iilmrIpgPn, iilmrOgKey, iilmrRole,"
                + " iilmrMergedInto, iilmrBlockHard, iilmrBlockStart, iilmrBlockEnd,"
                + " iilmrNote, iilmrCreated FROM " + q("impIpgLoadMonfRow");
    }

    @Override
    public List<ImpIpgLoadMonfRow> findByMonf(int monfKey) {
        String sql = selectCols() + " WHERE iilmrMonf = ? ORDER BY iilmrExcelRow, iilmrKey";
        return queryList(sql, monfKey);
    }

    @Override
    public List<ImpIpgLoadMonfRow> findBySh(int shKey) {
        String sql = selectCols() + " WHERE iilmrSh = ? ORDER BY iilmrExcelRow, iilmrKey";
        return queryList(sql, shKey);
    }

    @Override
    public Optional<ImpIpgLoadMonfRow> findByKey(int iilmrKey) {
        String sql = selectCols() + " WHERE iilmrKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iilmrKey);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать impIpgLoadMonfRow=" + iilmrKey, exception);
        }
    }

    private static final int BATCH_CHUNK = 500;

    private String insertSql() {
        return "INSERT INTO " + q("impIpgLoadMonfRow")
                + " (iilmrMonf, iilmrSh, iilmrExcelRow, iilmrCode, iilmrName, iilmrLimYear,"
                + " iilmrQ1, iilmrQ2, iilmrQ3, iilmrQ4,"
                + " iilmrM01, iilmrM02, iilmrM03, iilmrM04, iilmrM05, iilmrM06,"
                + " iilmrM07, iilmrM08, iilmrM09, iilmrM10, iilmrM11, iilmrM12,"
                + " iilmrRole, iilmrNote)"
                + " VALUES (?,?,?,?,?,?, ?,?,?,?, ?,?,?,?,?,?, ?,?,?,?,?,?, ?,?)";
    }

    @Override
    public ImpIpgLoadMonfRow insert(
            int monfKey,
            int shKey,
            int excelRow,
            String code,
            String name,
            BigDecimal limYear,
            BigDecimal[] quarters,
            BigDecimal[] months,
            String role,
            String note) {
        BigDecimal[] quarterVals = pad(quarters, 4);
        BigDecimal[] monthVals = pad(months, 12);
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(
                     insertSql(), Statement.RETURN_GENERATED_KEYS)) {
            bindInsert(statement, monfKey, shKey, excelRow, code, name, limYear, quarterVals, monthVals, role, note);
            statement.executeUpdate();
            int key = readGeneratedKey(statement);
            return new ImpIpgLoadMonfRow(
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
                    null,
                    null,
                    null,
                    null,
                    role,
                    null,
                    false,
                    null,
                    null,
                    note,
                    null);
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось создать impIpgLoadMonfRow", exception);
        }
    }

    @Override
    public int insertBatch(List<ImpIpgLoadMonfRowInsert> rows) {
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
                for (ImpIpgLoadMonfRowInsert row : rows) {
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
                            row.role(),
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
                log.info(() -> "insertBatch impIpgLoadMonfRow n=" + inserted);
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
            throw new DaoException("Не удалось пакетно создать impIpgLoadMonfRow", exception);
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
            String role,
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
        setNvarchar(statement, i++, role);
        setNvarchar(statement, i, note);
    }

    private String updateSql() {
        return "UPDATE " + q("impIpgLoadMonfRow") + " SET"
                + " iilmrSh=?, iilmrExcelRow=?, iilmrCode=?, iilmrName=?, iilmrLimYear=?,"
                + " iilmrQ1=?, iilmrQ2=?, iilmrQ3=?, iilmrQ4=?,"
                + " iilmrM01=?, iilmrM02=?, iilmrM03=?, iilmrM04=?, iilmrM05=?, iilmrM06=?,"
                + " iilmrM07=?, iilmrM08=?, iilmrM09=?, iilmrM10=?, iilmrM11=?, iilmrM12=?,"
                + " iilmrCstAgPn=?, iilmrStcKey=?, iilmrIpgPn=?, iilmrOgKey=?, iilmrRole=?,"
                + " iilmrMergedInto=?, iilmrBlockHard=?, iilmrBlockStart=?, iilmrBlockEnd=?, iilmrNote=?"
                + " WHERE iilmrKey=?";
    }

    private static void bindUpdate(PreparedStatement statement, ImpIpgLoadMonfRow row)
            throws SQLException {
        int i = 1;
        statement.setInt(i++, row.iilmrSh());
        statement.setInt(i++, row.iilmrExcelRow());
        setNvarchar(statement, i++, row.iilmrCode());
        setNvarchar(statement, i++, row.iilmrName());
        setDecimal(statement, i++, row.iilmrLimYear());
        setDecimal(statement, i++, row.iilmrQ1());
        setDecimal(statement, i++, row.iilmrQ2());
        setDecimal(statement, i++, row.iilmrQ3());
        setDecimal(statement, i++, row.iilmrQ4());
        setDecimal(statement, i++, row.iilmrM01());
        setDecimal(statement, i++, row.iilmrM02());
        setDecimal(statement, i++, row.iilmrM03());
        setDecimal(statement, i++, row.iilmrM04());
        setDecimal(statement, i++, row.iilmrM05());
        setDecimal(statement, i++, row.iilmrM06());
        setDecimal(statement, i++, row.iilmrM07());
        setDecimal(statement, i++, row.iilmrM08());
        setDecimal(statement, i++, row.iilmrM09());
        setDecimal(statement, i++, row.iilmrM10());
        setDecimal(statement, i++, row.iilmrM11());
        setDecimal(statement, i++, row.iilmrM12());
        setInt(statement, i++, row.iilmrCstAgPn());
        setInt(statement, i++, row.iilmrStcKey());
        setInt(statement, i++, row.iilmrIpgPn());
        setInt(statement, i++, row.iilmrOgKey());
        setNvarchar(statement, i++, row.iilmrRole());
        setInt(statement, i++, row.iilmrMergedInto());
        statement.setBoolean(i++, row.iilmrBlockHard());
        setInt(statement, i++, row.iilmrBlockStart());
        setInt(statement, i++, row.iilmrBlockEnd());
        setNvarchar(statement, i++, row.iilmrNote());
        statement.setInt(i, row.iilmrKey());
    }

    @Override
    public ImpIpgLoadMonfRow update(ImpIpgLoadMonfRow row) {
        Objects.requireNonNull(row, "row");
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(updateSql())) {
            bindUpdate(statement, row);
            if (statement.executeUpdate() == 0) {
                throw new DaoException("impIpgLoadMonfRow не найден: " + row.iilmrKey());
            }
            // Без повторного findByKey: поля уже в {@code row}; ProgPrep/batch-путь.
            return row;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось обновить impIpgLoadMonfRow=" + row.iilmrKey(), exception);
        }
    }

    @Override
    public int updateBatch(List<ImpIpgLoadMonfRow> rows) {
        return executeUpdateBatch(rows, updateSql(), JdbcImpIpgLoadMonfRowDao::bindUpdate, "updateBatch");
    }

    @Override
    public int updateBatchStamps(List<ImpIpgLoadMonfRow> rows) {
        return executeUpdateBatch(
                rows, updateStampsSql(), JdbcImpIpgLoadMonfRowDao::bindUpdateStamps, "updateBatchStamps");
    }

    @Override
    public int updateBatchMeta(List<ImpIpgLoadMonfRow> rows) {
        return executeUpdateBatch(
                rows, updateMetaSql(), JdbcImpIpgLoadMonfRowDao::bindUpdateMeta, "updateBatchMeta");
    }

    @FunctionalInterface
    private interface RowBinder {
        void bind(PreparedStatement statement, ImpIpgLoadMonfRow row) throws SQLException;
    }

    /**
     * Общий JDBC batch-цикл для полного / stamps / meta UPDATE.
     */
    private int executeUpdateBatch(
            List<ImpIpgLoadMonfRow> rows,
            String sql,
            RowBinder binder,
            String logLabel) {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            boolean prevAuto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                int pending = 0;
                int total = 0;
                for (ImpIpgLoadMonfRow row : rows) {
                    Objects.requireNonNull(row, "row");
                    binder.bind(statement, row);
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
                final int updated = total;
                log.info(() -> logLabel + " impIpgLoadMonfRow n=" + updated);
                return updated;
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(prevAuto);
            }
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось пакетно обновить impIpgLoadMonfRow (" + logLabel + ")", exception);
        }
    }

    private String updateStampsSql() {
        return "UPDATE " + q("impIpgLoadMonfRow") + " SET"
                + " iilmrCstAgPn=?, iilmrStcKey=?, iilmrIpgPn=?, iilmrOgKey=?, iilmrRole=?"
                + " WHERE iilmrKey=?";
    }

    private static void bindUpdateStamps(PreparedStatement statement, ImpIpgLoadMonfRow row)
            throws SQLException {
        int i = 1;
        setInt(statement, i++, row.iilmrCstAgPn());
        setInt(statement, i++, row.iilmrStcKey());
        setInt(statement, i++, row.iilmrIpgPn());
        setInt(statement, i++, row.iilmrOgKey());
        setNvarchar(statement, i++, row.iilmrRole());
        statement.setInt(i, row.iilmrKey());
    }

    private String updateMetaSql() {
        return "UPDATE " + q("impIpgLoadMonfRow") + " SET"
                + " iilmrCstAgPn=?, iilmrStcKey=?, iilmrIpgPn=?, iilmrOgKey=?, iilmrRole=?,"
                + " iilmrMergedInto=?, iilmrBlockHard=?, iilmrBlockStart=?, iilmrBlockEnd=?, iilmrNote=?"
                + " WHERE iilmrKey=?";
    }

    private static void bindUpdateMeta(PreparedStatement statement, ImpIpgLoadMonfRow row)
            throws SQLException {
        int i = 1;
        setInt(statement, i++, row.iilmrCstAgPn());
        setInt(statement, i++, row.iilmrStcKey());
        setInt(statement, i++, row.iilmrIpgPn());
        setInt(statement, i++, row.iilmrOgKey());
        setNvarchar(statement, i++, row.iilmrRole());
        setInt(statement, i++, row.iilmrMergedInto());
        statement.setBoolean(i++, row.iilmrBlockHard());
        setInt(statement, i++, row.iilmrBlockStart());
        setInt(statement, i++, row.iilmrBlockEnd());
        setNvarchar(statement, i++, row.iilmrNote());
        statement.setInt(i, row.iilmrKey());
    }

    @Override
    public boolean delete(int iilmrKey) {
        String sql = "DELETE FROM " + q("impIpgLoadMonfRow") + " WHERE iilmrKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iilmrKey);
            return statement.executeUpdate() > 0;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось удалить impIpgLoadMonfRow=" + iilmrKey, exception);
        }
    }

    @Override
    public int deleteByMonf(int monfKey) {
        String sql = "DELETE FROM " + q("impIpgLoadMonfRow") + " WHERE iilmrMonf = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, monfKey);
            int n = statement.executeUpdate();
            log.info(() -> "deleteByMonf impIpgLoadMonfRow monf=" + monfKey + " n=" + n);
            return n;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось очистить impIpgLoadMonfRow monf=" + monfKey, exception);
        }
    }

    @Override
    public int deleteBySh(int shKey) {
        String sql = "DELETE FROM " + q("impIpgLoadMonfRow") + " WHERE iilmrSh = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, shKey);
            return statement.executeUpdate();
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось очистить impIpgLoadMonfRow sh=" + shKey, exception);
        }
    }

    private List<ImpIpgLoadMonfRow> queryList(String sql, int key) {
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, key);
            List<ImpIpgLoadMonfRow> rows = new ArrayList<>();
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(mapRow(resultSet));
                }
            }
            return rows;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException("Не удалось прочитать impIpgLoadMonfRow", exception);
        }
    }

    private static ImpIpgLoadMonfRow mapRow(ResultSet rs) throws SQLException {
        Timestamp created = rs.getTimestamp("iilmrCreated");
        return new ImpIpgLoadMonfRow(
                rs.getInt("iilmrKey"),
                rs.getInt("iilmrMonf"),
                rs.getInt("iilmrSh"),
                rs.getInt("iilmrExcelRow"),
                rs.getString("iilmrCode"),
                rs.getString("iilmrName"),
                rs.getBigDecimal("iilmrLimYear"),
                rs.getBigDecimal("iilmrQ1"),
                rs.getBigDecimal("iilmrQ2"),
                rs.getBigDecimal("iilmrQ3"),
                rs.getBigDecimal("iilmrQ4"),
                rs.getBigDecimal("iilmrM01"),
                rs.getBigDecimal("iilmrM02"),
                rs.getBigDecimal("iilmrM03"),
                rs.getBigDecimal("iilmrM04"),
                rs.getBigDecimal("iilmrM05"),
                rs.getBigDecimal("iilmrM06"),
                rs.getBigDecimal("iilmrM07"),
                rs.getBigDecimal("iilmrM08"),
                rs.getBigDecimal("iilmrM09"),
                rs.getBigDecimal("iilmrM10"),
                rs.getBigDecimal("iilmrM11"),
                rs.getBigDecimal("iilmrM12"),
                getInteger(rs, "iilmrCstAgPn"),
                getInteger(rs, "iilmrStcKey"),
                getInteger(rs, "iilmrIpgPn"),
                getInteger(rs, "iilmrOgKey"),
                rs.getString("iilmrRole"),
                getInteger(rs, "iilmrMergedInto"),
                rs.getBoolean("iilmrBlockHard"),
                getInteger(rs, "iilmrBlockStart"),
                getInteger(rs, "iilmrBlockEnd"),
                rs.getString("iilmrNote"),
                created == null ? null : created.toLocalDateTime());
    }

    private static Integer getInteger(ResultSet rs, String col) throws SQLException {
        int value = rs.getInt(col);
        return rs.wasNull() ? null : value;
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

    private static void setInt(PreparedStatement statement, int index, Integer value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, value);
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
