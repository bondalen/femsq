package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.util.AggAxisKind;
import com.femsq.database.util.AggYearMonthsResult;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * ProgPrep: roundMln + ось T на staging ROOT с пунктом ИП (C2 §6.6.6 / ADR 012).
 *
 * <p>Год не подменяется суммой месяцев: иначе пропадёт соответствие с пунктом ИП.
 * Q правит декабрь. A / A-hard / нет месяцев — строка блокируется к записи.
 * MVP: без PART C (195/172/187) на MonfRow. Q пересчитываются из месяцев после T.
 */
public final class MonfStagingMoneyNormalizer {

    private MonfStagingMoneyNormalizer() {
    }

    /**
     * Итог шага H.
     *
     * @param fixed    только Q (год не менялся, декабрь поправлен)
     * @param quantum  класс Q
     * @param author   класс A: год сохранён, запись закрыта
     * @param ok       без δ
     */
    public record Result(
            List<ImpIpgLoadMonfRow> rows,
            int processed,
            int fixed,
            int blocked,
            int struct,
            int quantum,
            int author,
            int ok,
            List<String> logLines) {
    }

    /**
     * Нормализует кандидатов write: ROOT с {@code ipgPn}, без {@code mergedInto}.
     */
    public static Result normalize(List<ImpIpgLoadMonfRow> input) {
        Objects.requireNonNull(input, "input");
        List<ImpIpgLoadMonfRow> out = new ArrayList<>(input.size());
        int processed = 0;
        int fixed = 0;
        int blocked = 0;
        int struct = 0;
        int quantum = 0;
        int author = 0;
        int ok = 0;
        List<String> logLines = new ArrayList<>();

        for (ImpIpgLoadMonfRow row : input) {
            if (!isWriteCandidate(row)) {
                out.add(roundAll(row, row.iilmrBlockHard()));
                continue;
            }
            processed++;
            BigDecimal[] months = monthsOf(row);
            AggYearMonthsResult axisT = MonfLdMAxisT.reconcileKeepYear(row.iilmrLimYear(), months);
            boolean blockHard = row.iilmrBlockHard()
                    || axisT.kind() == AggAxisKind.BLOCK
                    || axisT.kind() == AggAxisKind.AUTHOR_FIX
                    || axisT.kind() == AggAxisKind.STRUCT;
            BigDecimal[] quarters = deriveQuarters(axisT.months(), hadQuarters(row));
            ImpIpgLoadMonfRow normalized = withMoney(
                    row,
                    axisT.limYear(),
                    quarters,
                    axisT.months(),
                    blockHard);
            out.add(normalized);
            switch (axisT.kind()) {
                case QUANTUM_FIX -> {
                    fixed++;
                    quantum++;
                    logLines.add(detailLine(
                            row, axisT, "округление копейки, лимит года оставлен как в файле"));
                }
                case AUTHOR_FIX -> {
                    author++;
                    logLines.add(detailLine(
                            row,
                            axisT,
                            "год совпал с пунктом ИП, сумма месяцев другая; сумма года оставлена как в файле, в запись не пойдёт"));
                }
                case BLOCK -> {
                    blocked++;
                    logLines.add(detailLine(
                            row, axisT, "большое расхождение года и месяцев; в запись не пойдёт"));
                }
                case STRUCT -> {
                    struct++;
                    logLines.add((row.iilmrCode() == null ? "" : row.iilmrCode())
                            + " · строка Excel " + row.iilmrExcelRow()
                            + " · нет помесячной разбивки; в запись не пойдёт");
                }
                case OK -> ok++;
            }
        }
        return new Result(
                List.copyOf(out),
                processed,
                fixed,
                blocked,
                struct,
                quantum,
                author,
                ok,
                List.copyOf(logLines));
    }

    private static boolean isWriteCandidate(ImpIpgLoadMonfRow row) {
        return "ROOT".equals(row.iilmrRole())
                && row.iilmrIpgPn() != null
                && row.iilmrMergedInto() == null
                && row.iilmrStcKey() == null;
    }

    private static boolean hadQuarters(ImpIpgLoadMonfRow row) {
        return isNonZero(row.iilmrQ1())
                || isNonZero(row.iilmrQ2())
                || isNonZero(row.iilmrQ3())
                || isNonZero(row.iilmrQ4());
    }

    private static BigDecimal[] deriveQuarters(BigDecimal[] months, boolean keep) {
        BigDecimal[] q = new BigDecimal[4];
        if (!keep) {
            return q;
        }
        for (int i = 0; i < 4; i++) {
            BigDecimal sum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
            for (int m = 0; m < 3; m++) {
                sum = sum.add(FemsqMoney.nz(months[i * 3 + m]));
            }
            q[i] = sum.compareTo(BigDecimal.ZERO) == 0 ? null : FemsqMoney.roundMln(sum);
        }
        return q;
    }

    private static BigDecimal[] monthsOf(ImpIpgLoadMonfRow row) {
        return new BigDecimal[] {
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12()
        };
    }

    private static ImpIpgLoadMonfRow roundAll(ImpIpgLoadMonfRow row, boolean blockHard) {
        return withMoney(
                row,
                FemsqMoney.roundMln(row.iilmrLimYear()),
                new BigDecimal[] {
                        FemsqMoney.roundMln(row.iilmrQ1()),
                        FemsqMoney.roundMln(row.iilmrQ2()),
                        FemsqMoney.roundMln(row.iilmrQ3()),
                        FemsqMoney.roundMln(row.iilmrQ4())
                },
                new BigDecimal[] {
                        FemsqMoney.roundMln(row.iilmrM01()),
                        FemsqMoney.roundMln(row.iilmrM02()),
                        FemsqMoney.roundMln(row.iilmrM03()),
                        FemsqMoney.roundMln(row.iilmrM04()),
                        FemsqMoney.roundMln(row.iilmrM05()),
                        FemsqMoney.roundMln(row.iilmrM06()),
                        FemsqMoney.roundMln(row.iilmrM07()),
                        FemsqMoney.roundMln(row.iilmrM08()),
                        FemsqMoney.roundMln(row.iilmrM09()),
                        FemsqMoney.roundMln(row.iilmrM10()),
                        FemsqMoney.roundMln(row.iilmrM11()),
                        FemsqMoney.roundMln(row.iilmrM12())
                },
                blockHard);
    }

    private static ImpIpgLoadMonfRow withMoney(
            ImpIpgLoadMonfRow row,
            BigDecimal limYear,
            BigDecimal[] q,
            BigDecimal[] m,
            boolean blockHard) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(),
                row.iilmrMonf(),
                row.iilmrSh(),
                row.iilmrExcelRow(),
                row.iilmrCode(),
                row.iilmrName(),
                limYear,
                q[0], q[1], q[2], q[3],
                m[0], m[1], m[2], m[3], m[4], m[5],
                m[6], m[7], m[8], m[9], m[10], m[11],
                row.iilmrCstAgPn(),
                row.iilmrStcKey(),
                row.iilmrIpgPn(),
                row.iilmrOgKey(),
                row.iilmrRole(),
                row.iilmrMergedInto(),
                blockHard,
                row.iilmrBlockStart(),
                row.iilmrBlockEnd(),
                row.iilmrNote(),
                row.iilmrCreated());
    }

    private static boolean isNonZero(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) != 0;
    }

    private static String detailLine(
            ImpIpgLoadMonfRow row, AggYearMonthsResult axisT, String reason) {
        BigDecimal monthSum = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        if (axisT.months() != null) {
            for (BigDecimal month : axisT.months()) {
                monthSum = monthSum.add(FemsqMoney.nz(month));
            }
        }
        String code = row.iilmrCode() == null || row.iilmrCode().isBlank()
                ? "без кода"
                : row.iilmrCode().trim();
        return code
                + " · строка Excel " + row.iilmrExcelRow()
                + " · год  " + MonfCdHodLog.formatMlnLog(row.iilmrLimYear())
                + " · сумма месяцев  " + MonfCdHodLog.formatMlnLog(monthSum)
                + " · разница  " + MonfCdHodLog.formatMlnLog(axisT.deltaBefore())
                + " · " + reason;
    }
}
