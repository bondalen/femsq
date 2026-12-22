package com.femsq.web.api.graphql;

import com.femsq.database.exception.DaoException;
import com.femsq.database.model.IpgLdMStcPart;
import com.femsq.database.model.IpgLdMStcPartMember;
import com.femsq.database.service.IpgLdMStcPartService;
import com.femsq.web.api.dto.IpgLdMStcPartDto;
import com.femsq.web.api.dto.IpgLdMStcPartMemberDto;
import com.femsq.web.api.dto.IpgLdMStcPartValidationDto;
import com.femsq.web.ipg.excel.MonfStcFilterProfile;
import com.femsq.web.ipg.excel.MonfStcFilterValidator;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL CRUD {@code ipgLdMStcPart} / состав PartP (C2 §6.13.3 · §6.10.9.3.2c).
 */
@Controller
public class IpgLdMStcPartGraphqlController {

    private static final Logger log = Logger.getLogger(IpgLdMStcPartGraphqlController.class.getName());

    private final IpgLdMStcPartService partService;
    private final MonfStcFilterValidator filterValidator;

    /**
     * @param partService     сервис профилей PART
     * @param filterValidator проверка сетки stNet=3
     */
    public IpgLdMStcPartGraphqlController(
            IpgLdMStcPartService partService,
            MonfStcFilterValidator filterValidator) {
        this.partService = partService;
        this.filterValidator = filterValidator;
    }

    /**
     * Все профили PART.
     */
    @QueryMapping
    public List<IpgLdMStcPartDto> ipgLdMStcParts() {
        return partService.listAll().stream()
                .map(filterValidator::collapseStored)
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    /**
     * По ключу.
     */
    @QueryMapping
    public IpgLdMStcPartDto ipgLdMStcPart(@Argument("id") int id) {
        return partService.get(id).map(filterValidator::collapseStored).map(this::toDto).orElse(null);
    }

    /**
     * Проверка фильтра без записи: схлопывание cost-net и вычисленные родители.
     */
    @QueryMapping
    public IpgLdMStcPartValidationDto validateIpgLdMStcPartMembers(
            @Argument("members") List<MemberInput> members) {
        var outcome = filterValidator.collapse(toMembers(members));
        List<IpgLdMStcPartMemberDto> collapsed = outcome.members().stream()
                .map(m -> new IpgLdMStcPartMemberDto(m.stcKey(), m.role(), m.parentStc()))
                .collect(Collectors.toList());
        return new IpgLdMStcPartValidationDto(outcome.ok(), outcome.errors(), collapsed);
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
     * Сохранить дерево ролей после проверки сетки.
     */
    @MutationMapping
    public IpgLdMStcPartDto saveIpgLdMStcPartMembers(
            @Argument("partId") int partId,
            @Argument("loadAll") boolean loadAll,
            @Argument("members") List<MemberInput> members) {
        var outcome = filterValidator.collapse(toMembers(members));
        if (!outcome.ok()) {
            throw new DaoException(String.join("; ", outcome.errors()));
        }
        log.info(() -> "saveIpgLdMStcPartMembers part=" + partId + " loadAll=" + loadAll);
        return toDto(partService.saveMembers(partId, loadAll, outcome.members()));
    }

    /**
     * Удалить профиль.
     */
    @MutationMapping
    public Boolean deleteIpgLdMStcPart(@Argument("id") int id) {
        return partService.delete(id);
    }

    private IpgLdMStcPartDto toDto(IpgLdMStcPart row) {
        List<IpgLdMStcPartMemberDto> members = new ArrayList<>();
        boolean check = false;
        if (row.members() != null) {
            for (IpgLdMStcPartMember m : row.members()) {
                members.add(new IpgLdMStcPartMemberDto(m.stcKey(), m.role(), m.parentStc()));
                if (MonfStcFilterProfile.ROLE_SUM.equals(MonfStcFilterProfile.normalizeRole(m.role()))) {
                    check = true;
                }
            }
        }
        return new IpgLdMStcPartDto(
                row.ildspKey(),
                row.ildspNm(),
                row.ildspNote(),
                row.ildspCreated() != null ? row.ildspCreated().toString() : null,
                row.ildspLoadAll(),
                row.stcKeys() == null ? List.of() : row.stcKeys(),
                members,
                check);
    }

    private static List<IpgLdMStcPartMember> toMembers(List<MemberInput> members) {
        if (members == null || members.isEmpty()) {
            return List.of();
        }
        List<IpgLdMStcPartMember> rows = new ArrayList<>(members.size());
        for (MemberInput m : members) {
            if (m == null) {
                continue;
            }
            rows.add(new IpgLdMStcPartMember(
                    m.stcKey(),
                    MonfStcFilterProfile.normalizeRole(m.role()),
                    m.parentStc()));
        }
        return rows;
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

    /**
     * Ввод узла состава.
     */
    public record MemberInput(int stcKey, String role, Integer parentStc) {
    }
}
