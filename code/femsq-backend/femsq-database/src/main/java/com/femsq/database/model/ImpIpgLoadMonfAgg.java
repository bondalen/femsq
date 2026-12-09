package com.femsq.database.model;

import java.time.LocalDateTime;

/**
 * AGG-окно cost под Monf ({@code ags.impIpgLoadMonfAgg}), C2 §6.6.9.
 *
 * @param iilmaKey     PK
 * @param iilmaMonf    FK {@code impIpgLoadMonf}
 * @param iilmaScheme  {@code ipgSh} или {@code null} (общий блок агента)
 * @param iilmaNum     порядок окна
 * @param iilmaStart   первая строка Excel (incl.)
 * @param iilmaEnd     последняя строка Excel (incl.)
 * @param iilmaNote    заметка
 * @param iilmaCreated создано
 */
public record ImpIpgLoadMonfAgg(
        int iilmaKey,
        int iilmaMonf,
        Integer iilmaScheme,
        int iilmaNum,
        int iilmaStart,
        int iilmaEnd,
        String iilmaNote,
        LocalDateTime iilmaCreated
) {
}
