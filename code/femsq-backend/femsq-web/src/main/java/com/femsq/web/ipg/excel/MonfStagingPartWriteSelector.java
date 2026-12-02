package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Отбор COST-строк к MERGE LmMn@stcKey (C2 §6.9.1.7).
 *
 * <p>Кандидаты: role COST + stcKey + ipgPn + не blockHard. Dedupe по (ipgPn, stcKey) —
 * max limYear, tie min excelRow.
 */
public final class MonfStagingPartWriteSelector {

    private MonfStagingPartWriteSelector() {
    }

    /**
     * Итог отбора PART.
     */
    public record Result(
            List<ImpIpgLoadMonfRow> writers,
            int candidateCount,
            int blockedCount,
            int duplicateSkipCount,
            List<String> logLines) {
    }

    /**
     * Отбирает уникальные PART writers.
     */
    public static Result select(List<ImpIpgLoadMonfRow> input) {
        Objects.requireNonNull(input, "input");
        int blocked = 0;
        List<ImpIpgLoadMonfRow> stamped = new ArrayList<>();
        List<String> log = new ArrayList<>();

        for (ImpIpgLoadMonfRow row : input) {
            if (!MonfCostPartBinder.ROLE_COST.equals(row.iilmrRole())) {
                continue;
            }
            if (row.iilmrStcKey() == null || row.iilmrIpgPn() == null) {
                continue;
            }
            if (row.iilmrBlockHard()) {
                blocked++;
                log.add("PART skip blockHard row " + row.iilmrExcelRow()
                        + " stc=" + row.iilmrStcKey() + " pn=" + row.iilmrIpgPn());
                continue;
            }
            stamped.add(row);
        }

        Map<String, ImpIpgLoadMonfRow> byKey = new LinkedHashMap<>();
        int dupSkip = 0;
        List<ImpIpgLoadMonfRow> ordered = new ArrayList<>(stamped);
        ordered.sort(Comparator
                .comparing(ImpIpgLoadMonfRow::iilmrIpgPn)
                .thenComparing(ImpIpgLoadMonfRow::iilmrStcKey)
                .thenComparing(MonfStagingPartWriteSelector::limDesc)
                .thenComparingInt(ImpIpgLoadMonfRow::iilmrExcelRow));

        for (ImpIpgLoadMonfRow row : ordered) {
            String key = row.iilmrIpgPn() + ":" + row.iilmrStcKey();
            ImpIpgLoadMonfRow prev = byKey.putIfAbsent(key, row);
            if (prev != null) {
                dupSkip++;
                log.add("PART skip dup pn=" + row.iilmrIpgPn()
                        + " stc=" + row.iilmrStcKey()
                        + " row " + row.iilmrExcelRow()
                        + " → keep row " + prev.iilmrExcelRow());
            }
        }
        return new Result(
                List.copyOf(byKey.values()),
                stamped.size(),
                blocked,
                dupSkip,
                List.copyOf(log));
    }

    private static BigDecimal limDesc(ImpIpgLoadMonfRow row) {
        BigDecimal lim = FemsqMoney.roundMln(row.iilmrLimYear());
        return lim == null ? BigDecimal.ZERO : lim.negate();
    }
}
