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
 * {@code stcKey}. При нескольких строках на один {@code ipgPn} — <strong>Σ</strong>
 * limYear/M/Q (как Sm); носитель = min excelRow; свёртка в лог.
 * После §6.11.7 dual ИД/АД получают разные {@code ipgPn} — Σ по схемам не срабатывает.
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
     * Отбирает уникальные по {@code ipgPn} строки для записи (dual → Σ).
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
        int dualFolded = 0;
        List<ImpIpgLoadMonfRow> ordered = new ArrayList<>(stamped);
        ordered.sort(Comparator
                .comparing(ImpIpgLoadMonfRow::iilmrIpgPn)
                .thenComparingInt(ImpIpgLoadMonfRow::iilmrExcelRow));

        for (ImpIpgLoadMonfRow row : ordered) {
            Integer pn = row.iilmrIpgPn();
            ImpIpgLoadMonfRow prev = byPn.get(pn);
            if (prev == null) {
                byPn.put(pn, row);
                continue;
            }
            ImpIpgLoadMonfRow keep = prev.iilmrExcelRow() <= row.iilmrExcelRow() ? prev : row;
            ImpIpgLoadMonfRow add = keep == prev ? row : prev;
            ImpIpgLoadMonfRow summed = MonfStagingRowMoney.sum(keep, add);
            byPn.put(pn, summed);
            dualFolded++;
            log.add("MERGE sum dual pn=" + pn
                    + " row " + add.iilmrExcelRow() + " " + add.iilmrCode()
                    + " lim=" + plain(add.iilmrLimYear())
                    + " + keep row " + keep.iilmrExcelRow()
                    + " → Σlim=" + plain(summed.iilmrLimYear()));
        }
        return new Result(
                List.copyOf(byPn.values()),
                stamped.size(),
                blocked,
                mergedSkip,
                dualFolded,
                List.copyOf(log));
    }

    private static String plain(BigDecimal value) {
        BigDecimal r = FemsqMoney.roundMln(value);
        return r == null ? "—" : r.toPlainString();
    }
}
