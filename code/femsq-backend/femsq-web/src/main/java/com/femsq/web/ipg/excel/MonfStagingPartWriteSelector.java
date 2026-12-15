package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Отбор COST-строк к MERGE LmMn@stcKey (C2 §6.9.1.7).
 *
 * <p>Кандидаты: role COST + stcKey + ipgPn + не blockHard. Dedupe по (ipgPn, stcKey) —
 * <strong>Σ</strong> lim/M (dual схемы). Строки с code ≠ ROOT-code того же ipgPn
 * пропускаются (чужой штамп, как 0961→0863).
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
     * Отбирает уникальные PART writers (dual → Σ; foreign code → skip).
     */
    public static Result select(List<ImpIpgLoadMonfRow> input) {
        Objects.requireNonNull(input, "input");
        int blocked = 0;
        List<ImpIpgLoadMonfRow> stamped = new ArrayList<>();
        List<String> log = new ArrayList<>();
        Map<Integer, String> rootCodeByPn = rootCodeByIpgp(input);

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
            String rootCode = rootCodeByPn.get(row.iilmrIpgPn());
            String rowCode = row.iilmrCode() == null ? "" : row.iilmrCode().trim();
            if (rootCode != null && !rootCode.isEmpty()
                    && !rowCode.isEmpty()
                    && !rootCode.equals(rowCode)) {
                log.add("PART skip foreign code row " + row.iilmrExcelRow()
                        + " code=" + rowCode
                        + " stc=" + row.iilmrStcKey()
                        + " pn=" + row.iilmrIpgPn()
                        + " rootCode=" + rootCode);
                continue;
            }
            stamped.add(row);
        }

        Map<String, ImpIpgLoadMonfRow> byKey = new LinkedHashMap<>();
        int dualFolded = 0;
        List<ImpIpgLoadMonfRow> ordered = new ArrayList<>(stamped);
        ordered.sort(Comparator
                .comparing(ImpIpgLoadMonfRow::iilmrIpgPn)
                .thenComparing(ImpIpgLoadMonfRow::iilmrStcKey)
                .thenComparingInt(ImpIpgLoadMonfRow::iilmrExcelRow));

        for (ImpIpgLoadMonfRow row : ordered) {
            String key = row.iilmrIpgPn() + ":" + row.iilmrStcKey();
            ImpIpgLoadMonfRow prev = byKey.get(key);
            if (prev == null) {
                byKey.put(key, row);
                continue;
            }
            ImpIpgLoadMonfRow keep = prev.iilmrExcelRow() <= row.iilmrExcelRow() ? prev : row;
            ImpIpgLoadMonfRow add = keep == prev ? row : prev;
            ImpIpgLoadMonfRow summed = MonfStagingRowMoney.sum(keep, add);
            byKey.put(key, summed);
            dualFolded++;
            log.add("PART sum dual pn=" + row.iilmrIpgPn()
                    + " stc=" + row.iilmrStcKey()
                    + " row " + add.iilmrExcelRow()
                    + " → keep row " + keep.iilmrExcelRow()
                    + " Σlim=" + plain(summed.iilmrLimYear()));
        }
        return new Result(
                List.copyOf(byKey.values()),
                stamped.size(),
                blocked,
                dualFolded,
                List.copyOf(log));
    }

    /**
     * ipgPn → code ROOT (min excelRow при нескольких).
     */
    private static Map<Integer, String> rootCodeByIpgp(List<ImpIpgLoadMonfRow> input) {
        Map<Integer, ImpIpgLoadMonfRow> best = new HashMap<>();
        for (ImpIpgLoadMonfRow row : input) {
            if (!"ROOT".equals(row.iilmrRole()) || row.iilmrIpgPn() == null) {
                continue;
            }
            if (row.iilmrStcKey() != null || row.iilmrMergedInto() != null || row.iilmrBlockHard()) {
                continue;
            }
            ImpIpgLoadMonfRow prev = best.get(row.iilmrIpgPn());
            if (prev == null || row.iilmrExcelRow() < prev.iilmrExcelRow()) {
                best.put(row.iilmrIpgPn(), row);
            }
        }
        Map<Integer, String> out = new HashMap<>();
        for (Map.Entry<Integer, ImpIpgLoadMonfRow> e : best.entrySet()) {
            String code = e.getValue().iilmrCode();
            if (code != null && !code.isBlank()) {
                out.put(e.getKey(), code.trim());
            }
        }
        return out;
    }

    private static String plain(BigDecimal value) {
        BigDecimal r = FemsqMoney.roundMln(value);
        return r == null ? "—" : r.toPlainString();
    }
}
