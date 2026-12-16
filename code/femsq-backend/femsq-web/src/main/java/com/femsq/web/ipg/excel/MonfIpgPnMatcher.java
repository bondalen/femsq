package com.femsq.web.ipg.excel;

import com.femsq.database.model.IpgPn;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Сопоставление Monf-строки с {@code ipgPn} (код+схема+SmTtl / unique в схеме).
 *
 * <p>Общий блок для Apply (§6.6) и ProgPrep D (§6.6.4 / §6.11.7).
 * При {@code schemeKey != null} кандидаты ограничиваются {@code ipgpSh}; cross-scheme
 * unique запрещён (иначе dual ИД+АД схлопывается в один носитель).
 */
public final class MonfIpgPnMatcher {

    private MonfIpgPnMatcher() {
    }

    /**
     * Индекс пунктов ИП по коду САК.
     */
    public static Map<String, List<IpgPn>> indexByCode(List<IpgPn> points) {
        Map<String, List<IpgPn>> map = new HashMap<>();
        for (IpgPn pn : points) {
            String code = pn.cstAgPnCode();
            if (code == null || code.isBlank()) {
                continue;
            }
            map.computeIfAbsent(code.trim(), key -> new ArrayList<>()).add(pn);
        }
        return map;
    }

    /**
     * Результат матча одной строки.
     */
    public record Match(IpgPn pn, String mode) {
    }

    /**
     * Матч без схемы (legacy): 1) код+SmTtl; 2) единственный пункт с кодом.
     *
     * @return матч или null (unmatched / ambiguous — причина в {@code problems})
     */
    public static Match match(
            String code,
            BigDecimal limYear,
            Map<String, List<IpgPn>> byCode,
            String rowLabel,
            List<String> problems) {
        return match(code, null, limYear, byCode, rowLabel, problems);
    }

    /**
     * Матч: при схеме — только {@code ipgpSh==schemeKey}; иначе legacy.
     *
     * <ol>
     *   <li>код+схема+SmTtl</li>
     *   <li>единственный пункт с кодом (и схемой, если задана)</li>
     * </ol>
     *
     * @param schemeKey {@code ipgsKey} окна Monf или {@code null}
     * @return матч или null
     */
    public static Match match(
            String code,
            Integer schemeKey,
            BigDecimal limYear,
            Map<String, List<IpgPn>> byCode,
            String rowLabel,
            List<String> problems) {
        BigDecimal lim = FemsqMoney.roundMln(limYear);
        List<IpgPn> all = byCode.getOrDefault(code == null ? "" : code.trim(), List.of());
        List<IpgPn> candidates = filterByScheme(all, schemeKey);
        String schemeTag = schemeKey == null ? "" : " sh=" + schemeKey;

        List<IpgPn> byLim = new ArrayList<>();
        for (IpgPn pn : candidates) {
            if (moneyEquals(lim, pn.ipgpSmTtl())) {
                byLim.add(pn);
            }
        }
        if (byLim.size() == 1) {
            return new Match(byLim.get(0), schemeKey == null ? "код+SmTtl" : "код+схема+SmTtl");
        }
        if (byLim.isEmpty() && candidates.size() == 1) {
            return new Match(candidates.get(0), schemeKey == null ? "код(unique)" : "код+схема(unique)");
        }
        if (byLim.size() > 1) {
            problems.add(rowLabel + schemeTag + " lim=" + plain(lim) + ": " + byLim.size()
                    + " пунктов по SmTtl");
            return null;
        }
        if (candidates.isEmpty()) {
            if (schemeKey != null && !all.isEmpty()) {
                problems.add(rowLabel + schemeTag + " lim=" + plain(lim)
                        + ": нет ipgPn схемы (есть " + all.size() + " на других sh)");
            } else {
                problems.add(rowLabel + schemeTag + " lim=" + plain(lim) + ": нет ipgPn с кодом");
            }
            return null;
        }
        problems.add(rowLabel + schemeTag + " lim=" + plain(lim) + ": " + candidates.size()
                + " пунктов по коду, SmTtl не совпал");
        return null;
    }

    private static List<IpgPn> filterByScheme(List<IpgPn> all, Integer schemeKey) {
        if (schemeKey == null) {
            return all;
        }
        List<IpgPn> filtered = new ArrayList<>();
        for (IpgPn pn : all) {
            if (pn.ipgpSh() == schemeKey) {
                filtered.add(pn);
            }
        }
        return filtered;
    }

    private static boolean moneyEquals(BigDecimal a, BigDecimal b) {
        BigDecimal left = FemsqMoney.roundMln(a);
        BigDecimal right = FemsqMoney.roundMln(b);
        if (left == null && right == null) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return left.compareTo(right) == 0;
    }

    private static String plain(BigDecimal value) {
        return value == null ? "—" : value.toPlainString();
    }
}
