package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Суммирование денежных полей staging-строк (dual ROOT / PART на один ключ).
 *
 * <p>Канон sitePass: Sm часто = Σ блоков Excel на тот же {@code ipgPn}; last/max
 * оставлял δ Sm (051-2002384 / 2669).
 */
public final class MonfStagingRowMoney {

    private MonfStagingRowMoney() {
    }

    /**
     * Сумма limYear / Q / M; носитель метаданных — {@code keep} (обычно min excelRow).
     */
    public static ImpIpgLoadMonfRow sum(ImpIpgLoadMonfRow keep, ImpIpgLoadMonfRow add) {
        Objects.requireNonNull(keep, "keep");
        Objects.requireNonNull(add, "add");
        return new ImpIpgLoadMonfRow(
                keep.iilmrKey(),
                keep.iilmrMonf(),
                keep.iilmrSh(),
                keep.iilmrExcelRow(),
                keep.iilmrCode(),
                keep.iilmrName(),
                addMln(keep.iilmrLimYear(), add.iilmrLimYear()),
                addMln(keep.iilmrQ1(), add.iilmrQ1()),
                addMln(keep.iilmrQ2(), add.iilmrQ2()),
                addMln(keep.iilmrQ3(), add.iilmrQ3()),
                addMln(keep.iilmrQ4(), add.iilmrQ4()),
                addMln(keep.iilmrM01(), add.iilmrM01()),
                addMln(keep.iilmrM02(), add.iilmrM02()),
                addMln(keep.iilmrM03(), add.iilmrM03()),
                addMln(keep.iilmrM04(), add.iilmrM04()),
                addMln(keep.iilmrM05(), add.iilmrM05()),
                addMln(keep.iilmrM06(), add.iilmrM06()),
                addMln(keep.iilmrM07(), add.iilmrM07()),
                addMln(keep.iilmrM08(), add.iilmrM08()),
                addMln(keep.iilmrM09(), add.iilmrM09()),
                addMln(keep.iilmrM10(), add.iilmrM10()),
                addMln(keep.iilmrM11(), add.iilmrM11()),
                addMln(keep.iilmrM12(), add.iilmrM12()),
                keep.iilmrCstAgPn(),
                keep.iilmrStcKey(),
                keep.iilmrIpgPn(),
                keep.iilmrOgKey(),
                keep.iilmrRole(),
                keep.iilmrMergedInto(),
                keep.iilmrBlockHard(),
                keep.iilmrBlockStart(),
                keep.iilmrBlockEnd(),
                keep.iilmrNote(),
                keep.iilmrCreated());
    }

    static BigDecimal addMln(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) {
            return null;
        }
        return FemsqMoney.roundMln(FemsqMoney.nz(a).add(FemsqMoney.nz(b)));
    }
}
