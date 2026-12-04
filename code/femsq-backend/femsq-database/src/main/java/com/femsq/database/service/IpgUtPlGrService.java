package com.femsq.database.service;

import com.femsq.database.model.IpgUtPlGr;
import com.femsq.database.model.IpgUtPlGrMember;
import java.util.List;
import java.util.Optional;

/**
 * Сервис групп планов UtPl ({@code ags.ipgUtPlGr}), C2 §6.13.4.
 */
public interface IpgUtPlGrService {

    /**
     * Группы ИП.
     */
    List<IpgUtPlGr> listByIpg(int ipgKey);

    /**
     * По ключу.
     */
    Optional<IpgUtPlGr> get(int iuplgKey);

    /**
     * Создать группу.
     */
    IpgUtPlGr create(int ipgKey, String name);

    /**
     * Переименовать.
     */
    IpgUtPlGr rename(int iuplgKey, String name);

    /**
     * Удалить группу.
     */
    boolean delete(int iuplgKey);

    /**
     * Добавить план.
     */
    IpgUtPlGrMember addMember(int groupKey, int plKey);

    /**
     * Убрать план.
     */
    boolean removeMember(int iuplgpKey);
}
