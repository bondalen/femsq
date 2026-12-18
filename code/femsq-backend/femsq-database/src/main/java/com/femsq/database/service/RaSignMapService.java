package com.femsq.database.service;

import com.femsq.database.model.RaSignCatalog;
import com.femsq.database.model.RaSignMap;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Сервис справочника признаков type=5.
 */
public interface RaSignMapService {

    /**
     * Сырые строки справочника.
     *
     * @return список
     */
    List<RaSignMap> listAll();

    /**
     * Каталог из БД (пусто → {@link RaSignCatalog#defaults()}).
     *
     * @return каталог
     */
    RaSignCatalog loadCatalog();

    /**
     * Каталог в рамках TX reconcile.
     *
     * @param connection JDBC
     * @return каталог
     * @throws SQLException ошибка чтения
     */
    RaSignCatalog loadCatalog(Connection connection) throws SQLException;
}
