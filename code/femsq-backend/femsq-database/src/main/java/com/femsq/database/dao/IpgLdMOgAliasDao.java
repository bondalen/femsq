package com.femsq.database.dao;

import com.femsq.database.model.IpgLdMOgAlias;
import java.util.List;
import java.util.Optional;

/**
 * DAO {@code ags.ipgLdMOgAlias} (C2 §6.9.3).
 */
public interface IpgLdMOgAliasDao {

    /**
     * Алиасы зоны агента.
     */
    List<IpgLdMOgAlias> findByAg(int agKey);

    /**
     * По ключу.
     */
    Optional<IpgLdMOgAlias> findByKey(int ildaKey);

    /**
     * Точный match alias в зоне агента (после trim на стороне сервиса).
     */
    Optional<IpgLdMOgAlias> findByAgAndAlias(int agKey, String alias);

    /**
     * Создать алиас.
     */
    IpgLdMOgAlias insert(int agKey, String alias, int ogKey, String note);

    /**
     * Обновить alias / цель / заметку.
     */
    IpgLdMOgAlias update(int ildaKey, String alias, int ogKey, String note);

    /**
     * Удалить.
     */
    boolean delete(int ildaKey);
}
