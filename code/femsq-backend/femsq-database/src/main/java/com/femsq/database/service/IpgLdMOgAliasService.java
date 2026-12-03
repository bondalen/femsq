package com.femsq.database.service;

import com.femsq.database.model.IpgLdMOgAlias;
import java.util.List;
import java.util.Optional;

/**
 * Сервис алиасов филиалов LdM ({@code ags.ipgLdMOgAlias}), C2 §6.9.3.
 */
public interface IpgLdMOgAliasService {

    /**
     * Список алиасов зоны агента.
     */
    List<IpgLdMOgAlias> listByAg(int agKey);

    /**
     * По ключу.
     */
    Optional<IpgLdMOgAlias> get(int ildaKey);

    /**
     * Lookup по trim-алиасу в зоне агента.
     */
    Optional<IpgLdMOgAlias> findByAgAndAlias(int agKey, String alias);

    /**
     * Создать (alias trim; blank запрещён).
     */
    IpgLdMOgAlias create(int agKey, String alias, int ogKey, String note);

    /**
     * Обновить.
     */
    IpgLdMOgAlias update(int ildaKey, String alias, int ogKey, String note);

    /**
     * Удалить.
     */
    boolean delete(int ildaKey);
}
