package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.model.IpgPn;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Селекторы корзин 2 и 4 ProgPrep (C2 §6.6.9.13.1 / four-baskets).
 *
 * <p>Корзина 2: вид A — {@code ipgPn} без привязки staging (код ∈ ROOT-носителей);
 * вид B — носитель ROOT без пункта в ИП. Корзина 4 — PENDING / COST_FILTERED / SKIP /
 * доноры G′ / прочий мусор вне 1–3.
 */
public final class MonfPassportBaskets {

    public static final String VIEW_A = "A";
    public static final String VIEW_B = "B";

    public static final String STATUS_NO_BIND = "нет привязки";
    public static final String STATUS_DELTA = "δ≠0";
    public static final String STATUS_OK = "ок к accept";
    public static final String STATUS_NO_IPG = "нет пункта в ИП";

    private MonfPassportBaskets() {
    }

    /**
     * Кандидат ROOT-носитель для привязки к ipgPn.
     */
    public record StagingRef(
            int rowKey,
            int excelRow,
            int shKey,
            String name,
            BigDecimal limYear,
            Integer ogKey,
            String label) {
    }

    /**
     * Строка очереди паспортов (корзина 2).
     */
    public record Basket2Row(
            String rowKey,
            String view,
            String code,
            Integer ipgpKey,
            String ipgPnLabel,
            BigDecimal smTtl,
            Integer stagingRowKey,
            Integer stagingExcelRow,
            Integer stagingShKey,
            String stagingLabel,
            BigDecimal limExcel,
            BigDecimal delta,
            int candidatesCount,
            List<StagingRef> candidates,
            String status,
            /** Ключ {@code ipgSh} (АД/ИД). */
            Integer schemeKey,
            String schemeName) {
    }

    /**
     * Строка аудита «прочего» (корзина 4).
     */
    public record Basket4Row(
            String rowKey,
            int excelRow,
            int shKey,
            String role,
            String code,
            String name,
            BigDecimal limYear,
            Integer stcKey,
            String hint,
            Integer schemeKey,
            String schemeName) {
    }

    /**
     * Итог селекторов.
     */
    public record Result(
            int monfKey,
            int ipgKey,
            List<Basket2Row> basket2,
            List<Basket4Row> basket4) {
        public int basket2Count() {
            return basket2.size();
        }

        public int basket4Count() {
            return basket4.size();
        }
    }

    /**
     * Строит корзины 2 и 4 по staging после ProgPrep и пунктам ИП.
     */
    public static Result build(
            int monfKey,
            int ipgKey,
            List<ImpIpgLoadMonfRow> rows,
            List<IpgPn> points) {
        return build(monfKey, ipgKey, rows, points, Map.of(), Map.of());
    }

    /**
     * @param monfShToScheme monfShKey → {@code ipgSh} key
     * @param schemeNames    {@code ipgSh} key → имя (для фильтра АД/ИД)
     */
    public static Result build(
            int monfKey,
            int ipgKey,
            List<ImpIpgLoadMonfRow> rows,
            List<IpgPn> points,
            Map<Integer, Integer> monfShToScheme,
            Map<Integer, String> schemeNames) {
        Objects.requireNonNull(rows, "rows");
        Objects.requireNonNull(points, "points");
        Objects.requireNonNull(monfShToScheme, "monfShToScheme");
        Objects.requireNonNull(schemeNames, "schemeNames");

        List<ImpIpgLoadMonfRow> carriers = new ArrayList<>();
        Set<Integer> boundIpgKeys = new HashSet<>();
        Set<String> rootCodes = new HashSet<>();
        for (ImpIpgLoadMonfRow row : rows) {
            if (!isCarrierRoot(row)) {
                continue;
            }
            carriers.add(row);
            String code = trimCode(row.iilmrCode());
            if (code != null) {
                rootCodes.add(code);
            }
            if (row.iilmrIpgPn() != null) {
                boundIpgKeys.add(row.iilmrIpgPn());
            }
        }

        Map<String, List<IpgPn>> pnsByCode = MonfIpgPnMatcher.indexByCode(points);
        Set<String> ipgCodes = new HashSet<>(pnsByCode.keySet());

        Map<String, List<ImpIpgLoadMonfRow>> unboundByCode = new LinkedHashMap<>();
        for (ImpIpgLoadMonfRow row : carriers) {
            if (row.iilmrIpgPn() != null) {
                continue;
            }
            String code = trimCode(row.iilmrCode());
            if (code == null) {
                continue;
            }
            unboundByCode.computeIfAbsent(code, ignored -> new ArrayList<>()).add(row);
        }

        List<Basket2Row> basket2 = new ArrayList<>();

        // Вид A: ipgPn в скоупе кодов ROOT, ещё не привязан
        List<IpgPn> unboundPns = new ArrayList<>();
        for (IpgPn pn : points) {
            String code = trimCode(pn.cstAgPnCode());
            if (code == null || !rootCodes.contains(code)) {
                continue;
            }
            if (boundIpgKeys.contains(pn.ipgpKey())) {
                continue;
            }
            unboundPns.add(pn);
        }
        unboundPns.sort(Comparator
                .comparing((IpgPn p) -> nullToEmpty(trimCode(p.cstAgPnCode())))
                .thenComparingInt(IpgPn::ipgpKey));

        for (IpgPn pn : unboundPns) {
            String code = trimCode(pn.cstAgPnCode());
            List<ImpIpgLoadMonfRow> candRows =
                    unboundByCode.getOrDefault(code, List.of());
            List<StagingRef> candidates = new ArrayList<>(candRows.size());
            for (ImpIpgLoadMonfRow row : candRows) {
                candidates.add(toRef(row));
            }
            candidates.sort(Comparator.comparingInt(StagingRef::excelRow));

            StagingRef suggested = null;
            if (candidates.size() == 1) {
                suggested = candidates.get(0);
            }

            BigDecimal sm = FemsqMoney.roundMln(pn.ipgpSmTtl());
            BigDecimal lim = suggested == null ? null : FemsqMoney.roundMln(suggested.limYear());
            BigDecimal delta = (suggested == null || sm == null || lim == null)
                    ? null
                    : lim.subtract(sm);
            String status;
            if (suggested == null) {
                status = STATUS_NO_BIND;
            } else if (delta != null && delta.compareTo(BigDecimal.ZERO) != 0) {
                status = STATUS_DELTA;
            } else {
                status = STATUS_OK;
            }

            Integer schemeKey = pn.ipgpSh();
            String schemeName = pn.ipgpShName() != null && !pn.ipgpShName().isBlank()
                    ? pn.ipgpShName().trim()
                    : schemeNames.get(schemeKey);
            basket2.add(new Basket2Row(
                    "A:" + pn.ipgpKey(),
                    VIEW_A,
                    code,
                    pn.ipgpKey(),
                    labelIpg(pn),
                    sm,
                    suggested == null ? null : suggested.rowKey(),
                    suggested == null ? null : suggested.excelRow(),
                    suggested == null ? null : suggested.shKey(),
                    suggested == null ? null : suggested.label(),
                    lim,
                    delta,
                    candidates.size(),
                    List.copyOf(candidates),
                    status,
                    schemeKey,
                    schemeName));
        }

        // Вид B: носитель с кодом без пунктов в ИП
        List<ImpIpgLoadMonfRow> noIpgCarriers = new ArrayList<>();
        for (ImpIpgLoadMonfRow row : carriers) {
            if (row.iilmrIpgPn() != null) {
                continue;
            }
            String code = trimCode(row.iilmrCode());
            if (code == null) {
                continue;
            }
            if (ipgCodes.contains(code)) {
                continue;
            }
            noIpgCarriers.add(row);
        }
        noIpgCarriers.sort(Comparator.comparingInt(ImpIpgLoadMonfRow::iilmrExcelRow));
        for (ImpIpgLoadMonfRow row : noIpgCarriers) {
            StagingRef self = toRef(row);
            Integer schemeKey = monfShToScheme.get(row.iilmrSh());
            basket2.add(new Basket2Row(
                    "B:" + row.iilmrKey(),
                    VIEW_B,
                    trimCode(row.iilmrCode()),
                    null,
                    null,
                    null,
                    row.iilmrKey(),
                    row.iilmrExcelRow(),
                    row.iilmrSh(),
                    self.label(),
                    FemsqMoney.roundMln(row.iilmrLimYear()),
                    null,
                    0,
                    List.of(),
                    STATUS_NO_IPG,
                    schemeKey,
                    schemeKey == null ? null : schemeNames.get(schemeKey)));
        }

        List<Basket4Row> basket4 = new ArrayList<>();
        for (ImpIpgLoadMonfRow row : rows) {
            String hint = basket4Hint(row);
            if (hint == null) {
                continue;
            }
            Integer schemeKey = monfShToScheme.get(row.iilmrSh());
            basket4.add(new Basket4Row(
                    "4:" + row.iilmrKey(),
                    row.iilmrExcelRow(),
                    row.iilmrSh(),
                    row.iilmrRole(),
                    trimCode(row.iilmrCode()),
                    row.iilmrName(),
                    FemsqMoney.roundMln(row.iilmrLimYear()),
                    row.iilmrStcKey(),
                    hint,
                    schemeKey,
                    schemeKey == null ? null : schemeNames.get(schemeKey)));
        }
        basket4.sort(Comparator.comparingInt(Basket4Row::excelRow));

        return new Result(monfKey, ipgKey, List.copyOf(basket2), List.copyOf(basket4));
    }

    /**
     * ROOT-носитель после G′: роль ROOT, не донор, не cost.
     */
    private static boolean isCarrierRoot(ImpIpgLoadMonfRow row) {
        return "ROOT".equals(row.iilmrRole())
                && row.iilmrMergedInto() == null
                && row.iilmrStcKey() == null;
    }

    /**
     * @return подсказка корзины 4 или {@code null}, если строка не в 4
     */
    private static String basket4Hint(ImpIpgLoadMonfRow row) {
        if (row.iilmrMergedInto() != null) {
            return "G′ donor → " + row.iilmrMergedInto();
        }
        String role = row.iilmrRole();
        if ("ROOT".equals(role)) {
            if (row.iilmrStcKey() != null) {
                return "ROOT с stcKey";
            }
            // носители (с/без ipgPn) и вид B — не корзина 4
            return null;
        }
        if ("COST".equals(role)) {
            return null; // корзина 3
        }
        if ("COST_FILTERED".equals(role)) {
            return row.iilmrStcKey() == null ? "имя неоднозначно" : "вне фильтра stCost";
        }
        if ("PENDING".equals(role)) {
            return "не распознано";
        }
        if ("SKIP".equals(role)) {
            return "skip parse";
        }
        if ("DETAIL".equals(role)) {
            return "DETAIL (не write)";
        }
        if (role == null || role.isBlank()) {
            return "без роли";
        }
        return "роль " + role;
    }

    private static StagingRef toRef(ImpIpgLoadMonfRow row) {
        String name = row.iilmrName();
        String label = "r" + row.iilmrExcelRow()
                + " · sh" + row.iilmrSh()
                + (name == null || name.isBlank() ? "" : " · " + name.trim());
        return new StagingRef(
                row.iilmrKey(),
                row.iilmrExcelRow(),
                row.iilmrSh(),
                name,
                FemsqMoney.roundMln(row.iilmrLimYear()),
                row.iilmrOgKey(),
                label);
    }

    private static String labelIpg(IpgPn pn) {
        String code = trimCode(pn.cstAgPnCode());
        String nm = pn.cstAgPnCstName();
        StringBuilder sb = new StringBuilder();
        sb.append(pn.ipgpKey());
        if (code != null) {
            sb.append(' ').append(code);
        }
        if (nm != null && !nm.isBlank()) {
            sb.append(" · ").append(nm.trim());
        }
        return sb.toString();
    }

    private static String trimCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return code.trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
