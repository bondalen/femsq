package com.femsq.database.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Профиль фильтра PART stCost для LdM ({@code ags.ipgLdMStcPart} + PartP), C2 §6.13.3.
 *
 * @param ildspKey     PK
 * @param ildspNm      наименование профиля
 * @param ildspNote    заметка
 * @param ildspCreated создано
 * @param stcKeys      состав {@code stcKey} из PartP (может быть пустым)
 */
public record IpgLdMStcPart(
        int ildspKey,
        String ildspNm,
        String ildspNote,
        LocalDateTime ildspCreated,
        List<Integer> stcKeys) {
}
