package com.femsq.web.api.graphql;

import com.femsq.database.model.IpgLdMStcPart;
import com.femsq.database.service.IpgLdMStcPartService;
import com.femsq.web.api.dto.IpgLdMStcPartDto;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL CRUD {@code ipgLdMStcPart} / состав PartP (C2 §6.13.3 · master–detail).
 */
@Controller
public class IpgLdMStcPartGraphqlController {

    private static final Logger log = Logger.getLogger(IpgLdMStcPartGraphqlController.class.getName());

    private final IpgLdMStcPartService partService;

    /**
     * @param partService сервис профилей PART
     */
    public IpgLdMStcPartGraphqlController(IpgLdMStcPartService partService) {
        this.partService = partService;
    }

    /**
     * Все профили PART.
     */
    @QueryMapping
    public List<IpgLdMStcPartDto> ipgLdMStcParts() {
        return partService.listAll().stream().map(this::toDto).collect(Collectors.toList());
    }

    /**
     * По ключу.
     */
    @QueryMapping
    public IpgLdMStcPartDto ipgLdMStcPart(@Argument("id") int id) {
        return partService.get(id).map(this::toDto).orElse(null);
    }

    /**
     * Создать профиль (шапка; состав опционален).
     */
    @MutationMapping
    public IpgLdMStcPartDto createIpgLdMStcPart(@Argument("input") CreateIpgLdMStcPartInput input) {
        log.info(() -> "createIpgLdMStcPart name=" + input.name());
        return toDto(partService.create(input.name(), input.note(), input.stcKeys()));
    }

    /**
     * Обновить шапку профиля.
     */
    @MutationMapping
    public IpgLdMStcPartDto updateIpgLdMStcPart(
            @Argument("id") int id,
            @Argument("input") UpdateIpgLdMStcPartInput input) {
        return toDto(partService.updateHeader(id, input.name(), input.note()));
    }

    /**
     * Добавить stcKey в состав.
     */
    @MutationMapping
    public IpgLdMStcPartDto addIpgLdMStcPartMember(
            @Argument("partId") int partId,
            @Argument("stcKey") int stcKey) {
        log.info(() -> "addIpgLdMStcPartMember part=" + partId + " stc=" + stcKey);
        return toDto(partService.addMember(partId, stcKey));
    }

    /**
     * Убрать stcKey из состава.
     */
    @MutationMapping
    public IpgLdMStcPartDto removeIpgLdMStcPartMember(
            @Argument("partId") int partId,
            @Argument("stcKey") int stcKey) {
        log.info(() -> "removeIpgLdMStcPartMember part=" + partId + " stc=" + stcKey);
        return toDto(partService.removeMember(partId, stcKey));
    }

    /**
     * Удалить профиль.
     */
    @MutationMapping
    public Boolean deleteIpgLdMStcPart(@Argument("id") int id) {
        return partService.delete(id);
    }

    private IpgLdMStcPartDto toDto(IpgLdMStcPart row) {
        return new IpgLdMStcPartDto(
                row.ildspKey(),
                row.ildspNm(),
                row.ildspNote(),
                row.ildspCreated() != null ? row.ildspCreated().toString() : null,
                row.stcKeys() == null ? List.of() : row.stcKeys());
    }

    /**
     * Ввод создания шапки.
     */
    public record CreateIpgLdMStcPartInput(String name, String note, List<Integer> stcKeys) {
    }

    /**
     * Ввод обновления шапки.
     */
    public record UpdateIpgLdMStcPartInput(String name, String note) {
    }
}
