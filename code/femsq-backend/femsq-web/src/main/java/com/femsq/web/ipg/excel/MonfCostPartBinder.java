package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Привязка COST → ROOT-блок + фильтр профиля (C2 §6.9.1.5 · §6.6.9.13.0.2).
 *
 * <p>COST с {@code stcKey} внутри {@code [blockStart, blockEnd]}: роль COST или
 * {@code COST_FILTERED}. {@code ipgPn} родителя копируется <strong>если уже есть</strong>
 * (после D); до паспорта filter-mark работает без {@code ipgPn}.
 */
public final class MonfCostPartBinder {

    public static final String ROLE_COST = "COST";
    public static final String ROLE_COST_FILTERED = "COST_FILTERED";

    private MonfCostPartBinder() {
    }

    /**
     * Итог привязки.
     */
    public record Result(
            List<ImpIpgLoadMonfRow> rows,
            int boundCount,
            int filteredCount,
            int orphanCount,
            List<String> logLines) {
    }

    /**
     * Обрабатывает строки после назначения block bounds на ROOT.
     */
    public static Result bind(List<ImpIpgLoadMonfRow> input, MonfStcFilterProfile profile) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(profile, "profile");

        List<ImpIpgLoadMonfRow> roots = new ArrayList<>();
        for (ImpIpgLoadMonfRow row : input) {
            if (MonfBlockClassify.isBlockRoot(row)
                    && row.iilmrBlockStart() != null
                    && row.iilmrBlockEnd() != null) {
                roots.add(row);
            }
        }

        int bound = 0;
        int filtered = 0;
        int orphan = 0;
        List<String> log = new ArrayList<>();
        List<ImpIpgLoadMonfRow> out = new ArrayList<>(input.size());

        for (ImpIpgLoadMonfRow row : input) {
            if (!MonfBlockClassify.isPartCandidate(row)) {
                out.add(row);
                continue;
            }
            if (row.iilmrStcKey() == null) {
                // Уже COST_FILTERED без ключа (ambiguous cost-имя) — не поднимать в COST
                if (ROLE_COST_FILTERED.equals(row.iilmrRole())) {
                    out.add(row);
                    continue;
                }
                orphan++;
                log.add("PART orphan row " + row.iilmrExcelRow()
                        + " «" + nullToDash(row.iilmrName()) + "»: нет stcKey");
                out.add(withRoleIpg(row, ROLE_COST, null));
                continue;
            }
            ImpIpgLoadMonfRow parent = findEnclosingRoot(roots, row.iilmrExcelRow());
            if (parent == null) {
                if (ROLE_COST_FILTERED.equals(row.iilmrRole())) {
                    out.add(row);
                    continue;
                }
                orphan++;
                log.add("PART orphan row " + row.iilmrExcelRow()
                        + " stc=" + row.iilmrStcKey() + ": нет ROOT-блока");
                out.add(withRoleIpg(row, ROLE_COST, null));
                continue;
            }
            Integer parentIpg = parent.iilmrIpgPn();
            if (!profile.allowsPart(row.iilmrStcKey())) {
                filtered++;
                out.add(withRoleIpg(row, ROLE_COST_FILTERED, parentIpg));
                continue;
            }
            bound++;
            out.add(withRoleIpg(row, ROLE_COST, parentIpg));
        }
        return new Result(List.copyOf(out), bound, filtered, orphan, List.copyOf(log));
    }

    /**
     * После D: проставить {@code ipgPn} с ROOT на COST/COST_FILTERED внутри блока
     * (роли filter-mark уже расставлены до паспорта).
     */
    public static Result propagateIpgFromRoots(List<ImpIpgLoadMonfRow> input) {
        Objects.requireNonNull(input, "input");
        List<ImpIpgLoadMonfRow> roots = new ArrayList<>();
        for (ImpIpgLoadMonfRow row : input) {
            if (MonfBlockClassify.isBlockRoot(row)
                    && row.iilmrIpgPn() != null
                    && row.iilmrBlockStart() != null
                    && row.iilmrBlockEnd() != null) {
                roots.add(row);
            }
        }
        int bound = 0;
        int filtered = 0;
        int orphan = 0;
        List<ImpIpgLoadMonfRow> out = new ArrayList<>(input.size());
        for (ImpIpgLoadMonfRow row : input) {
            if (!MonfBlockClassify.isPartCandidate(row)) {
                out.add(row);
                continue;
            }
            ImpIpgLoadMonfRow parent = findEnclosingRoot(roots, row.iilmrExcelRow());
            if (parent == null || parent.iilmrIpgPn() == null) {
                out.add(row);
                continue;
            }
            Integer ipg = parent.iilmrIpgPn();
            if (Objects.equals(row.iilmrIpgPn(), ipg)) {
                out.add(row);
                continue;
            }
            if (ROLE_COST_FILTERED.equals(row.iilmrRole())) {
                filtered++;
            } else {
                bound++;
            }
            out.add(withRoleIpg(row, row.iilmrRole(), ipg));
        }
        return new Result(List.copyOf(out), bound, filtered, orphan, List.of());
    }

    private static ImpIpgLoadMonfRow findEnclosingRoot(List<ImpIpgLoadMonfRow> roots, int excelRow) {
        ImpIpgLoadMonfRow found = null;
        for (ImpIpgLoadMonfRow root : roots) {
            int start = root.iilmrBlockStart();
            int end = root.iilmrBlockEnd();
            if (excelRow >= start && excelRow <= end) {
                if (found != null) {
                    return null;
                }
                found = root;
            }
        }
        return found;
    }

    private static ImpIpgLoadMonfRow withRoleIpg(ImpIpgLoadMonfRow row, String role, Integer ipgPn) {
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

    private static String nullToDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
