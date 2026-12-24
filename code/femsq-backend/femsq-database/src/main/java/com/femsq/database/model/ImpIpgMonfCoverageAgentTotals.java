package com.femsq.database.model;

import java.util.List;

/**
 * Блок «Покрытие → Итоги агента» (C2 §6.11.9.3).
 *
 * <p>Вердикт: {@code NO_FILE} · {@code CONTRADICTION} · {@code PLAN_MISMATCH} · {@code MATCHED}.
 * План не объявляется достоверным при противоречии файла.
 *
 * @param verdict       код вердикта
 * @param verdictLabel  подпись оператора
 * @param fileRefused   внутренняя сверка файла отказала
 * @param qCount        осей класса Q внутренней сверки
 * @param aCount        осей класса A
 * @param sCount        осей класса S
 * @param filterLabel   подпись фильтра как на «Параметрах»
 * @param totalExcelRow строка «Всего»
 * @param rows          «Всего» + статьи фильтра
 * @param months        12 месяцев «Всего»: файл vs UtPl
 * @param problemLines  отказ / расхождение с планом
 */
public record ImpIpgMonfCoverageAgentTotals(
        String verdict,
        String verdictLabel,
        boolean fileRefused,
        int qCount,
        int aCount,
        int sCount,
        String filterLabel,
        Integer totalExcelRow,
        List<ImpIpgMonfCoverageAgentTotalsRow> rows,
        List<ImpIpgMonfCoverageAgentTotalsMonth> months,
        List<String> problemLines) {
}
