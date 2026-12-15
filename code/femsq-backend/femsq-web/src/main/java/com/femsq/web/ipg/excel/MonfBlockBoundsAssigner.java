package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Заполняет {@code blockStart}/{@code blockEnd} у ROOT (C2 §6.9.1.2 · §6.6.9.13.0.2).
 *
 * <p>Как Access: End = next.ROOT.Start−1 либо max excelRow в выборке (конец «хвоста» блока).
 * {@code ipgPn} <strong>не</strong> требуется — границы до I-passport (D).
 */
public final class MonfBlockBoundsAssigner {

    private MonfBlockBoundsAssigner() {
    }

    /**
     * Итог: обновлённые строки (ROOT с интервалами; прочие без изменений порядка).
     */
    public record Result(List<ImpIpgLoadMonfRow> rows, int rootCount) {
    }

    /**
     * Назначает интервалы всем корням блока ({@link MonfBlockClassify#isBlockRoot}),
     * сортировка по excelRow.
     */
    public static Result assign(List<ImpIpgLoadMonfRow> input) {
        Objects.requireNonNull(input, "input");
        List<ImpIpgLoadMonfRow> roots = new ArrayList<>();
        for (ImpIpgLoadMonfRow row : input) {
            if (MonfBlockClassify.isBlockRoot(row)) {
                roots.add(row);
            }
        }
        roots.sort(Comparator.comparingInt(ImpIpgLoadMonfRow::iilmrExcelRow));

        int maxExcel = 0;
        for (ImpIpgLoadMonfRow row : input) {
            maxExcel = Math.max(maxExcel, row.iilmrExcelRow());
        }

        List<ImpIpgLoadMonfRow> withBounds = new ArrayList<>(roots.size());
        for (int i = 0; i < roots.size(); i++) {
            ImpIpgLoadMonfRow root = roots.get(i);
            int start = root.iilmrExcelRow();
            int end = (i + 1 < roots.size())
                    ? roots.get(i + 1).iilmrExcelRow() - 1
                    : Math.max(start, maxExcel);
            if (end < start) {
                end = start;
            }
            withBounds.add(withBlock(root, start, end));
        }

        List<ImpIpgLoadMonfRow> out = new ArrayList<>(input.size());
        for (ImpIpgLoadMonfRow row : input) {
            ImpIpgLoadMonfRow replacement = null;
            for (ImpIpgLoadMonfRow b : withBounds) {
                if (b.iilmrKey() == row.iilmrKey()) {
                    replacement = b;
                    break;
                }
            }
            out.add(replacement != null ? replacement : row);
        }
        return new Result(List.copyOf(out), withBounds.size());
    }

    private static ImpIpgLoadMonfRow withBlock(ImpIpgLoadMonfRow row, int start, int end) {
        return new ImpIpgLoadMonfRow(
                row.iilmrKey(), row.iilmrMonf(), row.iilmrSh(), row.iilmrExcelRow(),
                row.iilmrCode(), row.iilmrName(), row.iilmrLimYear(),
                row.iilmrQ1(), row.iilmrQ2(), row.iilmrQ3(), row.iilmrQ4(),
                row.iilmrM01(), row.iilmrM02(), row.iilmrM03(), row.iilmrM04(),
                row.iilmrM05(), row.iilmrM06(), row.iilmrM07(), row.iilmrM08(),
                row.iilmrM09(), row.iilmrM10(), row.iilmrM11(), row.iilmrM12(),
                row.iilmrCstAgPn(), row.iilmrStcKey(), row.iilmrIpgPn(), row.iilmrOgKey(),
                row.iilmrRole(), row.iilmrMergedInto(), row.iilmrBlockHard(),
                start, end,
                row.iilmrNote(), row.iilmrCreated());
    }
}
