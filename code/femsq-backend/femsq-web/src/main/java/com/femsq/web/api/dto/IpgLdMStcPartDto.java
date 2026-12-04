package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO профиля PART stCost ({@code ags.ipgLdMStcPart}), C2 §6.13.3.
 */
public record IpgLdMStcPartDto(
        int id,
        String name,
        String note,
        /** ISO local datetime. */
        String created,
        List<Integer> stcKeys) {
}
