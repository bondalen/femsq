package com.femsq.web.ipg.excel;

import com.femsq.database.exception.DaoException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Ворота: фильтр статей не шире состава агрегации файла (C2 §6.10.9.3.2.6).
 */
public final class MonfAggFilterGate {

    private MonfAggFilterGate() {
    }

    /**
     * Ключи фильтра, которых нет в агрегации. Голый ALL не проверяется.
     *
     * @param filter      профиль сессии
     * @param composition ключи, опознанные по именам окон AGG без фильтра
     */
    public static List<Integer> extraKeys(MonfStcFilterProfile filter, Set<Integer> composition) {
        List<Integer> extra = new ArrayList<>();
        if (filter == null || filter.mode() == MonfStcFilterProfile.Mode.ALL || filter.loadAll()) {
            return extra;
        }
        Set<Integer> have = composition == null ? Set.of() : composition;
        Set<Integer> need = new LinkedHashSet<>(filter.effectivePartWhitelist());
        for (Integer key : need) {
            if (key == null || key == MonfStcFilterProfile.ROOT_STC) {
                continue;
            }
            if (!have.contains(key)) {
                extra.add(key);
            }
        }
        extra.sort(Integer::compareTo);
        return extra;
    }

    /**
     * Ошибка, если фильтр шире агрегации. Распознание и Prep не выполняются.
     */
    public static void requireWithin(MonfStcFilterProfile filter, Set<Integer> composition) {
        List<Integer> extra = extraKeys(filter, composition);
        if (extra.isEmpty()) {
            return;
        }
        throw new DaoException(
                "Фильтр шире агрегации файла: ключи " + extra
                        + ". Сначала окна агрегации, затем фильтр из этих статей, затем распознание");
    }
}
