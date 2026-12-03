package com.femsq.database.model;

import java.util.Objects;

/**
 * Отправитель периода — distinct {@code ra_org_sender} из {@code ra ∪ ra_change}.
 *
 * @param periodKey ключ периода
 * @param ogKey     {@code og.ogKey}
 * @param ogNm      имя организации
 * @param raCount   число строк ra с этим отправителем
 * @param rcCount   число строк ra_change с этим отправителем
 */
public record RaPeriodSender(
        Integer periodKey, Integer ogKey, String ogNm, int raCount, int rcCount) {

    public RaPeriodSender {
        Objects.requireNonNull(periodKey, "periodKey");
        Objects.requireNonNull(ogKey, "ogKey");
    }
}
