package com.femsq.database.service;

import com.femsq.database.dao.IpgUtPlDao;
import com.femsq.database.dao.IpgUtPlGrDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.IpgUtPl;
import com.femsq.database.model.IpgUtPlGr;
import com.femsq.database.model.IpgUtPlGrMember;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Реализация {@link IpgUtPlGrService}.
 */
public class DefaultIpgUtPlGrService implements IpgUtPlGrService {

    private static final Logger log = Logger.getLogger(DefaultIpgUtPlGrService.class.getName());

    private final IpgUtPlGrDao groupDao;
    private final IpgUtPlDao utPlDao;

    /**
     * @param groupDao DAO групп
     * @param utPlDao  DAO планов (проверка pl)
     */
    public DefaultIpgUtPlGrService(IpgUtPlGrDao groupDao, IpgUtPlDao utPlDao) {
        this.groupDao = Objects.requireNonNull(groupDao, "groupDao");
        this.utPlDao = Objects.requireNonNull(utPlDao, "utPlDao");
    }

    @Override
    public List<IpgUtPlGr> listByIpg(int ipgKey) {
        return groupDao.findByIpg(ipgKey);
    }

    @Override
    public Optional<IpgUtPlGr> get(int iuplgKey) {
        return groupDao.findByKey(iuplgKey);
    }

    @Override
    public IpgUtPlGr create(int ipgKey, String name) {
        String trimmed = requireName(name);
        log.info(() -> "createUtPlGr ipg=" + ipgKey + " name=" + trimmed);
        return groupDao.insertGroup(ipgKey, trimmed);
    }

    @Override
    public IpgUtPlGr rename(int iuplgKey, String name) {
        String trimmed = requireName(name);
        if (groupDao.findByKey(iuplgKey).isEmpty()) {
            throw new DaoException("ipgUtPlGr не найден: " + iuplgKey);
        }
        return groupDao.updateGroup(iuplgKey, trimmed);
    }

    @Override
    public boolean delete(int iuplgKey) {
        log.info(() -> "deleteUtPlGr iuplgKey=" + iuplgKey);
        return groupDao.deleteGroup(iuplgKey);
    }

    @Override
    public IpgUtPlGrMember addMember(int groupKey, int plKey) {
        IpgUtPlGr group = groupDao.findByKey(groupKey)
                .orElseThrow(() -> new DaoException("ipgUtPlGr не найден: " + groupKey));
        IpgUtPl plan = utPlDao.findUtPlByKey(plKey)
                .orElseThrow(() -> new DaoException("ipgUtPl не найден: " + plKey));
        if (plan.iuplIpg() != group.iuplgIpg()) {
            throw new DaoException(
                    "План " + plKey + " принадлежит другой ИП (" + plan.iuplIpg()
                            + "), группа — ИП " + group.iuplgIpg());
        }
        boolean already = group.members().stream().anyMatch(m -> m.iuplgpPl() == plKey);
        if (already) {
            throw new DaoException("План " + plKey + " уже в группе " + groupKey);
        }
        return groupDao.addMember(groupKey, plKey);
    }

    @Override
    public boolean removeMember(int iuplgpKey) {
        log.info(() -> "removeUtPlGrMember iuplgpKey=" + iuplgpKey);
        return groupDao.removeMember(iuplgpKey);
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new DaoException("Наименование группы обязательно");
        }
        return name.trim();
    }
}
