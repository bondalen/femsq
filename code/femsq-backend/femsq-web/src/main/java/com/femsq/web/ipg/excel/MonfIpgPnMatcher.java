package com.femsq.web.ipg.excel;

import com.femsq.database.model.IpgPn;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Сопоставление Monf-строки с {@code ipgPn} (код+SmTtl / unique-code).
 *
 * <p>Общий блок для Apply (§6.6) и ProgPrep D (§6.6.4).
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
     * Матч: 1) код+SmTtl; 2) единственный пункт с кодом.
     *
     * @return матч или null (unmatched / ambiguous — причина в {@code problems})
     */
    public static Match match(
            String code,
            BigDecimal limYear,
            Map<String, List<IpgPn>> byCode,
            String rowLabel,
            List<String> problems) {
        BigDecimal lim = FemsqMoney.roundMln(limYear);
        List<IpgPn> candidates = byCode.getOrDefault(code == null ? "" : code.trim(), List.of());
        List<IpgPn> byLim = new ArrayList<>();
        for (IpgPn pn : candidates) {
            if (moneyEquals(lim, pn.ipgpSmTtl())) {
                byLim.add(pn);
            }
        }
        if (byLim.size() == 1) {
            return new Match(byLim.get(0), "код+SmTtl");
        }
        if (byLim.isEmpty() && candidates.size() == 1) {
            return new Match(candidates.get(0), "код(unique)");
        }
        if (byLim.size() > 1) {
            problems.add(rowLabel + " lim=" + plain(lim) + ": " + byLim.size() + " пунктов по SmTtl");
            return null;
        }
        if (candidates.isEmpty()) {
            problems.add(rowLabel + " lim=" + plain(lim) + ": нет ipgPn с кодом");
            return null;
        }
        problems.add(rowLabel + " lim=" + plain(lim) + ": " + candidates.size()
                + " пунктов по коду, SmTtl не совпал");
        return null;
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
