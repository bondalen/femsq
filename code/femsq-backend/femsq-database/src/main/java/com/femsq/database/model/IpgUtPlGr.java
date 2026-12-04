package com.femsq.database.model;

import java.util.List;

/**
 * Группа планов агента на ИП ({@code ags.ipgUtPlGr} + PartP), C2 §6.13.4.
 *
 * @param iuplgKey PK
 * @param iuplgIpg ИП
 * @param iuplgNm  наименование
 * @param members  состав (планы)
 */
public record IpgUtPlGr(
        int iuplgKey,
        int iuplgIpg,
        String iuplgNm,
        List<IpgUtPlGrMember> members) {
}
