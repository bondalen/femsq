package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * B1s: сверка stamped AggRow с DAG stCost (C2 §6.6.9.6 / таксономия сетки).
 *
 * <p>{@code gridStatus}:
 * {@link MonfAggCostStamp#GRID_MATCH MATCH} ·
 * {@link MonfAggCostStamp#GRID_SHALLOWER SHALLOWER} ·
 * {@link MonfAggCostStamp#GRID_DEEPER DEEPER} ·
 * {@link MonfAggCostStamp#GRID_SIDE SIDE} ·
 * {@link MonfAggCostStamp#GRID_DUP DUP} ·
 * {@link MonfAggCostStamp#GRID_HOLE HOLE} ·
 * {@link MonfAggCostStamp#GRID_PENDING PENDING} (нет stcKey).
 */
public final class MonfAggCostStructureCheck {

    private MonfAggCostStructureCheck() {
    }

    /**
     * Итог B1s.
     *
     * @param rows       AggRow после корректировки gridStatus (+ синтетика HOLE)
     * @param holeKeys   дыры (ожидались ∈ scope)
     * @param extraKeys  SHALLOWER/DEEPER-кандидаты (родитель ∉ AGG)
     * @param compatible дыры и лишнее/side пусты, без DUP
     * @param logLines   WARN/INFO для «Ход»
     */
    public record Result(
            List<ImpIpgLoadMonfAggRowInsert> rows,
            Set<Integer> holeKeys,
            Set<Integer> extraKeys,
            boolean compatible,
            List<String> logLines) {
    }

    /**
     * Сверка без синтетики HOLE (тесты / простой вызов).
     */
    public static Result check(
            List<ImpIpgLoadMonfAggRowInsert> input,
            Map<Integer, Integer> parentByChild,
            Map<Integer, List<Integer>> childrenByParent,
            MonfStcFilterProfile filter) {
        return check(input, parentByChild, childrenByParent, filter, null, Map.of());
    }

    /**
     * Сверка + опционально строки-дыры ({@code excelRow = -stcKey}).
     *
     * @param holeAggKey  aggKey для синтетики HOLE (нужен валидный FK)
     * @param nameByKey   имена stCost для подписей дыр
     */
    public static Result check(
            List<ImpIpgLoadMonfAggRowInsert> input,
            Map<Integer, Integer> parentByChild,
            Map<Integer, List<Integer>> childrenByParent,
            MonfStcFilterProfile filter,
            Integer holeAggKey,
            Map<Integer, String> nameByKey) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(parentByChild, "parentByChild");
        Objects.requireNonNull(childrenByParent, "childrenByParent");
        Objects.requireNonNull(filter, "filter");
        Map<Integer, String> names = nameByKey == null ? Map.of() : nameByKey;

        Set<Integer> found = new HashSet<>();
        Map<Integer, Integer> stcFirstExcel = new LinkedHashMap<>();
        Map<Integer, Integer> stcCount = new HashMap<>();
        for (ImpIpgLoadMonfAggRowInsert row : input) {
            if (row.stcKey() == null) {
                continue;
            }
            int stc = row.stcKey();
            found.add(stc);
            stcCount.merge(stc, 1, Integer::sum);
            stcFirstExcel.putIfAbsent(stc, row.excelRow());
        }

        Set<Integer> scope = new LinkedHashSet<>(filter.effectivePartWhitelist());
        boolean scoped = !scope.isEmpty();

        Set<Integer> holes = new LinkedHashSet<>();
        if (scoped) {
            for (Integer key : scope) {
                if (!found.contains(key)) {
                    holes.add(key);
                }
            }
            for (Integer parent : found) {
                for (Integer child : childrenByParent.getOrDefault(parent, List.of())) {
                    if (scope.contains(child) && !found.contains(child)) {
                        holes.add(child);
                    }
                }
            }
        }

        Set<Integer> extras = new LinkedHashSet<>();
        for (Integer key : found) {
            Integer parent = parentByChild.get(key);
            if (parent == null || found.contains(parent)) {
                continue;
            }
            // TRIPLET/CUSTOM: «лишнее» только если родитель ∈ filter, но его нет в AGG.
            // ALL: любой отсутствующий родитель в DAG.
            if (scoped) {
                if (scope.contains(parent)) {
                    extras.add(key);
                }
            } else {
                extras.add(key);
            }
        }

        List<String> log = new ArrayList<>();
        Set<Integer> dups = new LinkedHashSet<>();
        for (Map.Entry<Integer, Integer> e : stcCount.entrySet()) {
            if (e.getValue() != null && e.getValue() > 1) {
                dups.add(e.getKey());
            }
        }
        if (holes.isEmpty() && extras.isEmpty() && dups.isEmpty()) {
            log.add("B1s: структура совместима · сопоставлено: " + found.size());
        } else {
            if (!holes.isEmpty()) {
                log.add("B1s дыры: " + joinKeys(holes));
            }
            if (!extras.isEmpty()) {
                log.add("B1s лишнее (родитель ∉ AGG): " + joinKeys(extras));
            }
            if (!dups.isEmpty()) {
                log.add("B1s дубли stcKey: " + joinKeys(dups));
            }
        }

        List<ImpIpgLoadMonfAggRowInsert> out = new ArrayList<>(input.size() + holes.size());
        for (ImpIpgLoadMonfAggRowInsert row : input) {
            Integer stc = row.stcKey();
            String grid;
            if (stc == null) {
                grid = MonfAggCostStamp.GRID_PENDING;
            } else if (dups.contains(stc)
                    && !Objects.equals(stcFirstExcel.get(stc), row.excelRow())) {
                grid = MonfAggCostStamp.GRID_DUP;
            } else if (!parentByChild.containsKey(stc) && !childrenByParent.containsKey(stc)) {
                grid = MonfAggCostStamp.GRID_SIDE;
            } else {
                Integer parent = parentByChild.get(stc);
                if (parent == null || found.contains(parent)) {
                    grid = MonfAggCostStamp.GRID_MATCH;
                } else if (hasAncestorInFound(stc, found, parentByChild)) {
                    grid = MonfAggCostStamp.GRID_DEEPER;
                    extras.add(stc);
                } else if (!scoped || scope.contains(parent)) {
                    // ALL или родитель ∈ filter, но отсутствует в AGG
                    grid = MonfAggCostStamp.GRID_SHALLOWER;
                    extras.add(stc);
                } else {
                    // scoped: родитель вне filter (напр. 212 при TRIPLET) — лист фильтра
                    grid = MonfAggCostStamp.GRID_MATCH;
                }
            }
            if (Objects.equals(grid, row.gridStatus())) {
                out.add(row);
            } else {
                out.add(copyWithGrid(row, grid));
            }
        }

        if (holeAggKey != null) {
            for (Integer hole : holes) {
                String nm = names.get(hole);
                if (nm == null || nm.isBlank()) {
                    nm = "stcKey=" + hole;
                }
                out.add(ImpIpgLoadMonfAggRowInsert.auto(
                        resolveMonfKey(input, holeAggKey),
                        holeAggKey,
                        -Math.abs(hole),
                        nm,
                        null,
                        null,
                        hole,
                        MonfAggCostStamp.NAME_WARN_FILTER,
                        MonfAggCostStamp.GRID_HOLE));
            }
        }

        boolean compatible = holes.isEmpty() && extras.isEmpty() && dups.isEmpty();
        return new Result(
                List.copyOf(out),
                Set.copyOf(holes),
                Set.copyOf(extras),
                compatible,
                List.copyOf(log));
    }

    /**
     * Индексы parent/children из списка рёбер DAG.
     *
     * <p>Корни имеют {@code parent=null}; {@link Map#copyOf} их не допускает —
     * копируем через {@link HashMap}.
     */
    public static DagIndex indexDag(Map<Integer, Integer> parentByChild) {
        Objects.requireNonNull(parentByChild, "parentByChild");
        Map<Integer, List<Integer>> children = new HashMap<>();
        for (Map.Entry<Integer, Integer> e : parentByChild.entrySet()) {
            Integer parent = e.getValue();
            if (parent == null) {
                continue;
            }
            children.computeIfAbsent(parent, k -> new ArrayList<>()).add(e.getKey());
        }
        Map<Integer, List<Integer>> childrenFrozen = new HashMap<>();
        for (Map.Entry<Integer, List<Integer>> e : children.entrySet()) {
            childrenFrozen.put(e.getKey(), List.copyOf(e.getValue()));
        }
        return new DagIndex(
                Collections.unmodifiableMap(new HashMap<>(parentByChild)),
                Collections.unmodifiableMap(childrenFrozen));
    }

    /**
     * Путь домена от корня к ключу (имена через {@code › }).
     */
    public static String domainPath(
            Integer stcKey,
            Map<Integer, Integer> parentByChild,
            Map<Integer, String> nameByKey) {
        if (stcKey == null) {
            return null;
        }
        List<Integer> chain = new ArrayList<>();
        Integer cur = stcKey;
        Set<Integer> guard = new HashSet<>();
        while (cur != null && guard.add(cur)) {
            chain.add(cur);
            cur = parentByChild.get(cur);
        }
        Collections.reverse(chain);
        StringBuilder sb = new StringBuilder();
        for (Integer key : chain) {
            if (sb.length() > 0) {
                sb.append(" › ");
            }
            String nm = nameByKey == null ? null : nameByKey.get(key);
            if (nm == null || nm.isBlank()) {
                sb.append(key);
            } else {
                sb.append(nm);
            }
        }
        return sb.toString();
    }

    /**
     * Глубина в DAG (корень = 0).
     */
    public static Integer domainDepth(Integer stcKey, Map<Integer, Integer> parentByChild) {
        if (stcKey == null) {
            return null;
        }
        int depth = 0;
        Integer cur = stcKey;
        Set<Integer> guard = new HashSet<>();
        while (cur != null && parentByChild.get(cur) != null && guard.add(cur)) {
            depth++;
            cur = parentByChild.get(cur);
        }
        return depth;
    }

    /**
     * Недостающий непосредственный родитель (для SHALLOWER/DEEPER).
     */
    public static Integer missingParentKey(Integer stcKey, Set<Integer> found, Map<Integer, Integer> parentByChild) {
        if (stcKey == null) {
            return null;
        }
        Integer parent = parentByChild.get(stcKey);
        if (parent == null) {
            return null;
        }
        if (found != null && found.contains(parent)) {
            return null;
        }
        return parent;
    }

    /**
     * Краткая подсказка действия (рус.) для панели обзора.
     */
    public static String actionHintRu(String gridStatus, Integer missingParent, String missingParentName) {
        if (gridStatus == null) {
            return null;
        }
        return switch (gridStatus) {
            case MonfAggCostStamp.GRID_MATCH, MonfAggCostStamp.GRID_OK ->
                    "Сетка согласована — можно готовить / переносить whitelist.";
            case MonfAggCostStamp.GRID_PENDING ->
                    "Сначала опознайте имя (синоним / filter) — сетка пока не считается.";
            case MonfAggCostStamp.GRID_HOLE, MonfAggCostStamp.GRID_MISSING ->
                    "Добавьте строку в AGG или синоним; либо ослабьте filter.";
            case MonfAggCostStamp.GRID_SHALLOWER -> {
                String p = missingParentName != null && !missingParentName.isBlank()
                        ? missingParentName
                        : (missingParent != null ? String.valueOf(missingParent) : "родителя");
                yield "Плоский бланк: в AGG нет «" + p
                        + "» — часто нормально. При необходимости смените узел («Выбрать в домене…»)"
                        + " или примите и нажмите «Подготовить».";
            }
            case MonfAggCostStamp.GRID_DEEPER -> {
                String p = missingParentName != null && !missingParentName.isBlank()
                        ? missingParentName
                        : (missingParent != null ? String.valueOf(missingParent) : "уровень");
                yield "Дальше по ветви: нет промежуточного «" + p
                        + "» в AGG — смените узел вручную или примите плоский список («Подготовить»).";
            }
            case MonfAggCostStamp.GRID_SIDE ->
                    "Вне ветвей опознанных — смените узел («Выбрать в домене…») или проверьте окно AGG.";
            case MonfAggCostStamp.GRID_DUP ->
                    "Дубль stcKey: для одной из строк выберите другой узел домена («Выбрать в домене…»).";
            default -> null;
        };
    }

    /**
     * DAG-индекс.
     */
    public record DagIndex(
            Map<Integer, Integer> parentByChild,
            Map<Integer, List<Integer>> childrenByParent) {
    }

    private static boolean hasAncestorInFound(
            int stcKey, Set<Integer> found, Map<Integer, Integer> parentByChild) {
        Integer cur = parentByChild.get(stcKey);
        Set<Integer> guard = new HashSet<>();
        while (cur != null && guard.add(cur)) {
            if (found.contains(cur)) {
                return true;
            }
            cur = parentByChild.get(cur);
        }
        return false;
    }

    private static ImpIpgLoadMonfAggRowInsert copyWithGrid(ImpIpgLoadMonfAggRowInsert row, String grid) {
        return new ImpIpgLoadMonfAggRowInsert(
                row.monfKey(),
                row.aggKey(),
                row.excelRow(),
                row.name(),
                row.code(),
                row.limYear(),
                row.stcKey(),
                row.nameStatus(),
                grid,
                row.stcSource(),
                row.stcAutoKey());
    }

    private static int resolveMonfKey(List<ImpIpgLoadMonfAggRowInsert> input, int holeAggKey) {
        for (ImpIpgLoadMonfAggRowInsert row : input) {
            if (row.aggKey() == holeAggKey) {
                return row.monfKey();
            }
        }
        if (!input.isEmpty()) {
            return input.get(0).monfKey();
        }
        return 0;
    }

    private static String joinKeys(Set<Integer> keys) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Integer key : keys) {
            if (!first) {
                sb.append(',');
            }
            sb.append(key);
            first = false;
        }
        return sb.toString();
    }
}
