package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgMonfCoverageRow;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Классы «нет зачёта» покрытия (§6.11 taxonomy / note 26-1216).
 *
 * <p>Коды: {@code MISS_SIBLING_PASS}, {@code MISS_ALONE}, {@code PASSPORT} (Sm null /
 * очередь паспортов; ранее SM_NULL), {@code GIP}, {@code DELTA_OTHER}; {@code null} при
 * {@code sitePass}.
 */
public final class MonfCoverageFailTaxonomy {

    public static final String MISS_SIBLING_PASS = "MISS_SIBLING_PASS";
    public static final String MISS_ALONE = "MISS_ALONE";
    /** UtPl есть, {@code ipgpSmTtl} null — passport / корзина 2 (не баг Apply). */
    public static final String PASSPORT = "PASSPORT";
    /** @deprecated синоним {@link #PASSPORT}; оставлен для старых ссылок в тестах/заметках. */
    @Deprecated
    public static final String SM_NULL = PASSPORT;
    public static final String GIP = "GIP";
    public static final String DELTA_OTHER = "DELTA_OTHER";

    private MonfCoverageFailTaxonomy() {
    }

    /**
     * Проставляет {@code failClass} / сохраняет {@code inExcel}; возвращает новый список строк.
     */
    public static List<ImpIpgMonfCoverageRow> annotate(List<ImpIpgMonfCoverageRow> rows) {
        Objects.requireNonNull(rows, "rows");
        Set<String> passCodes = new HashSet<>();
        for (ImpIpgMonfCoverageRow row : rows) {
            if (row.sitePass()) {
                passCodes.add(row.code());
            }
        }
        List<ImpIpgMonfCoverageRow> out = new ArrayList<>(rows.size());
        for (ImpIpgMonfCoverageRow row : rows) {
            String fail = classify(row, passCodes.contains(row.code()));
            out.add(row.withFailMeta(fail, row.inExcel()));
        }
        return List.copyOf(out);
    }

    /**
     * Класс fail или {@code null} при зачёте.
     */
    static String classify(ImpIpgMonfCoverageRow row, boolean hasPassSiblingCode) {
        if (row.sitePass()) {
            return null;
        }
        if (ImpIpgLoadMonfCoverageService.STATUS_MISSING.equals(row.status())) {
            return hasPassSiblingCode ? MISS_SIBLING_PASS : MISS_ALONE;
        }
        if (row.smTtl() == null) {
            return PASSPORT;
        }
        BigDecimal sm = FemsqMoney.nz(FemsqMoney.roundMln(row.smTtl())).abs();
        BigDecimal lim = FemsqMoney.nz(FemsqMoney.roundMln(row.utPlLim())).abs();
        // Sm≪lim: lim ≥ Sm+1 (и lim > Sm) — классический GIP
        if (lim.compareTo(sm.add(BigDecimal.ONE)) >= 0 && lim.compareTo(sm) > 0) {
            return GIP;
        }
        return DELTA_OTHER;
    }

    /**
     * Ключ Excel ROOT: {@code code + '\\0' + schemeKey}.
     */
    public static String excelKey(String code, int schemeKey) {
        String c = code == null ? "" : code.trim();
        return c + '\0' + schemeKey;
    }

    /**
     * Индекс pass по коду (для unit).
     */
    static Map<String, Boolean> passByCode(List<ImpIpgMonfCoverageRow> rows) {
        Map<String, Boolean> map = new HashMap<>();
        for (ImpIpgMonfCoverageRow row : rows) {
            if (row.sitePass()) {
                map.put(row.code(), true);
            }
        }
        return map;
    }
}
