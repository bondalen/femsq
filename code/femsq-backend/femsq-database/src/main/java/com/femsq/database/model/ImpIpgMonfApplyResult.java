package com.femsq.database.model;

import java.util.List;

/**
 * Итог MERGE Monf staging → UtPlP / LmMn@212 (C2 §6.6.7).
 *
 * @param monfKey        ключ Monf
 * @param utPlKey        план агента
 * @param ipgKey         ИП
 * @param dryRun         только отбор без записи
 * @param parsedCount    кандидаты ROOT+ipgPn до dedupe
 * @param appliedCount   записано (или dry ok)
 * @param unmatchedCount mergedInto skip (G)
 * @param ambiguousCount dualSkip + blockHard
 * @param errorCount     ошибки записи
 * @param problems       краткие сообщения (сэмпл)
 * @param logHtml        HTML-лог
 */
public record ImpIpgMonfApplyResult(
        int monfKey,
        int utPlKey,
        int ipgKey,
        boolean dryRun,
        int parsedCount,
        int appliedCount,
        int unmatchedCount,
        int ambiguousCount,
        int errorCount,
        List<String> problems,
        String logHtml) {
}
