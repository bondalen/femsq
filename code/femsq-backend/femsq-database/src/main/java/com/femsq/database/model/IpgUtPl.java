package com.femsq.database.model;

import java.time.LocalDate;

/**
 * План агента на ИП ({@code ags.ipgUtPl}), enriched lookup (§6.13.1).
 *
 * @param iuplKey  PK
 * @param iuplNm   наименование
 * @param iuplDate дата
 * @param iuplAg   агент ({@code ogAg.ogaKey})
 * @param iuplIpg  ИП ({@code ipg.ipgKey})
 * @param ogaCode  код агента ({@code ogAg.ogaCode}), для Access-лукапа
 * @param agNm     наименование организации агента ({@code og.ogNm} via {@code ogaOg})
 */
public record IpgUtPl(
        int iuplKey,
        String iuplNm,
        LocalDate iuplDate,
        int iuplAg,
        int iuplIpg,
        String ogaCode,
        String agNm
) {
}
