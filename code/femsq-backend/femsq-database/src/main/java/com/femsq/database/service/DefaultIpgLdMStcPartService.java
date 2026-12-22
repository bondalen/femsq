package com.femsq.database.service;

import com.femsq.database.dao.IpgLdMStcPartDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.IpgLdMStcPart;
import com.femsq.database.model.IpgLdMStcPartMember;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Реализация {@link IpgLdMStcPartService}.
 */
public class DefaultIpgLdMStcPartService implements IpgLdMStcPartService {

    private static final Logger log = Logger.getLogger(DefaultIpgLdMStcPartService.class.getName());

    private final IpgLdMStcPartDao partDao;

    /**
     * @param partDao DAO
     */
    public DefaultIpgLdMStcPartService(IpgLdMStcPartDao partDao) {
        this.partDao = Objects.requireNonNull(partDao, "partDao");
    }

    @Override
    public List<IpgLdMStcPart> listAll() {
        return partDao.findAll();
    }

    @Override
    public Optional<IpgLdMStcPart> get(int ildspKey) {
        return partDao.findByKey(ildspKey);
    }

    @Override
    public IpgLdMStcPart create(String name, String note, List<Integer> stcKeys) {
        String trimmed = requireName(name);
        log.info(() -> "createLdMStcPart name=" + trimmed + " stcCount="
                + (stcKeys == null ? 0 : stcKeys.size()));
        return partDao.insert(trimmed, blankToNull(note), stcKeys == null ? List.of() : stcKeys);
    }

    @Override
    public IpgLdMStcPart update(int ildspKey, String name, String note, List<Integer> stcKeys) {
        String trimmed = requireName(name);
        if (partDao.findByKey(ildspKey).isEmpty()) {
            throw new DaoException("ipgLdMStcPart не найден: " + ildspKey);
        }
        return partDao.update(ildspKey, trimmed, blankToNull(note), stcKeys == null ? List.of() : stcKeys);
    }

    @Override
    public IpgLdMStcPart updateHeader(int ildspKey, String name, String note) {
        String trimmed = requireName(name);
        log.info(() -> "updateLdMStcPartHeader ildspKey=" + ildspKey);
        return partDao.updateHeader(ildspKey, trimmed, blankToNull(note));
    }

    @Override
    public IpgLdMStcPart addMember(int ildspKey, int stcKey) {
        log.info(() -> "addLdMStcPartMember part=" + ildspKey + " stc=" + stcKey);
        return partDao.addMember(ildspKey, stcKey);
    }

    @Override
    public IpgLdMStcPart removeMember(int ildspKey, int stcKey) {
        log.info(() -> "removeLdMStcPartMember part=" + ildspKey + " stc=" + stcKey);
        return partDao.removeMember(ildspKey, stcKey);
    }

    @Override
    public IpgLdMStcPart saveMembers(int ildspKey, boolean loadAll, List<IpgLdMStcPartMember> members) {
        if (partDao.findByKey(ildspKey).isEmpty()) {
            throw new DaoException("ipgLdMStcPart не найден: " + ildspKey);
        }
        log.info(() -> "saveLdMStcPartMembers ildspKey=" + ildspKey
                + " loadAll=" + loadAll
                + " count=" + (members == null ? 0 : members.size()));
        return partDao.replaceMembers(ildspKey, loadAll, members == null ? List.of() : members);
    }

    @Override
    public boolean delete(int ildspKey) {
        log.info(() -> "deleteLdMStcPart ildspKey=" + ildspKey);
        return partDao.delete(ildspKey);
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new DaoException("Наименование фильтра PART обязательно");
        }
        return name.trim();
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
