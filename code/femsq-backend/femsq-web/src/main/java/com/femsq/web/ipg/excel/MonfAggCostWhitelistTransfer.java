package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * B2: перенос whitelist имён/ключей с AggRow на строки строек Row (C2 §6.6.9.6).
 *
 * <p>Штамп COST только по whitelist (имена AggRow + синонимы пула для тех же ключей).
 * Полный cost-пул <strong>не</strong> открывается. ROOT/SKIP не трогаем.
 */
public final class MonfAggCostWhitelistTransfer {

    private MonfAggCostWhitelistTransfer() {
    }

    /**
     * Итог B2.
     *
     * @param rows          Row после переноса
     * @param stampedCount  число новых COST-штампов
     * @param whitelistSize число ключей whitelist
     * @param logLines      краткий лог
     */
    public record Result(
            List<ImpIpgLoadMonfRow> rows,
            int stampedCount,
            int whitelistSize,
            List<String> logLines) {
    }

    /**
     * Перенос.
     *
     * @param input              staging Row (cost уже сброшен после B1)
     * @param whitelistKeys      stcKey из AggRow OK
     * @param whitelistNameToKey имя → stcKey (AggRow + пул по ключам)
     */
    public static Result transfer(
            List<ImpIpgLoadMonfRow> input,
            Set<Integer> whitelistKeys,
            Map<String, Integer> whitelistNameToKey) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(whitelistKeys, "whitelistKeys");
        Objects.requireNonNull(whitelistNameToKey, "whitelistNameToKey");

        int stamped = 0;
        List<ImpIpgLoadMonfRow> out = new ArrayList<>(input.size());
        for (ImpIpgLoadMonfRow row : input) {
            String role = row.iilmrRole();
            if ("ROOT".equals(role) || "SKIP".equals(role)) {
                // ROOT с cost-именем demote'ит MonfCostNamedRoleFix до B2
                out.add(row);
                continue;
            }
            String name = row.iilmrName();
            if (name == null || name.isBlank()) {
                out.add(row);
                continue;
            }
            String norm = MonfCostNamedRoleFix.normalizeName(name);
            Integer key = whitelistNameToKey.get(norm);
            if (key == null) {
                key = whitelistNameToKey.get(name.trim());
            }
            if (key == null || !whitelistKeys.contains(key)) {
                out.add(row);
                continue;
            }
            stamped++;
            out.add(withCost(row, key));
        }

        List<String> log = List.of(
                "B2 ∪ пунктов=" + whitelistKeys.size()
                        + " · имён=" + whitelistNameToKey.size()
                        + " · COST=" + stamped);

        return new Result(List.copyOf(out), stamped, whitelistKeys.size(), log);
    }

    /**
     * Собрать map имя→ключ: stamped AggRow + все имена пула для whitelist-ключей.
     */
    public static Map<String, Integer> buildNameMap(
            Map<String, Integer> stampedAggNames,
            Map<String, Integer> costPoolNameToKey,
            Set<Integer> whitelistKeys) {
        Objects.requireNonNull(stampedAggNames, "stampedAggNames");
        Objects.requireNonNull(costPoolNameToKey, "costPoolNameToKey");
        Objects.requireNonNull(whitelistKeys, "whitelistKeys");
        Map<String, Integer> out = new HashMap<>();
        for (Map.Entry<String, Integer> e : stampedAggNames.entrySet()) {
            if (e.getKey() == null || e.getKey().isBlank()) {
                continue;
            }
            out.putIfAbsent(MonfCostNamedRoleFix.normalizeName(e.getKey()), e.getValue());
        }
        for (Map.Entry<String, Integer> e : costPoolNameToKey.entrySet()) {
            if (whitelistKeys.contains(e.getValue()) && e.getKey() != null && !e.getKey().isBlank()) {
                out.putIfAbsent(MonfCostNamedRoleFix.normalizeName(e.getKey()), e.getValue());
            }
        }
        return Map.copyOf(out);
    }

    private static ImpIpgLoadMonfRow withCost(ImpIpgLoadMonfRow row, int stcKey) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), stcKey, row.iilmrIpgPn(), row.iilmrOgKey(),
                MonfAggCostStamp.ROLE_COST, row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }
}
