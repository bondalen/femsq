package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO профиля PART stCost ({@code ags.ipgLdMStcPart}), C2 §6.13.3 / §6.10.9.3.2c.
 */
public record IpgLdMStcPartDto(
        int id,
        String name,
        String note,
        /** ISO local datetime. */
        String created,
        boolean loadAll,
        List<Integer> stcKeys,
        List<IpgLdMStcPartMemberDto> members,
        boolean checkEnabled) {
}
