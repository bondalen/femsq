package com.femsq.database.model;

import java.time.LocalDateTime;

/**
 * Алиас филиала LdM в зоне агента ({@code ags.ipgLdMOgAlias}), C2 §6.9.3.
 *
 * @param ildaKey     PK
 * @param ildaAg      агент ({@code ogAg.ogaKey} = {@code ipgUtPl.iuplAg})
 * @param ildaAlias   метка из Excel после trim
 * @param ildaOg      целевой филиал {@code og.ogKey}
 * @param ildaNote    заметка
 * @param ildaCreated создано
 */
public record IpgLdMOgAlias(
        int ildaKey,
        int ildaAg,
        String ildaAlias,
        int ildaOg,
        String ildaNote,
        LocalDateTime ildaCreated) {
}
