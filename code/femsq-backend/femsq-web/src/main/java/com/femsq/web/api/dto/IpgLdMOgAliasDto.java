package com.femsq.web.api.dto;

/**
 * DTO алиаса филиала LdM ({@code ags.ipgLdMOgAlias}), C2 §6.9.3.
 */
public record IpgLdMOgAliasDto(
        int id,
        int agKey,
        String alias,
        int ogKey,
        String note,
        /** ISO local datetime. */
        String created) {
}
