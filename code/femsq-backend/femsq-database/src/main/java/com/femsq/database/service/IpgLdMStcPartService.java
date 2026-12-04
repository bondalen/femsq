package com.femsq.database.service;

import com.femsq.database.model.IpgLdMStcPart;
import java.util.List;
import java.util.Optional;

/**
 * Сервис профилей PART stCost ({@code ags.ipgLdMStcPart}), C2 §6.13.3.
 */
public interface IpgLdMStcPartService {

    /**
     * Все профили.
     */
    List<IpgLdMStcPart> listAll();

    /**
     * По ключу.
     */
    Optional<IpgLdMStcPart> get(int ildspKey);

    /**
     * Создать профиль (имя обязательно).
     */
    IpgLdMStcPart create(String name, String note, List<Integer> stcKeys);

    /**
     * Обновить имя/заметку/состав (полная замена PartP).
     */
    IpgLdMStcPart update(int ildspKey, String name, String note, List<Integer> stcKeys);

    /**
     * Обновить только шапку.
     */
    IpgLdMStcPart updateHeader(int ildspKey, String name, String note);

    /**
     * Добавить stcKey в состав.
     */
    IpgLdMStcPart addMember(int ildspKey, int stcKey);

    /**
     * Убрать stcKey из состава.
     */
    IpgLdMStcPart removeMember(int ildspKey, int stcKey);

    /**
     * Удалить.
     */
    boolean delete(int ildspKey);
}
