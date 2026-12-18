package com.femsq.database.model;

/**
 * Строка справочника Excel «Признак» → домен type=5 ({@code ags.ra_sign_map}).
 *
 * @param rsmKey    PK
 * @param rsmExcel  точное значение колонки «Признак»
 * @param rsmDomain значение {@code ags.ra.ra_type} (для RC — {@code null})
 * @param rsmKind   {@code RA} или {@code RC}
 * @param rsmNote   комментарий
 */
public record RaSignMap(
        int rsmKey,
        String rsmExcel,
        String rsmDomain,
        String rsmKind,
        String rsmNote) {
}
