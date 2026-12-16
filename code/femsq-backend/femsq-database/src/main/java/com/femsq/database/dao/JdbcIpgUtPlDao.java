package com.femsq.database.dao;

import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.IpgUtPl;
import com.femsq.database.model.IpgUtPlMonthSeriesWrite;
import com.femsq.database.model.IpgUtPlP;
import com.femsq.database.model.IpgUtPlPnLmMnCell;
import com.femsq.database.model.IpgUtPlPnLmMnStcSum;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC-реализация {@link IpgUtPlDao} (C2 O2 §4.2).
 */
public class JdbcIpgUtPlDao implements IpgUtPlDao {

    private static final Logger log = Logger.getLogger(JdbcIpgUtPlDao.class.getName());

    private final ConnectionFactory connectionFactory;
    private final DatabaseConfigurationService configurationService;

    public JdbcIpgUtPlDao(
            ConnectionFactory connectionFactory,
            DatabaseConfigurationService configurationService) {
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory");
        this.configurationService = Objects.requireNonNull(
                configurationService, "configurationService");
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

    /**
     * SELECT плана с кодом/именем агента (Access-лукап §6.13.1).
     */
    private String utPlSelectSql() {
        return "SELECT u.iuplKey, u.iuplNm, u.iuplDate, u.iuplAg, u.iuplIpg,"
                + " a.ogaCode, o.ogNm AS agNm"
                + " FROM " + q("ipgUtPl") + " u"
                + " LEFT JOIN " + q("ogAg") + " a ON a.ogaKey = u.iuplAg"
                + " LEFT JOIN " + q("og") + " o ON o.ogKey = a.ogaOg";
    }

    @Override
    public List<IpgUtPl> findUtPlByIpg(int ipgKey) {
        String sql = utPlSelectSql() + " WHERE u.iuplIpg = ? ORDER BY u.iuplNm, u.iuplKey";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ipgKey);
            try (ResultSet rs = statement.executeQuery()) {
                List<IpgUtPl> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(mapUtPl(rs));
                }
                return List.copyOf(result);
            }
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException("Не удалось прочитать ipgUtPl по ipg=" + ipgKey, exception);
        }
    }

    @Override
    public Optional<IpgUtPl> findUtPlByKey(int iuplKey) {
        String sql = utPlSelectSql() + " WHERE u.iuplKey = ?";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, iuplKey);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapUtPl(rs));
            }
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException("Не удалось прочитать ipgUtPl key=" + iuplKey, exception);
        }
    }

    @Override
    public IpgUtPl createUtPl(int ipgKey, int agKey, String name, LocalDate date) {
        String sql = "INSERT INTO " + q("ipgUtPl")
                + " (iuplNm, iuplDate, iuplAg, iuplIpg) VALUES (?, ?, ?, ?)";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {
            if (name == null || name.isBlank()) {
                statement.setNull(1, Types.NVARCHAR);
            } else {
                statement.setNString(1, name.trim());
            }
            if (date == null) {
                statement.setNull(2, Types.DATE);
            } else {
                statement.setDate(2, Date.valueOf(date));
            }
            statement.setInt(3, agKey);
            statement.setInt(4, ipgKey);
            statement.executeUpdate();
            int key = readGeneratedKey(statement, "ipgUtPl");
            log.info(() -> "createUtPl key=" + key + " ipg=" + ipgKey + " ag=" + agKey);
            return findUtPlByKey(key).orElseThrow(
                    () -> new DaoException("ipgUtPl не найден после insert key=" + key));
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException("Не удалось создать ipgUtPl", exception);
        }
    }

    @Override
    public List<IpgUtPlP> findUtPlPByPlan(int plKey) {
        String sql = "SELECT iuplpKey, iuplpPl, iuplpIpgPn, iuplpLim, iuplpSubAg FROM "
                + q("ipgUtPlP") + " WHERE iuplpPl = ? ORDER BY iuplpIpgPn, iuplpKey";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, plKey);
            try (ResultSet rs = statement.executeQuery()) {
                List<IpgUtPlP> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(mapUtPlP(rs));
                }
                return List.copyOf(result);
            }
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException("Не удалось прочитать ipgUtPlP pl=" + plKey, exception);
        }
    }

    @Override
    public Optional<IpgUtPlP> findUtPlP(int plKey, int ipgpKey) {
        String sql = "SELECT iuplpKey, iuplpPl, iuplpIpgPn, iuplpLim, iuplpSubAg FROM "
                + q("ipgUtPlP")
                + " WHERE iuplpPl = ? AND iuplpIpgPn = ? AND iuplpSubAg IS NULL";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, plKey);
            statement.setInt(2, ipgpKey);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapUtPlP(rs));
            }
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException(
                    "Не удалось найти ipgUtPlP pl=" + plKey + " pn=" + ipgpKey, exception);
        }
    }

    @Override
    public IpgUtPlP createUtPlP(int plKey, int ipgpKey) {
        String sql = "INSERT INTO " + q("ipgUtPlP")
                + " (iuplpPl, iuplpIpgPn) VALUES (?, ?)";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, plKey);
            statement.setInt(2, ipgpKey);
            statement.executeUpdate();
            int key = readGeneratedKey(statement, "ipgUtPlP");
            log.info(() -> "createUtPlP key=" + key + " pl=" + plKey + " pn=" + ipgpKey);
            return findUtPlPByKey(connection, key).orElseThrow(
                    () -> new DaoException("ipgUtPlP не найден после insert key=" + key));
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException("Не удалось создать ipgUtPlP", exception);
        }
    }

    private Optional<IpgUtPlP> findUtPlPByKey(Connection connection, int key) throws SQLException {
        String sql = "SELECT iuplpKey, iuplpPl, iuplpIpgPn, iuplpLim, iuplpSubAg FROM "
                + q("ipgUtPlP") + " WHERE iuplpKey = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, key);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapUtPlP(rs));
            }
        }
    }

    @Override
    public List<IpgUtPlPnLmMnCell> findLmMnByPlPn(int plPnKey) {
        String sql = "SELECT iuplpmKey, iuplpmPlPn, iuplpmStCost, iuplpmMn, iuplpmLim FROM "
                + q("ipgUtPlPnLmMn")
                + " WHERE iuplpmPlPn = ? ORDER BY iuplpmMn, iuplpmStCost";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, plPnKey);
            try (ResultSet rs = statement.executeQuery()) {
                List<IpgUtPlPnLmMnCell> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(new IpgUtPlPnLmMnCell(
                            rs.getInt("iuplpmKey"),
                            rs.getInt("iuplpmPlPn"),
                            rs.getInt("iuplpmStCost"),
                            rs.getInt("iuplpmMn"),
                            rs.getBigDecimal("iuplpmLim")));
                }
                return List.copyOf(result);
            }
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException("Не удалось прочитать LmMn plPn=" + plPnKey, exception);
        }
    }

    @Override
    public List<IpgUtPlPnLmMnStcSum> sumLmMnByPlanGrouped(int plKey) {
        String sql = "SELECT m.iuplpmPlPn, m.iuplpmStCost, SUM(m.iuplpmLim) AS limSum FROM "
                + q("ipgUtPlPnLmMn") + " m"
                + " INNER JOIN " + q("ipgUtPlP") + " p ON p.iuplpKey = m.iuplpmPlPn"
                + " WHERE p.iuplpPl = ?"
                + " GROUP BY m.iuplpmPlPn, m.iuplpmStCost";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, plKey);
            try (ResultSet rs = statement.executeQuery()) {
                List<IpgUtPlPnLmMnStcSum> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(new IpgUtPlPnLmMnStcSum(
                            rs.getInt("iuplpmPlPn"),
                            rs.getInt("iuplpmStCost"),
                            rs.getBigDecimal("limSum")));
                }
                log.info(() -> "sumLmMnByPlanGrouped pl=" + plKey + " groups=" + result.size());
                return List.copyOf(result);
            }
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException("Не удалось агрегировать LmMn pl=" + plKey, exception);
        }
    }

    @Override
    public List<IpgUtPlPnLmMnCell> listLmMnByPlan(int plKey) {
        String sql = "SELECT m.iuplpmKey, m.iuplpmPlPn, m.iuplpmStCost, m.iuplpmMn, m.iuplpmLim FROM "
                + q("ipgUtPlPnLmMn") + " m"
                + " INNER JOIN " + q("ipgUtPlP") + " p ON p.iuplpKey = m.iuplpmPlPn"
                + " WHERE p.iuplpPl = ?"
                + " ORDER BY m.iuplpmPlPn, m.iuplpmMn, m.iuplpmStCost";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, plKey);
            try (ResultSet rs = statement.executeQuery()) {
                List<IpgUtPlPnLmMnCell> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(new IpgUtPlPnLmMnCell(
                            rs.getInt("iuplpmKey"),
                            rs.getInt("iuplpmPlPn"),
                            rs.getInt("iuplpmStCost"),
                            rs.getInt("iuplpmMn"),
                            rs.getBigDecimal("iuplpmLim")));
                }
                log.info(() -> "listLmMnByPlan pl=" + plKey + " cells=" + result.size());
                return List.copyOf(result);
            }
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException("Не удалось прочитать LmMn pl=" + plKey, exception);
        }
    }

    private static final int ST_TOTAL = 212;

    @Override
    public void upsertLmMnCell(int plPnKey, int stCost, int month, BigDecimal lim) {
        try (Connection connection = connectionFactory.createConnection()) {
            upsertLmMnCell(connection, plPnKey, stCost, month, lim);
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException(
                    "Не удалось upsert LmMn plPn=" + plPnKey + " st=" + stCost + " m=" + month,
                    exception);
        }
    }

    @Override
    public void replaceLmMnMonthSeries(int plPnKey, int stCost, BigDecimal[] months12) {
        requireMonths12(months12);
        try (Connection connection = connectionFactory.createConnection()) {
            replaceLmMnMonthSeries(connection, plPnKey, stCost, months12);
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException(
                    "Не удалось replace LmMn series plPn=" + plPnKey + " st=" + stCost,
                    exception);
        }
    }

    @Override
    public IpgUtPlP writeMonthsAtStc(
            int plKey,
            int ipgpKey,
            int stCost,
            BigDecimal[] months12,
            BigDecimal limYear,
            BigDecimal[] quarters) {
        requireMonths12(months12);
        try (Connection connection = connectionFactory.createConnection()) {
            Optional<IpgUtPlP> existing = findUtPlP(connection, plKey, ipgpKey);
            IpgUtPlP header = existing.isPresent()
                    ? existing.get()
                    : createUtPlP(connection, plKey, ipgpKey);
            int plPnKey = header.iuplpKey();
            replaceLmMnMonthSeries(connection, plPnKey, stCost, months12);
            if (stCost == ST_TOTAL) {
                if (quarters == null || quarters.length != 4) {
                    throw new IllegalArgumentException("quarters must be length 4 for stCost=212");
                }
                syncWideMonthsAndLim(connection, plPnKey, months12, limYear, quarters);
            }
            return header;
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException(
                    "Не удалось writeMonthsAtStc pl=" + plKey + " pn=" + ipgpKey + " st=" + stCost,
                    exception);
        }
    }

    @Override
    public void syncWideMonthsAndLim(
            int plPnKey,
            BigDecimal[] months212,
            BigDecimal limYear,
            BigDecimal[] quarters) {
        requireMonths12(months212);
        if (quarters == null || quarters.length != 4) {
            throw new IllegalArgumentException("quarters must be length 4");
        }
        try (Connection connection = connectionFactory.createConnection()) {
            syncWideMonthsAndLim(connection, plPnKey, months212, limYear, quarters);
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException("Не удалось sync wide M*/Lim plPn=" + plPnKey, exception);
        }
    }

    private void upsertLmMnCell(
            Connection connection, int plPnKey, int stCost, int month, BigDecimal lim)
            throws SQLException {
        boolean delete = lim == null || lim.compareTo(BigDecimal.ZERO) == 0;
        if (delete) {
            String del = "DELETE FROM " + q("ipgUtPlPnLmMn")
                    + " WHERE iuplpmPlPn = ? AND iuplpmStCost = ? AND iuplpmMn = ?";
            try (PreparedStatement statement = connection.prepareStatement(del)) {
                statement.setInt(1, plPnKey);
                statement.setInt(2, stCost);
                statement.setInt(3, month);
                statement.executeUpdate();
            }
            return;
        }
        String upd = "UPDATE " + q("ipgUtPlPnLmMn")
                + " SET iuplpmLim = ? WHERE iuplpmPlPn = ? AND iuplpmStCost = ? AND iuplpmMn = ?";
        try (PreparedStatement statement = connection.prepareStatement(upd)) {
            statement.setBigDecimal(1, lim);
            statement.setInt(2, plPnKey);
            statement.setInt(3, stCost);
            statement.setInt(4, month);
            int updated = statement.executeUpdate();
            if (updated > 0) {
                return;
            }
        }
        String ins = "INSERT INTO " + q("ipgUtPlPnLmMn")
                + " (iuplpmPlPn, iuplpmStCost, iuplpmMn, iuplpmLim) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(ins)) {
            statement.setInt(1, plPnKey);
            statement.setInt(2, stCost);
            statement.setInt(3, month);
            statement.setBigDecimal(4, lim);
            statement.executeUpdate();
        }
    }

    /**
     * Полная замена серии месяцев: один DELETE по (plPn, stCost) + batch INSERT.
     */
    private void replaceLmMnMonthSeries(
            Connection connection, int plPnKey, int stCost, BigDecimal[] months12)
            throws SQLException {
        String del = "DELETE FROM " + q("ipgUtPlPnLmMn")
                + " WHERE iuplpmPlPn = ? AND iuplpmStCost = ?";
        try (PreparedStatement statement = connection.prepareStatement(del)) {
            statement.setInt(1, plPnKey);
            statement.setInt(2, stCost);
            statement.executeUpdate();
        }
        String ins = "INSERT INTO " + q("ipgUtPlPnLmMn")
                + " (iuplpmPlPn, iuplpmStCost, iuplpmMn, iuplpmLim) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(ins)) {
            int batch = 0;
            for (int m = 1; m <= 12; m++) {
                BigDecimal lim = months12[m - 1];
                if (lim == null || lim.compareTo(BigDecimal.ZERO) == 0) {
                    continue;
                }
                statement.setInt(1, plPnKey);
                statement.setInt(2, stCost);
                statement.setInt(3, m);
                statement.setBigDecimal(4, lim);
                statement.addBatch();
                batch++;
            }
            if (batch > 0) {
                statement.executeBatch();
            }
        }
    }

    private Optional<IpgUtPlP> findUtPlP(Connection connection, int plKey, int ipgpKey)
            throws SQLException {
        String sql = "SELECT iuplpKey, iuplpPl, iuplpIpgPn, iuplpLim, iuplpSubAg FROM "
                + q("ipgUtPlP")
                + " WHERE iuplpPl = ? AND iuplpIpgPn = ? AND iuplpSubAg IS NULL";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, plKey);
            statement.setInt(2, ipgpKey);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapUtPlP(rs));
            }
        }
    }

    private IpgUtPlP createUtPlP(Connection connection, int plKey, int ipgpKey)
            throws SQLException {
        String sql = "INSERT INTO " + q("ipgUtPlP")
                + " (iuplpPl, iuplpIpgPn) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, plKey);
            statement.setInt(2, ipgpKey);
            statement.executeUpdate();
            int key = readGeneratedKey(statement, "ipgUtPlP");
            log.info(() -> "createUtPlP key=" + key + " pl=" + plKey + " pn=" + ipgpKey);
            return findUtPlPByKey(connection, key).orElseThrow(
                    () -> new DaoException("ipgUtPlP не найден после insert key=" + key));
        }
    }

    private void syncWideMonthsAndLim(
            Connection connection,
            int plPnKey,
            BigDecimal[] months212,
            BigDecimal limYear,
            BigDecimal[] quarters) throws SQLException {
        String sql = "UPDATE " + q("ipgUtPlP") + " SET "
                + "iuplpLim=?, "
                + "iuplpQ1=?, iuplpM01=?, iuplpM02=?, iuplpM03=?, "
                + "iuplpQ2=?, iuplpM04=?, iuplpM05=?, iuplpM06=?, "
                + "iuplpQ3=?, iuplpM07=?, iuplpM08=?, iuplpM09=?, "
                + "iuplpQ4=?, iuplpM10=?, iuplpM11=?, iuplpM12=? "
                + "WHERE iuplpKey=?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int i = 1;
            setDecimal(statement, i++, limYear);
            setDecimal(statement, i++, quarters[0]);
            setDecimal(statement, i++, months212[0]);
            setDecimal(statement, i++, months212[1]);
            setDecimal(statement, i++, months212[2]);
            setDecimal(statement, i++, quarters[1]);
            setDecimal(statement, i++, months212[3]);
            setDecimal(statement, i++, months212[4]);
            setDecimal(statement, i++, months212[5]);
            setDecimal(statement, i++, quarters[2]);
            setDecimal(statement, i++, months212[6]);
            setDecimal(statement, i++, months212[7]);
            setDecimal(statement, i++, months212[8]);
            setDecimal(statement, i++, quarters[3]);
            setDecimal(statement, i++, months212[9]);
            setDecimal(statement, i++, months212[10]);
            setDecimal(statement, i++, months212[11]);
            statement.setInt(i, plPnKey);
            statement.executeUpdate();
        }
    }

    private static void requireMonths12(BigDecimal[] months12) {
        if (months12 == null || months12.length != 12) {
            throw new IllegalArgumentException("months12 must be length 12");
        }
    }

    @Override
    public void writeMonthSeriesBatch(int plKey, List<IpgUtPlMonthSeriesWrite> writes) {
        if (writes == null || writes.isEmpty()) {
            return;
        }
        try (Connection connection = connectionFactory.createConnection()) {
            boolean prevAuto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                Map<Integer, Integer> pnToPlPn = loadPlPnMap(connection, plKey);
                Set<Integer> needed = new HashSet<>();
                for (IpgUtPlMonthSeriesWrite write : writes) {
                    needed.add(write.ipgpKey());
                }
                List<Integer> missing = new ArrayList<>();
                for (Integer ipgp : needed) {
                    if (!pnToPlPn.containsKey(ipgp)) {
                        missing.add(ipgp);
                    }
                }
                if (!missing.isEmpty()) {
                    createUtPlPMissing(connection, plKey, missing, pnToPlPn);
                }

                try (Statement ddl = connection.createStatement()) {
                    // Hikari переиспользует сессию: #tmp живут до disconnect —
                    // DROP до CREATE (синтаксис 2012, без DROP IF EXISTS).
                    dropTempIfExists(ddl, "#femsqApplyKeys");
                    dropTempIfExists(ddl, "#femsqApplyCells");
                    dropTempIfExists(ddl, "#femsqApplyWide");
                    ddl.executeUpdate("CREATE TABLE #femsqApplyKeys ("
                            + "plPn int NOT NULL, stCost int NOT NULL)");
                    ddl.executeUpdate("CREATE TABLE #femsqApplyCells ("
                            + "plPn int NOT NULL, stCost int NOT NULL,"
                            + " mn int NOT NULL, lim decimal(28,8) NOT NULL)");
                    ddl.executeUpdate("CREATE TABLE #femsqApplyWide ("
                            + "plPn int NOT NULL PRIMARY KEY,"
                            + " lim decimal(28,8) NULL,"
                            + " q1 decimal(28,8) NULL, m01 decimal(28,8) NULL,"
                            + " m02 decimal(28,8) NULL, m03 decimal(28,8) NULL,"
                            + " q2 decimal(28,8) NULL, m04 decimal(28,8) NULL,"
                            + " m05 decimal(28,8) NULL, m06 decimal(28,8) NULL,"
                            + " q3 decimal(28,8) NULL, m07 decimal(28,8) NULL,"
                            + " m08 decimal(28,8) NULL, m09 decimal(28,8) NULL,"
                            + " q4 decimal(28,8) NULL, m10 decimal(28,8) NULL,"
                            + " m11 decimal(28,8) NULL, m12 decimal(28,8) NULL)");
                }

                String insKey = "INSERT INTO #femsqApplyKeys (plPn, stCost) VALUES (?, ?)";
                String insCell = "INSERT INTO #femsqApplyCells (plPn, stCost, mn, lim)"
                        + " VALUES (?, ?, ?, ?)";
                String insWide = "INSERT INTO #femsqApplyWide ("
                        + "plPn, lim, q1, m01, m02, m03, q2, m04, m05, m06,"
                        + " q3, m07, m08, m09, q4, m10, m11, m12)"
                        + " VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";

                try (PreparedStatement keyPs = connection.prepareStatement(insKey);
                     PreparedStatement cellPs = connection.prepareStatement(insCell);
                     PreparedStatement widePs = connection.prepareStatement(insWide)) {
                    int keyBatch = 0;
                    int cellBatch = 0;
                    int wideBatch = 0;
                    for (IpgUtPlMonthSeriesWrite write : writes) {
                        Integer plPn = pnToPlPn.get(write.ipgpKey());
                        if (plPn == null) {
                            throw new DaoException(
                                    "ipgUtPlP отсутствует после ensure pn=" + write.ipgpKey());
                        }
                        keyPs.setInt(1, plPn);
                        keyPs.setInt(2, write.stCost());
                        keyPs.addBatch();
                        keyBatch++;

                        BigDecimal[] months = write.months12();
                        for (int m = 1; m <= 12; m++) {
                            BigDecimal lim = months[m - 1];
                            if (lim == null || lim.compareTo(BigDecimal.ZERO) == 0) {
                                continue;
                            }
                            cellPs.setInt(1, plPn);
                            cellPs.setInt(2, write.stCost());
                            cellPs.setInt(3, m);
                            cellPs.setBigDecimal(4, lim);
                            cellPs.addBatch();
                            cellBatch++;
                        }

                        if (write.stCost() == ST_TOTAL) {
                            BigDecimal[] q = write.quarters();
                            int i = 1;
                            widePs.setInt(i++, plPn);
                            setDecimal(widePs, i++, write.limYear());
                            setDecimal(widePs, i++, q[0]);
                            setDecimal(widePs, i++, months[0]);
                            setDecimal(widePs, i++, months[1]);
                            setDecimal(widePs, i++, months[2]);
                            setDecimal(widePs, i++, q[1]);
                            setDecimal(widePs, i++, months[3]);
                            setDecimal(widePs, i++, months[4]);
                            setDecimal(widePs, i++, months[5]);
                            setDecimal(widePs, i++, q[2]);
                            setDecimal(widePs, i++, months[6]);
                            setDecimal(widePs, i++, months[7]);
                            setDecimal(widePs, i++, months[8]);
                            setDecimal(widePs, i++, q[3]);
                            setDecimal(widePs, i++, months[9]);
                            setDecimal(widePs, i++, months[10]);
                            setDecimal(widePs, i, months[11]);
                            widePs.addBatch();
                            wideBatch++;
                        }

                        if (keyBatch >= 500) {
                            keyPs.executeBatch();
                            keyBatch = 0;
                        }
                        if (cellBatch >= 500) {
                            cellPs.executeBatch();
                            cellBatch = 0;
                        }
                        if (wideBatch >= 200) {
                            widePs.executeBatch();
                            wideBatch = 0;
                        }
                    }
                    if (keyBatch > 0) {
                        keyPs.executeBatch();
                    }
                    if (cellBatch > 0) {
                        cellPs.executeBatch();
                    }
                    if (wideBatch > 0) {
                        widePs.executeBatch();
                    }
                }

                try (Statement exec = connection.createStatement()) {
                    exec.executeUpdate(
                            "DELETE m FROM " + q("ipgUtPlPnLmMn") + " m"
                                    + " INNER JOIN #femsqApplyKeys k"
                                    + " ON m.iuplpmPlPn = k.plPn AND m.iuplpmStCost = k.stCost");
                    exec.executeUpdate(
                            "INSERT INTO " + q("ipgUtPlPnLmMn")
                                    + " (iuplpmPlPn, iuplpmStCost, iuplpmMn, iuplpmLim)"
                                    + " SELECT plPn, stCost, mn, lim FROM #femsqApplyCells");
                    exec.executeUpdate(
                            "UPDATE u SET"
                                    + " u.iuplpLim = w.lim,"
                                    + " u.iuplpQ1 = w.q1, u.iuplpM01 = w.m01,"
                                    + " u.iuplpM02 = w.m02, u.iuplpM03 = w.m03,"
                                    + " u.iuplpQ2 = w.q2, u.iuplpM04 = w.m04,"
                                    + " u.iuplpM05 = w.m05, u.iuplpM06 = w.m06,"
                                    + " u.iuplpQ3 = w.q3, u.iuplpM07 = w.m07,"
                                    + " u.iuplpM08 = w.m08, u.iuplpM09 = w.m09,"
                                    + " u.iuplpQ4 = w.q4, u.iuplpM10 = w.m10,"
                                    + " u.iuplpM11 = w.m11, u.iuplpM12 = w.m12"
                                    + " FROM " + q("ipgUtPlP") + " u"
                                    + " INNER JOIN #femsqApplyWide w ON u.iuplpKey = w.plPn");
                }

                connection.commit();
                log.info(() -> "writeMonthSeriesBatch pl=" + plKey
                        + " series=" + writes.size()
                        + " createdUtPlP=" + missing.size());
            } catch (SQLException | RuntimeException ex) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    log.log(Level.WARNING, "rollback writeMonthSeriesBatch", rollbackEx);
                }
                throw ex;
            } finally {
                try (Statement cleanup = connection.createStatement()) {
                    dropTempIfExists(cleanup, "#femsqApplyKeys");
                    dropTempIfExists(cleanup, "#femsqApplyCells");
                    dropTempIfExists(cleanup, "#femsqApplyWide");
                } catch (SQLException cleanupEx) {
                    log.log(Level.WARNING, "cleanup #femsqApply* failed", cleanupEx);
                }
                connection.setAutoCommit(prevAuto);
            }
        } catch (SQLException | DatabaseConfigurationService.MissingConfigurationException exception) {
            throw new DaoException(
                    "Не удалось writeMonthSeriesBatch pl=" + plKey + " n=" + writes.size(),
                    exception);
        }
    }

    /**
     * DROP локальной {@code #tmp} (SQL Server 2012; пул соединений не рвёт сессию).
     */
    private static void dropTempIfExists(Statement statement, String tempName) throws SQLException {
        statement.executeUpdate(
                "IF OBJECT_ID('tempdb.." + tempName + "') IS NOT NULL DROP TABLE " + tempName);
    }

    /**
     * Карта ipgpKey → iuplpKey для плана (SubAg IS NULL).
     */
    private Map<Integer, Integer> loadPlPnMap(Connection connection, int plKey)
            throws SQLException {
        String sql = "SELECT iuplpKey, iuplpIpgPn FROM " + q("ipgUtPlP")
                + " WHERE iuplpPl = ? AND iuplpSubAg IS NULL";
        Map<Integer, Integer> map = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, plKey);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getInt("iuplpIpgPn"), rs.getInt("iuplpKey"));
                }
            }
        }
        return map;
    }

    /**
     * Создать недостающие UtPlP; дополняет {@code pnToPlPn}.
     */
    private void createUtPlPMissing(
            Connection connection,
            int plKey,
            List<Integer> missingIpgp,
            Map<Integer, Integer> pnToPlPn) throws SQLException {
        final int chunk = 50;
        for (int offset = 0; offset < missingIpgp.size(); offset += chunk) {
            int end = Math.min(offset + chunk, missingIpgp.size());
            List<Integer> slice = missingIpgp.subList(offset, end);
            StringBuilder values = new StringBuilder();
            for (int i = 0; i < slice.size(); i++) {
                if (i > 0) {
                    values.append(',');
                }
                values.append("(?,?)");
            }
            String insertOut = "INSERT INTO " + q("ipgUtPlP")
                    + " (iuplpPl, iuplpIpgPn)"
                    + " OUTPUT INSERTED.iuplpKey, INSERTED.iuplpIpgPn"
                    + " VALUES " + values;
            try (PreparedStatement statement = connection.prepareStatement(insertOut)) {
                int idx = 1;
                for (Integer ipgp : slice) {
                    statement.setInt(idx++, plKey);
                    statement.setInt(idx++, ipgp);
                }
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        pnToPlPn.put(rs.getInt(2), rs.getInt(1));
                    }
                }
            }
        }
        log.info(() -> "createUtPlPMissing pl=" + plKey + " n=" + missingIpgp.size());
    }

    private static IpgUtPl mapUtPl(ResultSet rs) throws SQLException {
        Date date = rs.getDate("iuplDate");
        return new IpgUtPl(
                rs.getInt("iuplKey"),
                rs.getNString("iuplNm"),
                date == null ? null : date.toLocalDate(),
                rs.getInt("iuplAg"),
                rs.getInt("iuplIpg"),
                trimToNull(rs.getNString("ogaCode")),
                trimToNull(rs.getNString("agNm")));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static IpgUtPlP mapUtPlP(ResultSet rs) throws SQLException {
        int sub = rs.getInt("iuplpSubAg");
        Integer subAg = rs.wasNull() ? null : sub;
        return new IpgUtPlP(
                rs.getInt("iuplpKey"),
                rs.getInt("iuplpPl"),
                rs.getInt("iuplpIpgPn"),
                rs.getBigDecimal("iuplpLim"),
                subAg);
    }

    private static void setDecimal(PreparedStatement statement, int index, BigDecimal value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.DECIMAL);
        } else {
            statement.setBigDecimal(index, value);
        }
    }

    private int readGeneratedKey(PreparedStatement statement, String label) throws SQLException {
        try (ResultSet keys = statement.getGeneratedKeys()) {
            if (!keys.next()) {
                throw new DaoException("Не получен IDENTITY для " + label);
            }
            return keys.getInt(1);
        }
    }

    @Override
    public int deleteLmMnOutsideKeepStc(
            int plKey, Collection<Integer> ipgpKeys, Set<Integer> keepStc) {
        Objects.requireNonNull(ipgpKeys, "ipgpKeys");
        Objects.requireNonNull(keepStc, "keepStc");
        if (ipgpKeys.isEmpty() || keepStc.isEmpty()) {
            return 0;
        }
        List<Integer> ipgps = new ArrayList<>(new HashSet<>(ipgpKeys));
        List<Integer> keep = new ArrayList<>(keepStc);
        StringBuilder ipgpPh = new StringBuilder();
        StringBuilder keepPh = new StringBuilder();
        for (int i = 0; i < ipgps.size(); i++) {
            if (i > 0) {
                ipgpPh.append(',');
            }
            ipgpPh.append('?');
        }
        for (int i = 0; i < keep.size(); i++) {
            if (i > 0) {
                keepPh.append(',');
            }
            keepPh.append('?');
        }
        // SQL Server 2012: DELETE … FROM … JOIN
        String sql = "DELETE m FROM " + q("ipgUtPlPnLmMn") + " m"
                + " INNER JOIN " + q("ipgUtPlP") + " p ON p.iuplpKey = m.iuplpmPlPn"
                + " WHERE p.iuplpPl = ?"
                + " AND p.iuplpIpgPn IN (" + ipgpPh + ")"
                + " AND m.iuplpmStCost NOT IN (" + keepPh + ")";
        try (Connection connection = connectionFactory.createConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int i = 1;
            statement.setInt(i++, plKey);
            for (Integer ipgp : ipgps) {
                statement.setInt(i++, ipgp);
            }
            for (Integer stc : keep) {
                statement.setInt(i++, stc);
            }
            int deleted = statement.executeUpdate();
            if (deleted > 0) {
                final int delF = deleted;
                log.info(() -> "deleteLmMnOutsideKeepStc pl=" + plKey
                        + " ipgp=" + ipgps.size()
                        + " keep=" + keep.size()
                        + " deleted=" + delF);
            }
            return deleted;
        } catch (DatabaseConfigurationService.MissingConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DaoException(
                    "Не удалось deleteLmMnOutsideKeepStc pl=" + plKey, exception);
        }
    }
}
