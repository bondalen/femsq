package com.femsq.database.service;

import com.femsq.database.dao.IpgLdMOgAliasDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.IpgLdMOgAlias;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Реализация {@link IpgLdMOgAliasService}.
 */
public class DefaultIpgLdMOgAliasService implements IpgLdMOgAliasService {

    private static final Logger log = Logger.getLogger(DefaultIpgLdMOgAliasService.class.getName());

    private final IpgLdMOgAliasDao aliasDao;

    /**
     * @param aliasDao DAO
     */
    public DefaultIpgLdMOgAliasService(IpgLdMOgAliasDao aliasDao) {
        this.aliasDao = Objects.requireNonNull(aliasDao, "aliasDao");
    }

    @Override
    public List<IpgLdMOgAlias> listByAg(int agKey) {
        return aliasDao.findByAg(agKey);
    }

    @Override
    public Optional<IpgLdMOgAlias> get(int ildaKey) {
        return aliasDao.findByKey(ildaKey);
    }

    @Override
    public Optional<IpgLdMOgAlias> findByAgAndAlias(int agKey, String alias) {
        String trimmed = normalizeAlias(alias);
        if (trimmed == null) {
            return Optional.empty();
        }
        return aliasDao.findByAgAndAlias(agKey, trimmed);
    }

    @Override
    public IpgLdMOgAlias create(int agKey, String alias, int ogKey, String note) {
        String trimmed = requireAlias(alias);
        log.info(() -> "createLdMOgAlias ag=" + agKey + " alias=" + trimmed + " og=" + ogKey);
        return aliasDao.insert(agKey, trimmed, ogKey, blankToNull(note));
    }

    @Override
    public IpgLdMOgAlias update(int ildaKey, String alias, int ogKey, String note) {
        String trimmed = requireAlias(alias);
        if (aliasDao.findByKey(ildaKey).isEmpty()) {
            throw new DaoException("ipgLdMOgAlias не найден: " + ildaKey);
        }
        return aliasDao.update(ildaKey, trimmed, ogKey, blankToNull(note));
    }

    @Override
    public boolean delete(int ildaKey) {
        log.info(() -> "deleteLdMOgAlias ildaKey=" + ildaKey);
        return aliasDao.delete(ildaKey);
    }

    /**
     * Trim алиаса; blank → null.
     */
    public static String normalizeAlias(String alias) {
        if (alias == null) {
            return null;
        }
        String trimmed = alias.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String requireAlias(String alias) {
        String trimmed = normalizeAlias(alias);
        if (trimmed == null) {
            throw new DaoException("Алиас филиала не может быть пустым");
        }
        return trimmed;
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
