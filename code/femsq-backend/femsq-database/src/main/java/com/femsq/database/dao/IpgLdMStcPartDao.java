package com.femsq.database.dao;

import com.femsq.database.model.IpgLdMStcPart;
import com.femsq.database.model.IpgLdMStcPartMember;
import java.util.List;
import java.util.Optional;

/**
 * DAO {@code ags.ipgLdMStcPart} / {@code ipgLdMStcPartP} (C2 §6.13.3 / §6.10.9.3.2c).
 */
public interface IpgLdMStcPartDao {

    /**
     * Все профили с составом stcKey.
     */
    List<IpgLdMStcPart> findAll();

    /**
     * По ключу с составом.
     */
    Optional<IpgLdMStcPart> findByKey(int ildspKey);

    /**
     * Создать профиль и состав.
     */
    IpgLdMStcPart insert(String name, String note, List<Integer> stcKeys);

    /**
     * Обновить имя/заметку и заменить состав PartP.
     */
    IpgLdMStcPart update(int ildspKey, String name, String note, List<Integer> stcKeys);

    /**
     * Обновить только шапку (имя/заметка), состав PartP не трогать.
     */
    IpgLdMStcPart updateHeader(int ildspKey, String name, String note);

    /**
     * Добавить stcKey в состав профиля (идемпотентно при UNIQUE).
     */
    IpgLdMStcPart addMember(int ildspKey, int stcKey);

    /**
     * Убрать stcKey из состава профиля.
     */
    IpgLdMStcPart removeMember(int ildspKey, int stcKey);

    /**
     * Заменить состав с ролями и флаг загрузки всех статей.
     */
    IpgLdMStcPart replaceMembers(int ildspKey, boolean loadAll, List<IpgLdMStcPartMember> members);

    /**
     * Удалить PartP + шапку.
     */
    boolean delete(int ildspKey);
}
