package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Имена ∈ cost-пула не являются корнями стройки (Access: cost-фильтр до ROOT).
 *
 * <p>После clearCostStamp / при повторном Prep: demote ложных ROOT; вне whitelist TRIPLET —
 * {@code COST_FILTERED} (аудит), не PENDING и не D→ROOT.
 */
public final class MonfCostNamedRoleFix {

    private MonfCostNamedRoleFix() {
    }

    /**
     * Итог правки ролей.
     *
     * @param rows            строки
     * @param demotedRoots    ROOT→PENDING (имя ∈ пула)
     * @param markedFiltered  → COST_FILTERED вне whitelist
     */
    public record Result(List<ImpIpgLoadMonfRow> rows, int demotedRoots, int markedFiltered) {
    }

    /**
     * Нормализация имени для сверки с пулом (trim + lower).
     */
    public static String normalizeName(String name) {
        if (name == null) {
            return "";
        }
        return name.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * ROOT с именем ∈ cost-пула → PENDING, сброс ошибочного {@code ipgPn}.
     */
    public static Result demoteCostNamedRoots(
            List<ImpIpgLoadMonfRow> input,
            Set<String> costNamesNorm) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(costNamesNorm, "costNamesNorm");
        int demoted = 0;
        List<ImpIpgLoadMonfRow> out = new ArrayList<>(input.size());
        for (ImpIpgLoadMonfRow row : input) {
            if (!"ROOT".equals(row.iilmrRole())) {
                out.add(row);
                continue;
            }
            String norm = normalizeName(row.iilmrName());
            if (norm.isEmpty() || !costNamesNorm.contains(norm)) {
                out.add(row);
                continue;
            }
            demoted++;
            out.add(withRoleIpg(row, "PENDING", null));
        }
        return new Result(List.copyOf(out), demoted, 0);
    }

    /**
     * Имя ∈ пула, ключ ∉ whitelist, не ambiguous → {@code COST_FILTERED}+stcKey.
     * Не трогает SKIP / уже COST / COST_FILTERED.
     */
    public static Result markFilteredOutsideWhitelist(
            List<ImpIpgLoadMonfRow> input,
            Map<String, Integer> costPoolNameToKeyNorm,
            Set<Integer> whitelistKeys,
            Set<String> ambiguousNamesNorm) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(costPoolNameToKeyNorm, "costPoolNameToKeyNorm");
        Objects.requireNonNull(whitelistKeys, "whitelistKeys");
        Objects.requireNonNull(ambiguousNamesNorm, "ambiguousNamesNorm");
        int marked = 0;
        List<ImpIpgLoadMonfRow> out = new ArrayList<>(input.size());
        for (ImpIpgLoadMonfRow row : input) {
            String role = row.iilmrRole();
            if ("SKIP".equals(role)
                    || MonfAggCostStamp.ROLE_COST.equals(role)
                    || MonfCostPartBinder.ROLE_COST_FILTERED.equals(role)) {
                out.add(row);
                continue;
            }
            String norm = normalizeName(row.iilmrName());
            if (norm.isEmpty()) {
                out.add(row);
                continue;
            }
            // Неоднозначный ключ в пуле — всё равно cost-имя, не стройка (stcKey не ставим)
            if (ambiguousNamesNorm.contains(norm)) {
                marked++;
                out.add(withStcRole(row, null, MonfCostPartBinder.ROLE_COST_FILTERED));
                continue;
            }
            Integer key = costPoolNameToKeyNorm.get(norm);
            if (key == null || whitelistKeys.contains(key)) {
                out.add(row);
                continue;
            }
            marked++;
            out.add(withStcRole(row, key, MonfCostPartBinder.ROLE_COST_FILTERED));
        }
        return new Result(List.copyOf(out), 0, marked);
    }

    private static ImpIpgLoadMonfRow withRoleIpg(
            ImpIpgLoadMonfRow row, String role, Integer ipgPn) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), row.iilmrStcKey(), ipgPn, row.iilmrOgKey(),
                role, row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }

    private static ImpIpgLoadMonfRow withStcRole(
            ImpIpgLoadMonfRow row, Integer stcKey, String role) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), stcKey, row.iilmrIpgPn(), row.iilmrOgKey(),
                role, row.iilmrMergedInto(), row.iilmrBlockHard(),
                row.iilmrBlockStart(), row.iilmrBlockEnd(),
                row.iilmrNote(), row.iilmrCreated());
    }
}
