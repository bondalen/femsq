package com.femsq.database.dao;

import com.femsq.database.model.RaSignMap;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * DAO справочника {@code ags.ra_sign_map}.
 */
public interface RaSignMapDao {

    /**
     * Все строки справочника (отдельное соединение).
     *
     * @return список (может быть пустым)
     */
    List<RaSignMap> findAll();

    /**
     * Все строки в рамках уже открытого соединения (reconcile TX).
     *
     * @param connection JDBC-соединение
     * @return список
     * @throws SQLException ошибка чтения
     */
    List<RaSignMap> findAll(Connection connection) throws SQLException;
}
