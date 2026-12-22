package com.femsq.web.ipg.excel;

import com.femsq.database.exception.DaoException;
import com.femsq.database.model.IpgLdMStcPart;
import com.femsq.database.service.IpgLdMStcPartService;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * Разворачивает {@code iilmStcFilter}: {@code PART:&lt;id&gt;} читает роли профиля из БД
 * и схлопывает родителей по боевой cost-net.
 */
@Component
public class MonfStcFilterResolver {

    private final IpgLdMStcPartService partService;
    private final MonfStcFilterValidator filterValidator;

    /**
     * @param partService     профили PART
     * @param filterValidator схлопывание сетки
     */
    public MonfStcFilterResolver(
            IpgLdMStcPartService partService,
            MonfStcFilterValidator filterValidator) {
        this.partService = Objects.requireNonNull(partService, "partService");
        this.filterValidator = Objects.requireNonNull(filterValidator, "filterValidator");
    }

    /**
     * Разбор + загрузка ролей. {@code PART:id} без профиля — ошибка сессии.
     */
    public MonfStcFilterProfile resolve(String raw) {
        MonfStcFilterProfile parsed = MonfStcFilterProfile.parse(raw);
        if (parsed.mode() != MonfStcFilterProfile.Mode.PART) {
            return parsed;
        }
        int id = parsed.partId();
        IpgLdMStcPart part = partService.get(id)
                .orElseThrow(() -> new DaoException("Фильтр PART не найден: " + id));
        return MonfStcFilterProfile.fromPart(filterValidator.collapseStored(part));
    }
}
