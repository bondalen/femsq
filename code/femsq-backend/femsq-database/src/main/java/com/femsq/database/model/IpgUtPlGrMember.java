package com.femsq.database.model;

/**
 * Член группы планов ({@code ags.ipgUtPlGrP}) с enrich плана, C2 §6.13.4.
 *
 * @param iuplgpKey PK членства
 * @param iuplgpGr  группа
 * @param iuplgpPl  план ({@code ipgUtPl.iuplKey})
 * @param plan      enrich-план (может быть null, если план удалён)
 */
public record IpgUtPlGrMember(
        int iuplgpKey,
        int iuplgpGr,
        int iuplgpPl,
        IpgUtPl plan) {
}
