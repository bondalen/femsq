package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * B1s: сверка stamped AggRow с DAG stCost в пределах filter (C2 §6.6.9.6).
 *
 * <p>Дыры — ожидаемые дети (∈ scope) stamped-родителей, отсутствующие в AGG.
 * Лишнее — stamped-ключ, чей родитель ∈ scope, но сам родитель не stamped.
 * {@code gridStatus}: extra → {@code PENDING}; stamped без extra → {@code OK}.
 */
public final class MonfAggCostStructureCheck {

    private MonfAggCostStructureCheck() {
    }

    /**
     * Итог B1s.
     *
     * @param rows       AggRow после корректировки gridStatus
     * @param holeKeys   дыры (ожидались ∈ scope)
     * @param extraKeys  лишние относительно родителя ∈ scope
     * @param compatible дыры и лишнее пусты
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
     * Сверка.
     *
     * @param input          AggRow после B1
     * @param parentByChild  DAG: child → parent ({@code null} parent = корень)
     * @param childrenByParent parent → children
     * @param filter         iilmStcFilter
     */
    public static Result check(
            List<ImpIpgLoadMonfAggRowInsert> input,
            Map<Integer, Integer> parentByChild,
            Map<Integer, List<Integer>> childrenByParent,
            MonfStcFilterProfile filter) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(parentByChild, "parentByChild");
        Objects.requireNonNull(childrenByParent, "childrenByParent");
        Objects.requireNonNull(filter, "filter");

        Set<Integer> found = new HashSet<>();
        for (ImpIpgLoadMonfAggRowInsert row : input) {
            if (row.stcKey() != null) {
                found.add(row.stcKey());
            }
        }

        Set<Integer> scope = new LinkedHashSet<>(filter.effectivePartWhitelist());
        boolean scoped = !scope.isEmpty();

        Set<Integer> holes = new LinkedHashSet<>();
        if (scoped) {
            // Scope (TRIPLET/CUSTOM): ключи фильтра ∪ дети stamped-родителей ∈ scope.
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
        // ALL: дыры по всему DAG не раздуваем — только extras (родитель ∉ AGG).

        Set<Integer> extras = new LinkedHashSet<>();
        for (Integer key : found) {
            Integer parent = parentByChild.get(key);
            if (parent == null) {
                continue;
            }
            boolean parentInScope = scoped ? scope.contains(parent) : parentByChild.containsKey(parent);
            if (parentInScope && !found.contains(parent)) {
                extras.add(key);
            }
        }

        List<String> log = new ArrayList<>();
        if (holes.isEmpty() && extras.isEmpty()) {
            log.add("B1s: структура совместима · stamped=" + found.size());
        } else {
            if (!holes.isEmpty()) {
                log.add("B1s дыры: " + joinKeys(holes));
            }
            if (!extras.isEmpty()) {
                log.add("B1s лишнее (родитель ∉ AGG): " + joinKeys(extras));
            }
        }

        List<ImpIpgLoadMonfAggRowInsert> out = new ArrayList<>(input.size());
        for (ImpIpgLoadMonfAggRowInsert row : input) {
            Integer stc = row.stcKey();
            String grid;
            if (stc == null) {
                grid = MonfAggCostStamp.GRID_PENDING;
            } else if (extras.contains(stc)) {
                grid = MonfAggCostStamp.GRID_PENDING;
            } else {
                grid = MonfAggCostStamp.GRID_OK;
            }
            if (Objects.equals(grid, row.gridStatus())) {
                out.add(row);
            } else {
                out.add(new ImpIpgLoadMonfAggRowInsert(
                        row.monfKey(),
                        row.aggKey(),
                        row.excelRow(),
                        row.name(),
                        row.code(),
                        row.limYear(),
                        row.stcKey(),
                        row.nameStatus(),
                        grid));
            }
        }

        boolean compatible = holes.isEmpty() && extras.isEmpty();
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
     * DAG-индекс.
     */
    public record DagIndex(
            Map<Integer, Integer> parentByChild,
            Map<Integer, List<Integer>> childrenByParent) {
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
