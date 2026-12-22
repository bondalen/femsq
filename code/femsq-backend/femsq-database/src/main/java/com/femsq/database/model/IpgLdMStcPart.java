package com.femsq.database.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Профиль фильтра PART stCost для LdM ({@code ags.ipgLdMStcPart} + PartP), C2 §6.13.3 / §6.10.9.3.2c.
 *
 * @param ildspKey     PK
 * @param ildspNm      наименование профиля
 * @param ildspNote    заметка
 * @param ildspCreated создано
 * @param ildspLoadAll грузить все опознанные статьи (как ALL), сверка по дереву
 * @param stcKeys      состав {@code stcKey} из PartP (может быть пустым)
 * @param members      состав с ролями (порядок как в БД)
 */
public record IpgLdMStcPart(
        int ildspKey,
        String ildspNm,
        String ildspNote,
        LocalDateTime ildspCreated,
        boolean ildspLoadAll,
        List<Integer> stcKeys,
        List<IpgLdMStcPartMember> members) {
}
