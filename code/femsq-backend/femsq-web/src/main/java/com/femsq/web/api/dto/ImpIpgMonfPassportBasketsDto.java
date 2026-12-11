package com.femsq.web.api.dto;

import java.util.List;

/**
 * GraphQL DTO сводки корзин 2/4 (C2 §6.6.9.13.1).
 */
public record ImpIpgMonfPassportBasketsDto(
        int monfKey,
        int ipgKey,
        int basket2Count,
        int basket4Count,
        List<ImpIpgMonfPassportBasket2RowDto> basket2,
        List<ImpIpgMonfPassportBasket4RowDto> basket4) {
}
