package com.femsq.web.ipg.excel;

import com.femsq.database.model.ImpIpgLoadMonfRow;
import java.util.Objects;

/**
 * Классификация корня блока и рёбер агрегации без {@code ipgPn} (C2 §6.6.9.13.0.2).
 *
 * <p>Границы блока и filter-mark PART опираются на роль ROOT / COST + {@code stcKey},
 * не на паспорт. Ось C по дереву stCost — в WBS {@code 6.6.9.13.0.3}.
 */
public final class MonfBlockClassify {

    private MonfBlockClassify() {
    }

    /**
     * Корень блока для bounds / I-block / G′ 2a: не донор, без обязательного {@code ipgPn}.
     *
     * <p>До D роль стройки ещё {@code PENDING} (Parse → B/E); {@code ROOT} ставит только
     * I-passport (D). Bounds → PART → I-block → G′ идут <strong>до</strong> D, поэтому
     * корень = {@code ROOT} <em>или</em> {@code PENDING}. COST / SKIP / прочее — не корень.
     */
    public static boolean isBlockRoot(ImpIpgLoadMonfRow row) {
        Objects.requireNonNull(row, "row");
        if (row.iilmrMergedInto() != null) {
            return false;
        }
        String role = row.iilmrRole();
        return "ROOT".equals(role) || "PENDING".equals(role);
    }

    /**
     * Кандидат PART (COST / уже отфильтрованный).
     */
    public static boolean isPartCandidate(ImpIpgLoadMonfRow row) {
        Objects.requireNonNull(row, "row");
        String role = row.iilmrRole();
        return MonfCostPartBinder.ROLE_COST.equals(role)
                || MonfCostPartBinder.ROLE_COST_FILTERED.equals(role);
    }

    /**
     * Классификация ребра parent←дети при текущем фильтре.
     *
     * <p>Пока нет справочного признака partition/inclusive и полного комплекта детей в модели —
     * mode ALL → {@link MonfBlockAggEdge#CHECKABLE}; CUSTOM → {@link MonfBlockAggEdge#SKIP_FILTER}
     * (не ложный A-hard на неполном filter). Inclusive по имени Excel — запрещён.
     *
     * @param profile фильтр stCost сессии
     * @param parentStcKey родитель (null = ROOT@212); пока не используется в эвристиках
     * @param childStcKeys видимые дети ∈ filter∩блок (может быть пусто)
     */
    public static MonfBlockAggEdge classifyEdge(
            MonfStcFilterProfile profile,
            Integer parentStcKey,
            Iterable<Integer> childStcKeys) {
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(childStcKeys, "childStcKeys");
        if (profile.mode() == MonfStcFilterProfile.Mode.ALL) {
            return MonfBlockAggEdge.CHECKABLE;
        }
        // CUSTOM: без канона «полный комплект детей» не считаем ребро checkable
        return MonfBlockAggEdge.SKIP_FILTER;
    }
}
