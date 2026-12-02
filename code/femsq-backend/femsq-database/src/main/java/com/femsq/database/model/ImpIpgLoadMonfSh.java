package com.femsq.database.model;

import java.time.LocalDateTime;

/**
 * Диапазон схемы под Monf ({@code ags.impIpgLoadMonfSh}), C2 §6.6.3.
 *
 * @param iilmsKey     PK
 * @param iilmsMonf    FK {@code impIpgLoadMonf}
 * @param iilmsScheme  {@code ipgSh}
 * @param iilmsNum     порядок окна
 * @param iilmsStart   первая строка Excel (incl.)
 * @param iilmsEnd     последняя строка Excel (incl.)
 * @param iilmsNote    заметка
 * @param iilmsCreated создано
 */
public record ImpIpgLoadMonfSh(
        int iilmsKey,
        int iilmsMonf,
        int iilmsScheme,
        int iilmsNum,
        int iilmsStart,
        int iilmsEnd,
        String iilmsNote,
        LocalDateTime iilmsCreated
) {
}
