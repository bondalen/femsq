package com.femsq.web.api.dto;

/**
 * DTO отправителя периода.
 */
public record RaPeriodSenderDto(
        Integer periodKey, Integer ogKey, String ogNm, int raCount, int rcCount) {
}
