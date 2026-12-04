package com.femsq.database.dao;

import com.femsq.database.model.IpgUtPlGr;
import com.femsq.database.model.IpgUtPlGrMember;
import java.util.List;
import java.util.Optional;

/**
 * DAO {@code ags.ipgUtPlGr} / {@code ipgUtPlGrP} (C2 §6.13.4).
 */
public interface IpgUtPlGrDao {

    /**
     * Группы ИП с составом.
     */
    List<IpgUtPlGr> findByIpg(int ipgKey);

    /**
     * Группа по ключу.
     */
    Optional<IpgUtPlGr> findByKey(int iuplgKey);

    /**
     * Создать группу.
     */
    IpgUtPlGr insertGroup(int ipgKey, String name);

    /**
     * Переименовать.
     */
    IpgUtPlGr updateGroup(int iuplgKey, String name);

    /**
     * Удалить состав + шапку.
     */
    boolean deleteGroup(int iuplgKey);

    /**
     * Добавить план в группу.
     */
    IpgUtPlGrMember addMember(int groupKey, int plKey);

    /**
     * Убрать членство.
     */
    boolean removeMember(int iuplgpKey);
}
