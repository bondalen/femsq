package com.femsq.web.ipg.excel;

import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_STATS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.SUCCESS;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.PROGPREP;

import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import com.femsq.database.model.ImpIpgLoadMonfAgg;
import com.femsq.database.model.ImpIpgLoadMonfSh;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * L2 «Проверка исходных данных» в «Ход» ProgPrep (C2 §6.10.6 / Gate, читаемость A3).
 *
 * <p>Без жаргона Gate/fSh/AGG/TRIPLET в summary; коды — только в скобках при нужде.
 */
public final class MonfGateHodLog {

    /** Заголовок L2 (канон §4.1). */
    public static final String TITLE = "Проверка исходных данных";

    private MonfGateHodLog() {
    }

    /**
     * Входные данные для leaf «Ход».
     *
     * @param schemes         окна схем Monf
     * @param aggWindows      окна агрегации структуры затрат
     * @param filter          профиль фильтра статей
     * @param costNameCount   имён в справочнике структуры затрат
     * @param costUniqueKeys  однозначных ключей в справочнике
     * @param stagingRows     строк staging после «Разобрать»
     * @param branchLabels    строк с подписью филиала
     * @param schemeNames     {@code ipgsKey → ipgsNm}
     */
    public record Input(
            List<ImpIpgLoadMonfSh> schemes,
            List<ImpIpgLoadMonfAgg> aggWindows,
            MonfStcFilterProfile filter,
            int costNameCount,
            int costUniqueKeys,
            int stagingRows,
            int branchLabels,
            Map<Integer, String> schemeNames) {
    }

    /**
     * Открывает L2, пишет leaf, закрывает span. Возвращает id span (уже закрыт).
     */
    public static String emit(ImpIpgLoadLogContext logCtx, Input in) {
        Objects.requireNonNull(logCtx, "logCtx");
        Objects.requireNonNull(in, "in");
        List<ImpIpgLoadMonfSh> schemes = in.schemes() == null ? List.of() : in.schemes();
        List<ImpIpgLoadMonfAgg> aggs = in.aggWindows() == null ? List.of() : in.aggWindows();
        Map<Integer, String> names = in.schemeNames() == null ? Map.of() : in.schemeNames();

        String spanId = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, TITLE);

        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "Окна схем: " + schemes.size());
        List<ImpIpgLoadMonfSh> shSorted = new ArrayList<>(schemes);
        shSorted.sort(Comparator.comparingInt(ImpIpgLoadMonfSh::iilmsNum));
        for (ImpIpgLoadMonfSh sh : shSorted) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "· " + ImpIpgLoadLogContext.esc(schemeWindowLabel(sh, names)));
        }

        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "Окна агрегации по структуре затрат: " + aggs.size());
        List<ImpIpgLoadMonfAgg> aggSorted = new ArrayList<>(aggs);
        aggSorted.sort(Comparator.comparingInt(ImpIpgLoadMonfAgg::iilmaNum));
        for (ImpIpgLoadMonfAgg agg : aggSorted) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "· " + ImpIpgLoadLogContext.esc(aggWindowLabel(agg, names)));
        }

        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "Фильтр статей структуры затрат: "
                        + ImpIpgLoadLogContext.esc(filterLabelRu(in.filter())));

        String dictLine;
        if (in.costNameCount() == in.costUniqueKeys()) {
            dictLine = "Справочник имён структуры затрат: " + in.costNameCount()
                    + " · все однозначны";
        } else {
            dictLine = "Справочник имён структуры затрат: " + in.costNameCount()
                    + " имён · однозначных ключей " + in.costUniqueKeys();
        }
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS, dictLine);

        logCtx.append(SUCCESS, PROGPREP, PROGPREP_STATS,
                "Таблица разбора: " + in.stagingRows() + " строк после «Разобрать»");
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "· подписи филиалов прочитаны: " + in.branchLabels());
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "· роли строк ещё не проставлены: стройка и статья (следующие шаги)");

        logCtx.endSpan(spanId, SUCCESS, PROGPREP, PROGPREP_END, closing(
                in.stagingRows(), schemes.size(), aggs.size()));
        return spanId;
    }

    /** Итог L2 без жаргона AGG/Gate. */
    public static String closing(int stagingRows, int schemeCount, int aggCount) {
        return "Готово · " + stagingRows + " строк · схем " + schemeCount
                + " · окна агрегации: " + aggCount;
    }

    static String filterLabelRu(MonfStcFilterProfile filter) {
        if (filter == null) {
            return "—";
        }
        return switch (filter.mode()) {
            case ALL -> "без ограничения (все статьи)";
            case TRIPLET -> "Тройка (195+172+187)";
            case CUSTOM, PART -> MonfAggBlocksLog.formatFilterLabel(filter);
        };
    }

    static String schemeWindowLabel(ImpIpgLoadMonfSh sh, Map<Integer, String> schemeNames) {
        String nm = schemeNames.get(sh.iilmsScheme());
        if (nm == null || nm.isBlank()) {
            nm = "схема #" + sh.iilmsScheme();
        }
        return nm.trim() + " · строки Excel " + sh.iilmsStart() + "–" + sh.iilmsEnd();
    }

    static String aggWindowLabel(ImpIpgLoadMonfAgg agg, Map<Integer, String> schemeNames) {
        String scope;
        if (agg.iilmaScheme() == null) {
            scope = "в целом по агенту";
        } else {
            String nm = schemeNames.get(agg.iilmaScheme());
            if (nm == null || nm.isBlank()) {
                scope = "схема #" + agg.iilmaScheme();
            } else {
                scope = nm.trim();
            }
        }
        return "№" + agg.iilmaNum() + " · " + scope
                + " · строки Excel " + agg.iilmaStart() + "–" + agg.iilmaEnd();
    }
}
