package com.femsq.web.api.dto;

/**
 * DTO членства группы планов ({@code ags.ipgUtPlGrP}), C2 §6.13.4.
 */
public record IpgUtPlGrMemberDto(
        int id,
        int groupKey,
        int plKey,
        IpgUtPlDto plan) {
}
