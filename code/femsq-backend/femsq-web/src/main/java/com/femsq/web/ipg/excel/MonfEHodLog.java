package com.femsq.web.ipg.excel;

import java.util.ArrayList;
import java.util.List;

/**
 * L2 «Филиалы → организации» для «Ход» ProgPrep (читаемость §6.10.6.9 / E1).
 */
public final class MonfEHodLog {

    /** Заголовок L2. */
    public static final String TITLE = "Филиалы → организации";

    private MonfEHodLog() {
    }

    /**
     * Листья при успешном/частичном прогоне E.
     *
     * @param aliasPool   алиасов в зоне агента
     * @param labels      строк с подписью филиала
     * @param stamped     проставлено организаций
     * @param unresolved  без алиаса
     * @param agKey       ключ агента (nullable — не показывать)
     */
    public static List<String> summaryLines(
            int aliasPool, int labels, int stamped, int unresolved, Integer agKey) {
        List<String> lines = new ArrayList<>(5);
        if (agKey != null) {
            lines.add("Зона агента: #" + agKey);
        }
        lines.add("Алиасов в зоне агента: " + aliasPool);
        lines.add("Строк с подписью филиала: " + labels);
        lines.add("Проставлено организаций: " + stamped);
        lines.add("Без алиаса: " + unresolved);
        return List.copyOf(lines);
    }

    /** Closing L2. */
    public static String closing(int stamped, int unresolved) {
        return "Готово · организаций " + stamped + " · без алиаса " + unresolved;
    }

    /** Skip: нет меток филиала. */
    public static List<String> skipNoLabels() {
        return List.of(
                "Пропуск: нет подписей филиала",
                "(колонка филиала пуста или не найдена при «Разобрать»)");
    }

    /** Skip: нет плана UtPl. */
    public static List<String> skipNoUtPl(int labels) {
        return List.of(
                "Пропуск: на Monf не задан план UtPl — алиасы зоны агента недоступны",
                "Строк с подписью филиала: " + labels);
    }
}
