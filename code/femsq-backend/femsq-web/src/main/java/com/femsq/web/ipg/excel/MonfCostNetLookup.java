package com.femsq.web.ipg.excel;

import com.femsq.database.model.StNetworkFull;
import com.femsq.database.service.StIpgStructureService;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;
import org.springframework.stereotype.Component;

/**
 * Боевая cost-net тем же правилом, что {@code fnMasteringStIpgStCost_2606}:
 * {@code stnType=2}, приоритет имени «Стандартная», затем меньший {@code stnKey}.
 */
@Component
public class MonfCostNetLookup {

    private static final Logger log = Logger.getLogger(MonfCostNetLookup.class.getName());

    /** Имя боевой сети в lookup {@code _2606}. */
    public static final String CANON_NAME = "Стандартная";

    private final StIpgStructureService structureService;

    /**
     * @param structureService справочник {@code stNet}
     */
    public MonfCostNetLookup(StIpgStructureService structureService) {
        this.structureService = Objects.requireNonNull(structureService, "structureService");
    }

    /**
     * Текущая боевая сеть затрат.
     *
     * @return строка {@code stNet}
     */
    public StNetworkFull resolve() {
        List<StNetworkFull> nets = structureService.listCostNetworks();
        StNetworkFull hit = nets.stream()
                .filter(n -> n.stnType() != null && n.stnType() == 2)
                .min(Comparator
                        .comparing((StNetworkFull n) -> CANON_NAME.equals(n.stnName()) ? 0 : 1)
                        .thenComparing(StNetworkFull::stnKey))
                .orElse(null);
        if (hit == null) {
            throw new IllegalStateException("Нет cost-net stnType=2");
        }
        log.fine(() -> "cost-net lookup stnKey=" + hit.stnKey() + " name=" + hit.stnName());
        return hit;
    }

    /**
     * Ключ боевой cost-net.
     */
    public int resolveKey() {
        return resolve().stnKey();
    }
}
