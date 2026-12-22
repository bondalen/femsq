package com.femsq.web.api.dto;

/**
 * DTO узла состава профиля PART (C2 §6.10.9.3.2c).
 */
public record IpgLdMStcPartMemberDto(
        int stcKey,
        String role,
        Integer parentStc) {
}
