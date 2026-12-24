package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Сводки AggRow для HTML «Ход» (B1 / «Распознать cost»), C2 §6.6.9.10.
 *
 * <p>Без простыни строк: только счётчики. HOLE с {@code excelRow &lt; 0} не входят в
 * {@link #inAgg()}.
 */
public record MonfAggCostLogStats(
        int inAgg,
        int stamped,
        int manual,
        int pending,
        int match,
        int soft,
        int hole,
        int dup,
        int filtered) {

    /**
     * Считает метрики по AggRow после B1s.
     *
     * @param rows результат структуры (включая синтетику HOLE)
     */
    public static MonfAggCostLogStats from(List<ImpIpgLoadMonfAggRowInsert> rows) {
        int inAgg = 0;
        int stamped = 0;
        int manual = 0;
        int pending = 0;
        int match = 0;
        int soft = 0;
        int hole = 0;
        int dup = 0;
        int filtered = 0;
        if (rows != null) {
            for (ImpIpgLoadMonfAggRowInsert row : rows) {
                if (row == null) {
                    continue;
                }
                String grid = normalizeGrid(row.gridStatus());
                if (row.excelRow() < 0 || MonfAggCostStamp.GRID_HOLE.equals(grid)
                        || MonfAggCostStamp.GRID_MISSING.equals(grid)) {
                    hole++;
                    continue;
                }
                if (row.isAgentTotal()) {
                    continue;
                }
                inAgg++;
                if (MonfAggCostStamp.NAME_FILTERED.equalsIgnoreCase(row.nameStatus())) {
                    filtered++;
                }
                if (row.stcKey() != null) {
                    stamped++;
                }
                if (ImpIpgLoadMonfAggRowInsert.STC_MANUAL.equalsIgnoreCase(row.stcSource())) {
                    manual++;
                }
                switch (grid) {
                    case MonfAggCostStamp.GRID_MATCH, MonfAggCostStamp.GRID_OK -> match++;
                    case MonfAggCostStamp.GRID_PENDING -> pending++;
                    case MonfAggCostStamp.GRID_DUP -> dup++;
                    case MonfAggCostStamp.GRID_SHALLOWER,
                            MonfAggCostStamp.GRID_DEEPER,
                            MonfAggCostStamp.GRID_SIDE -> soft++;
                    default -> {
                        if (row.stcKey() == null) {
                            pending++;
                        } else {
                            soft++;
                        }
                    }
                }
            }
        }
        return new MonfAggCostLogStats(
                inAgg, stamped, manual, pending, match, soft, hole, dup, filtered);
    }

    /**
     * Одна строка leaf: {@code AggRow=… · stamped=… · manual=…}.
     */
    public String stampedLine(int skippedFilter, int ambiguous) {
        return "AggRow=" + inAgg
                + " · stamped=" + stamped
                + " · manual=" + manual
                + " · skipFilter=" + skippedFilter
                + " · ambiguous=" + ambiguous;
    }

    /**
     * Операторская формулировка опознавания (§6.6.9.11 / фильтр PART).
     *
     * <p>«В фильтре» = штамп к загрузке; «вне фильтра» ≠ ошибка имени.
     */
    public String stampedLineRu(int skippedFilter, int ambiguous) {
        int outOfProfile = Math.max(filtered, skippedFilter);
        int unrecognized = Math.max(0, inAgg - stamped - outOfProfile);
        return "строк в блоке: " + inAgg
                + " · сопоставлено с фильтром: " + stamped
                + " · ручной выбор оператора: " + manual
                + " · вне фильтра статей: " + outOfProfile
                + " · не опознано (имя): " + unrecognized
                + " · неоднозначно: " + ambiguous;
    }

    /**
     * Одна строка leaf по таксономии сетки (без списка ключей).
     */
    public String gridLine() {
        return "сетка: MATCH=" + match
                + " · soft=" + soft
                + " · HOLE=" + hole
                + " · DUP=" + dup
                + " · PENDING=" + pending;
    }

    /**
     * Сетка для «Ход» на русском (§6.6.9.11).
     */
    public String gridLineRu() {
        return "Проверка пути в структуре: совпало: " + match
                + " · мягкие замечания: " + soft
                + " · дыры: " + hole
                + " · дубли: " + dup
                + " · без привязки к статье: " + pending;
    }

    /**
     * Сводки только по строкам одного AGG-окна.
     *
     * @param rows   все AggRow после B1s
     * @param aggKey PK окна
     */
    public static MonfAggCostLogStats fromWindow(List<ImpIpgLoadMonfAggRowInsert> rows, int aggKey) {
        if (rows == null || rows.isEmpty()) {
            return from(List.of());
        }
        List<ImpIpgLoadMonfAggRowInsert> filtered = new ArrayList<>();
        for (ImpIpgLoadMonfAggRowInsert row : rows) {
            if (row != null && row.aggKey() == aggKey) {
                filtered.add(row);
            }
        }
        return from(filtered);
    }

    private static String normalizeGrid(String gridStatus) {
        if (gridStatus == null || gridStatus.isBlank()) {
            return MonfAggCostStamp.GRID_PENDING;
        }
        return gridStatus.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * Разбивка soft по кодам (для unit / отладки; в «Ход» не обязательно).
     */
    static Map<String, Integer> softByCode(List<ImpIpgLoadMonfAggRowInsert> rows) {
        Map<String, Integer> map = new LinkedHashMap<>();
        if (rows == null) {
            return map;
        }
        for (ImpIpgLoadMonfAggRowInsert row : rows) {
            if (row == null || row.excelRow() < 0) {
                continue;
            }
            String g = normalizeGrid(row.gridStatus());
            if (MonfAggCostStamp.GRID_SHALLOWER.equals(g)
                    || MonfAggCostStamp.GRID_DEEPER.equals(g)
                    || MonfAggCostStamp.GRID_SIDE.equals(g)) {
                map.merge(g, 1, Integer::sum);
            }
        }
        return map;
    }
}
