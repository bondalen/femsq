package com.femsq.web.ipg.excel;

import com.femsq.database.model.IpgLdMStcPartMember;
import com.femsq.database.model.StIpgTreeNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Схлопывание cost-net до узлов фильтра: ближайший предок из фильтра.
 */
public final class MonfStcFilterCollapse {

    private MonfStcFilterCollapse() {
    }

    /**
     * Рёбра сетки для подъёма к предкам фильтра.
     *
     * @param parents    ребёнок → родители
     * @param underTotal ключи под «Всего», включая сам {@code 212}
     */
    public record Grid(Map<Integer, Set<Integer>> parents, Set<Integer> underTotal) {
    }

    /**
     * Итог схлопывания: состав с вычисленным родителем либо ошибки дерева.
     *
     * @param members состав после схлопывания
     * @param errors  ошибки сохранения
     */
    public record Outcome(List<IpgLdMStcPartMember> members, List<String> errors) {
        public boolean ok() {
            return errors == null || errors.isEmpty();
        }
    }

    /**
     * Сетка из обхода {@code fnSt}. Повторы DAG учитываются как несколько родителей.
     *
     * @param tree  узлы сети
     * @param total корень фильтра «Всего»
     */
    public static Grid gridFromTree(List<StIpgTreeNode> tree, int total) {
        Map<Integer, Set<Integer>> parents = new HashMap<>();
        Map<Integer, Set<Integer>> children = new HashMap<>();
        if (tree != null) {
            for (StIpgTreeNode n : tree) {
                if (n == null || n.childKey() == null || n.parentKey() == null) {
                    continue;
                }
                parents.computeIfAbsent(n.childKey(), k -> new HashSet<>()).add(n.parentKey());
                children.computeIfAbsent(n.parentKey(), k -> new HashSet<>()).add(n.childKey());
            }
        }
        Set<Integer> under = new HashSet<>();
        collect(total, children, under);
        return new Grid(parents, under);
    }

    /**
     * Сетка из явных рёбер (unit-тесты).
     *
     * @param edges пары родитель → ребёнок
     * @param total корень «Всего»
     */
    public static Grid gridFromEdges(List<int[]> edges, int total) {
        Map<Integer, Set<Integer>> parents = new HashMap<>();
        Map<Integer, Set<Integer>> children = new HashMap<>();
        if (edges != null) {
            for (int[] e : edges) {
                if (e == null || e.length < 2) {
                    continue;
                }
                parents.computeIfAbsent(e[1], k -> new HashSet<>()).add(e[0]);
                children.computeIfAbsent(e[0], k -> new HashSet<>()).add(e[1]);
            }
        }
        Set<Integer> under = new HashSet<>();
        collect(total, children, under);
        return new Grid(parents, under);
    }

    /**
     * Вычисляет родителя каждой статьи фильтра. Входной {@code parentStc} не используется.
     *
     * @param members состав фильтра без корня {@code 212}
     * @param grid    рёбра cost-net
     */
    public static Outcome collapse(List<IpgLdMStcPartMember> members, Grid grid) {
        List<String> errors = new ArrayList<>();
        List<IpgLdMStcPartMember> out = new ArrayList<>();
        if (members == null || members.isEmpty()) {
            return new Outcome(List.of(), errors);
        }
        Objects.requireNonNull(grid, "grid");
        Set<Integer> seen = new LinkedHashSet<>();
        Set<Integer> filter = new LinkedHashSet<>();
        filter.add(MonfStcFilterValidator.TOTAL);
        List<IpgLdMStcPartMember> accepted = new ArrayList<>();
        for (IpgLdMStcPartMember m : members) {
            if (m == null || m.stcKey() <= 0) {
                continue;
            }
            if (!seen.add(m.stcKey())) {
                errors.add("Статья " + m.stcKey() + " указана повторно");
                continue;
            }
            if (m.stcKey() == MonfStcFilterValidator.TOTAL) {
                errors.add("Корень 212 не входит в состав слагаемых");
                continue;
            }
            if (!grid.underTotal().contains(m.stcKey())) {
                errors.add("Статья " + m.stcKey() + " не лежит под «Всего» (212) в сетке затрат");
                continue;
            }
            filter.add(m.stcKey());
            accepted.add(m);
        }
        Map<Integer, Set<Integer>> memo = new HashMap<>();
        for (IpgLdMStcPartMember m : accepted) {
            Set<Integer> nearest = closestAncestors(
                    nearestAncestors(m.stcKey(), filter, grid, memo, new HashSet<>()), grid);
            if (nearest.size() != 1) {
                if (nearest.isEmpty()) {
                    errors.add("Статья " + m.stcKey() + " не достигает «Всего» по сетке затрат");
                } else {
                    errors.add("Статья " + m.stcKey()
                            + " имеет несколько предков фильтра: " + joinKeys(nearest)
                            + ". Уберите лишнюю ветвь, чтобы фильтр стал деревом");
                }
                out.add(new IpgLdMStcPartMember(
                        m.stcKey(), MonfStcFilterProfile.normalizeRole(m.role()), null));
                continue;
            }
            int parent = nearest.iterator().next();
            String role = MonfStcFilterProfile.normalizeRole(m.role());
            if (MonfStcFilterProfile.ROLE_SUM.equals(role)
                    && m.stcKey() == MonfStcFilterValidator.SMR_UZ
                    && parent == MonfStcFilterValidator.TOTAL) {
                errors.add("215 «СМР+УЗ/АВ» не входит в сумму 212");
            }
            Integer storedParent = role == null ? null : parent;
            out.add(new IpgLdMStcPartMember(m.stcKey(), role, storedParent));
        }
        return new Outcome(List.copyOf(out), List.copyOf(errors));
    }

    private static Set<Integer> nearestAncestors(
            int node,
            Set<Integer> filter,
            Grid grid,
            Map<Integer, Set<Integer>> memo,
            Set<Integer> walking) {
        Set<Integer> cached = memo.get(node);
        if (cached != null) {
            return cached;
        }
        if (!walking.add(node)) {
            return Set.of();
        }
        Set<Integer> found = new LinkedHashSet<>();
        Set<Integer> parents = grid.parents().get(node);
        if (parents != null) {
            for (Integer parent : parents) {
                if (parent == null) {
                    continue;
                }
                if (filter.contains(parent)) {
                    found.add(parent);
                } else {
                    found.addAll(nearestAncestors(parent, filter, grid, memo, walking));
                }
            }
        }
        walking.remove(node);
        Set<Integer> frozen = Set.copyOf(found);
        memo.put(node, frozen);
        return frozen;
    }

    /**
     * Из найденных предков фильтра оставляет несравнимые: {@code 212} снимается,
     * если уже есть более близкий {@code 187}.
     */
    private static Set<Integer> closestAncestors(Set<Integer> nearest, Grid grid) {
        if (nearest.size() <= 1) {
            return nearest;
        }
        Set<Integer> keep = new LinkedHashSet<>();
        for (Integer candidate : nearest) {
            boolean dominated = false;
            for (Integer other : nearest) {
                if (!candidate.equals(other) && isAncestor(candidate, other, grid)) {
                    dominated = true;
                    break;
                }
            }
            if (!dominated) {
                keep.add(candidate);
            }
        }
        return keep;
    }

    /**
     * {@code ancestor} лежит выше {@code node} по рёбрам сетки.
     */
    private static boolean isAncestor(int ancestor, int node, Grid grid) {
        if (ancestor == node) {
            return false;
        }
        return walkUp(node, ancestor, grid, new HashSet<>());
    }

    private static boolean walkUp(int node, int ancestor, Grid grid, Set<Integer> seen) {
        if (!seen.add(node)) {
            return false;
        }
        Set<Integer> parents = grid.parents().get(node);
        if (parents == null) {
            return false;
        }
        if (parents.contains(ancestor)) {
            return true;
        }
        for (Integer parent : parents) {
            if (parent != null && walkUp(parent, ancestor, grid, seen)) {
                return true;
            }
        }
        return false;
    }

    private static void collect(int key, Map<Integer, Set<Integer>> children, Set<Integer> out) {
        if (!out.add(key)) {
            return;
        }
        Set<Integer> ch = children.get(key);
        if (ch == null) {
            return;
        }
        for (Integer c : ch) {
            collect(c, children, out);
        }
    }

    private static String joinKeys(Set<Integer> keys) {
        List<Integer> sorted = new ArrayList<>(keys);
        sorted.sort(Integer::compareTo);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sorted.size(); i++) {
            if (i > 0) {
                sb.append('+');
            }
            sb.append(sorted.get(i));
        }
        return sb.toString();
    }
}
