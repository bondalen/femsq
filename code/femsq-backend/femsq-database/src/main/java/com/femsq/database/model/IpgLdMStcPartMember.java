package com.femsq.database.model;

/**
 * Узел состава профиля PART ({@code ags.ipgLdMStcPartP}), C2 §6.10.9.3.2c.
 *
 * @param stcKey    ключ статьи
 * @param role      {@code SUM} · {@code INCLUSIVE} · {@code null} (ключ без роли)
 * @param parentStc родитель сложения; {@code null} если роль не задана
 */
public record IpgLdMStcPartMember(
        int stcKey,
        String role,
        Integer parentStc) {
}
