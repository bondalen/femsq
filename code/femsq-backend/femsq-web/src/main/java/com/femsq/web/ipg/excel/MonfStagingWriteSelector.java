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
 * Отбор строк staging к set-based MERGE UtPlP/LmMn@212 (C2 §6.6.7).
 *
 * <p>Кандидаты: ROOT + {@code ipgPn} + без {@code mergedInto} + без {@code blockHard} + без
 * {@code stcKey}. При нескольких строках на один {@code ipgPn} (АД/ИД dual) — носитель с max
 * limYear, tie = min excelRow; остальные в лог (open Q dual).
 */
public final class MonfStagingWriteSelector {

    private MonfStagingWriteSelector() {
    }

    /**
     * Итог отбора.
     */
    public record Result(
            List<ImpIpgLoadMonfRow> writers,
            int candidateCount,
            int blockedCount,
            int mergedSkipCount,
            int duplicateSkipCount,
            List<String> logLines) {
    }

    /**
     * Отбирает уникальные по {@code ipgPn} строки для записи.
     */
    public static Result select(List<ImpIpgLoadMonfRow> input) {
        Objects.requireNonNull(input, "input");
        int blocked = 0;
        int mergedSkip = 0;
        List<ImpIpgLoadMonfRow> stamped = new ArrayList<>();
        List<String> log = new ArrayList<>();

        for (ImpIpgLoadMonfRow row : input) {
            if (!"ROOT".equals(row.iilmrRole()) || row.iilmrIpgPn() == null) {
                continue;
            }
            if (row.iilmrStcKey() != null) {
                continue;
            }
            if (row.iilmrMergedInto() != null) {
                mergedSkip++;
                continue;
            }
            if (row.iilmrBlockHard()) {
                blocked++;
                log.add("MERGE skip blockHard row " + row.iilmrExcelRow()
                        + " " + row.iilmrCode() + " pn=" + row.iilmrIpgPn());
                continue;
            }
            stamped.add(row);
        }

        Map<Integer, ImpIpgLoadMonfRow> byPn = new LinkedHashMap<>();
        int dupSkip = 0;
        List<ImpIpgLoadMonfRow> ordered = new ArrayList<>(stamped);
        ordered.sort(Comparator
                .comparing(ImpIpgLoadMonfRow::iilmrIpgPn)
                .thenComparing(MonfStagingWriteSelector::limDesc)
                .thenComparingInt(ImpIpgLoadMonfRow::iilmrExcelRow));

        for (ImpIpgLoadMonfRow row : ordered) {
            ImpIpgLoadMonfRow prev = byPn.putIfAbsent(row.iilmrIpgPn(), row);
            if (prev != null) {
                dupSkip++;
                log.add("MERGE skip dual/dup pn=" + row.iilmrIpgPn()
                        + " row " + row.iilmrExcelRow() + " " + row.iilmrCode()
                        + " lim=" + plain(row.iilmrLimYear())
                        + " → keep row " + prev.iilmrExcelRow()
                        + " lim=" + plain(prev.iilmrLimYear()));
            }
        }
        return new Result(
                List.copyOf(byPn.values()),
                stamped.size(),
                blocked,
                mergedSkip,
                dupSkip,
                List.copyOf(log));
    }

    private static BigDecimal limDesc(ImpIpgLoadMonfRow row) {
        BigDecimal lim = FemsqMoney.roundMln(row.iilmrLimYear());
        return lim == null ? BigDecimal.ZERO : lim.negate();
    }

    private static String plain(BigDecimal value) {
        return value == null ? "—" : value.toPlainString();
    }
}
