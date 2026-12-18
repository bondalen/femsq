package com.femsq.database.dao;

import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.RaSignMap;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC {@link RaSignMapDao} для {@code ags.ra_sign_map}.
 */
public class JdbcRaSignMapDao implements RaSignMapDao {

    private static final Logger log = Logger.getLogger(JdbcRaSignMapDao.class.getName());
    private static final String TABLE_NAME = "ags.ra_sign_map";
    private static final String SELECT_ALL =
            "SELECT rsm_key, rsm_excel, rsm_domain, rsm_kind, rsm_note FROM "
                    + TABLE_NAME + " ORDER BY rsm_key";

    private final ConnectionFactory connectionFactory;

    /**
     * @param connectionFactory фабрика соединений
     */
    public JdbcRaSignMapDao(ConnectionFactory connectionFactory) {
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory");
    }

    @Override
    public List<RaSignMap> findAll() {
        try (Connection connection = connectionFactory.createConnection()) {
            return findAll(connection);
        } catch (SQLException exception) {
            log.log(Level.SEVERE, "Failed to read ra_sign_map", exception);
            throw new DaoException("Не удалось загрузить ags.ra_sign_map", exception);
        }
    }

    @Override
    public List<RaSignMap> findAll(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        try (PreparedStatement statement = connection.prepareStatement(SELECT_ALL);
             ResultSet resultSet = statement.executeQuery()) {
            List<RaSignMap> result = new ArrayList<>();
            while (resultSet.next()) {
                result.add(new RaSignMap(
                        resultSet.getInt("rsm_key"),
                        resultSet.getNString("rsm_excel"),
                        resultSet.getNString("rsm_domain"),
                        resultSet.getNString("rsm_kind"),
                        resultSet.getNString("rsm_note")
                ));
            }
            return List.copyOf(result);
        }
    }
}
