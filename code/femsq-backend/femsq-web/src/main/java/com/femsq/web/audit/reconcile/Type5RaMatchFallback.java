package com.femsq.web.audit.reconcile;

/**
 * Классификация матча RA для type=5: сначала канонический 4-ключ
 * {@code (sender, cac, period, num)}, иначе unique {@code (period, num)}.
 *
 * <p>Защита от «вечного NEW» при смене отправителя/стройки (задача 0098):
 * hit по unique-ключу → не NEW, а CHANGED (несоответствие атрибутов).</p>
 */
final class Type5RaMatchFallback {

    /**
     * Исход матча доменной строки.
     */
    enum Kind {
        /** Нет строки ни по 4-ключу, ни по (period, num). */
        NEW,
        /** Ровно одна строка по каноническому 4-ключу. */
        MATCHED_CANONICAL,
        /** 4-ключа нет; ровно одна строка по unique (period, num). */
        MATCHED_UNIQUE_KEY,
        /** Несколько строк по 4-ключу. */
        AMBIGUOUS_CANONICAL,
        /** 4-ключа нет; несколько строк по (period, num). */
        AMBIGUOUS_UNIQUE_KEY
    }

    private Type5RaMatchFallback() {
    }

    /**
     * @param canonicalCount число кандидатов по 4-ключу
     * @param uniqueKeyCount число кандидатов по {@code (period, num)} (учитывается только при {@code canonicalCount == 0})
     * @return вид матча
     */
    static Kind classify(int canonicalCount, int uniqueKeyCount) {
        if (canonicalCount == 1) {
            return Kind.MATCHED_CANONICAL;
        }
        if (canonicalCount > 1) {
            return Kind.AMBIGUOUS_CANONICAL;
        }
        if (uniqueKeyCount == 1) {
            return Kind.MATCHED_UNIQUE_KEY;
        }
        if (uniqueKeyCount > 1) {
            return Kind.AMBIGUOUS_UNIQUE_KEY;
        }
        return Kind.NEW;
    }
}
