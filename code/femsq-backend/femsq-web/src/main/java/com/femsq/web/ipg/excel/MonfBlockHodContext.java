package com.femsq.web.ipg.excel;

import java.util.List;
import java.util.Map;

/**
 * Контекст карточки I-block: пустые строки Excel, подписи схем, имена статей
 * (C2 §6.10.9.3.2.8).
 *
 * @param skipped       строки cost с нулевым годом ∈ окон схем
 * @param schemeBySh    {@code iilmrSh} → подпись схемы
 * @param catalogNames  {@code stcKey} → каноническое/файловое имя
 */
public record MonfBlockHodContext(
        List<MonfSkippedCostRow> skipped,
        Map<Integer, String> schemeBySh,
        Map<Integer, String> catalogNames) {

    /** Пустой контекст для unit без чтения Excel. */
    public static MonfBlockHodContext empty() {
        return new MonfBlockHodContext(List.of(), Map.of(), Map.of());
    }

    /**
     * Нормализует nullable-поля.
     */
    public MonfBlockHodContext {
        skipped = skipped == null ? List.of() : List.copyOf(skipped);
        schemeBySh = schemeBySh == null ? Map.of() : Map.copyOf(schemeBySh);
        catalogNames = catalogNames == null ? Map.of() : Map.copyOf(catalogNames);
    }
}
