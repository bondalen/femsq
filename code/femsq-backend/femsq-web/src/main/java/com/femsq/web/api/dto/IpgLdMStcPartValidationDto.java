package com.femsq.web.api.dto;

import java.util.List;

/**
 * Результат проверки фильтра сложения: схлопывание cost-net до узлов фильтра.
 *
 * @param ok      можно сохранять
 * @param errors  ошибки дерева
 * @param members состав с вычисленным {@code parentStc}
 */
public record IpgLdMStcPartValidationDto(
        boolean ok,
        List<String> errors,
        List<IpgLdMStcPartMemberDto> members) {
}
