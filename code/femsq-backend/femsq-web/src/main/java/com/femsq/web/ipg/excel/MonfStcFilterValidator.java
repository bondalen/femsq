package com.femsq.web.ipg.excel;

import com.femsq.database.model.IpgLdMStcPart;
import com.femsq.database.model.IpgLdMStcPartMember;
import com.femsq.database.model.StIpgTreeNode;
import com.femsq.database.model.StNetworkFull;
import com.femsq.database.service.StIpgStructureService;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;
import org.springframework.stereotype.Component;

/**
 * Проверка фильтра сложения: схлопывание боевой cost-net до узлов фильтра.
 */
@Component
public class MonfStcFilterValidator {

    private static final Logger log = Logger.getLogger(MonfStcFilterValidator.class.getName());

    /** Совместимость: прежний хардкод; lookup теперь через {@link MonfCostNetLookup}. */
    public static final int COST_NET = 3;
    public static final int COST_ROOT = 214;
    public static final int TOTAL = 212;
    public static final int SMR_UZ = 215;

    private final StIpgStructureService structureService;
    private final MonfCostNetLookup costNetLookup;

    /**
     * @param structureService дерево stCost
     * @param costNetLookup    боевая cost-net как у {@code _2606}
     */
    public MonfStcFilterValidator(
            StIpgStructureService structureService,
            MonfCostNetLookup costNetLookup) {
        this.structureService = Objects.requireNonNull(structureService, "structureService");
        this.costNetLookup = Objects.requireNonNull(costNetLookup, "costNetLookup");
    }

    /**
     * Ошибки сетки; пустой список — можно сохранять.
     */
    public List<String> validate(List<IpgLdMStcPartMember> members) {
        return collapse(members).errors();
    }

    /**
     * Схлопывает состав по текущей cost-net и возвращает вычисленных родителей.
     *
     * @param members черновик оператора; {@code parentStc} игнорируется
     */
    public MonfStcFilterCollapse.Outcome collapse(List<IpgLdMStcPartMember> members) {
        MonfStcFilterCollapse.Outcome outcome = MonfStcFilterCollapse.collapse(members, loadGrid());
        if (!outcome.ok()) {
            log.info(() -> "фильтр сложения не прошёл схлопывание: " + outcome.errors());
        }
        return outcome;
    }

    /**
     * Пересчитывает родителей сохранённого фильтра. При ошибке дерева оставляет исходный состав.
     *
     * @param part профиль из БД
     */
    public IpgLdMStcPart collapseStored(IpgLdMStcPart part) {
        Objects.requireNonNull(part, "part");
        List<IpgLdMStcPartMember> src = part.members() == null ? List.of() : part.members();
        if (src.isEmpty()) {
            return part;
        }
        MonfStcFilterCollapse.Outcome outcome = collapse(src);
        if (!outcome.ok()) {
            log.warning(() -> "сохранённый фильтр #" + part.ildspKey()
                    + " не схлопнулся: " + outcome.errors());
            return part;
        }
        return new IpgLdMStcPart(
                part.ildspKey(),
                part.ildspNm(),
                part.ildspNote(),
                part.ildspCreated(),
                part.ildspLoadAll(),
                part.stcKeys(),
                outcome.members());
    }

    private MonfStcFilterCollapse.Grid loadGrid() {
        StNetworkFull net = costNetLookup.resolve();
        List<StIpgTreeNode> tree = structureService.getTree(net.stnKey(), net.stnRoot());
        return MonfStcFilterCollapse.gridFromTree(tree, TOTAL);
    }
}
