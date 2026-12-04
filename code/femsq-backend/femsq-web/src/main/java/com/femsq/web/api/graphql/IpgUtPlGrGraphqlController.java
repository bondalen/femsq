package com.femsq.web.api.graphql;

import com.femsq.database.model.IpgUtPl;
import com.femsq.database.model.IpgUtPlGr;
import com.femsq.database.model.IpgUtPlGrMember;
import com.femsq.database.service.IpgUtPlGrService;
import com.femsq.web.api.dto.IpgUtPlDto;
import com.femsq.web.api.dto.IpgUtPlGrDto;
import com.femsq.web.api.dto.IpgUtPlGrMemberDto;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL CRUD {@code ipgUtPlGr} / {@code ipgUtPlGrP} (C2 §6.13.4).
 */
@Controller
public class IpgUtPlGrGraphqlController {

    private static final Logger log = Logger.getLogger(IpgUtPlGrGraphqlController.class.getName());

    private final IpgUtPlGrService groupService;

    /**
     * @param groupService сервис групп
     */
    public IpgUtPlGrGraphqlController(IpgUtPlGrService groupService) {
        this.groupService = groupService;
    }

    /**
     * Группы ИП с составом.
     */
    @QueryMapping
    public List<IpgUtPlGrDto> ipgUtPlGrByIpg(@Argument("ipgKey") int ipgKey) {
        return groupService.listByIpg(ipgKey).stream().map(this::toDto).collect(Collectors.toList());
    }

    /**
     * Группа по ключу.
     */
    @QueryMapping
    public IpgUtPlGrDto ipgUtPlGr(@Argument("id") int id) {
        return groupService.get(id).map(this::toDto).orElse(null);
    }

    /**
     * Создать группу.
     */
    @MutationMapping
    public IpgUtPlGrDto createIpgUtPlGr(@Argument("input") CreateIpgUtPlGrInput input) {
        log.info(() -> "createIpgUtPlGr ipg=" + input.ipgKey() + " name=" + input.name());
        return toDto(groupService.create(input.ipgKey(), input.name()));
    }

    /**
     * Переименовать группу.
     */
    @MutationMapping
    public IpgUtPlGrDto updateIpgUtPlGr(
            @Argument("id") int id,
            @Argument("input") UpdateIpgUtPlGrInput input) {
        return toDto(groupService.rename(id, input.name()));
    }

    /**
     * Удалить группу.
     */
    @MutationMapping
    public Boolean deleteIpgUtPlGr(@Argument("id") int id) {
        return groupService.delete(id);
    }

    /**
     * Добавить план в группу.
     */
    @MutationMapping
    public IpgUtPlGrMemberDto addIpgUtPlGrMember(
            @Argument("groupKey") int groupKey,
            @Argument("plKey") int plKey) {
        return toMemberDto(groupService.addMember(groupKey, plKey));
    }

    /**
     * Убрать план из группы.
     */
    @MutationMapping
    public Boolean removeIpgUtPlGrMember(@Argument("id") int id) {
        return groupService.removeMember(id);
    }

    private IpgUtPlGrDto toDto(IpgUtPlGr row) {
        List<IpgUtPlGrMemberDto> members = row.members() == null
                ? List.of()
                : row.members().stream().map(this::toMemberDto).collect(Collectors.toList());
        return new IpgUtPlGrDto(row.iuplgKey(), row.iuplgIpg(), row.iuplgNm(), members);
    }

    private IpgUtPlGrMemberDto toMemberDto(IpgUtPlGrMember row) {
        return new IpgUtPlGrMemberDto(
                row.iuplgpKey(),
                row.iuplgpGr(),
                row.iuplgpPl(),
                row.plan() == null ? null : toPlanDto(row.plan()));
    }

    private static IpgUtPlDto toPlanDto(IpgUtPl plan) {
        return new IpgUtPlDto(
                plan.iuplKey(),
                plan.iuplNm(),
                plan.iuplDate(),
                plan.iuplAg(),
                plan.iuplIpg(),
                plan.ogaCode(),
                plan.agNm());
    }

    /**
     * Ввод создания группы.
     */
    public record CreateIpgUtPlGrInput(int ipgKey, String name) {
    }

    /**
     * Ввод переименования.
     */
    public record UpdateIpgUtPlGrInput(String name) {
    }
}
