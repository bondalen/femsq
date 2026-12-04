package com.femsq.web.api.dto;

import java.util.List;

/**
 * DTO группы планов ({@code ags.ipgUtPlGr}), C2 §6.13.4.
 */
public record IpgUtPlGrDto(
        int id,
        int ipgKey,
        String name,
        List<IpgUtPlGrMemberDto> members) {
}
