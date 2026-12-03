package com.femsq.web.api.graphql;

import com.femsq.database.model.IpgLdMOgAlias;
import com.femsq.database.service.IpgLdMOgAliasService;
import com.femsq.web.api.dto.IpgLdMOgAliasDto;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL CRUD {@code ipgLdMOgAlias} (C2 §6.9.3).
 */
@Controller
public class IpgLdMOgAliasGraphqlController {

    private static final Logger log = Logger.getLogger(IpgLdMOgAliasGraphqlController.class.getName());

    private final IpgLdMOgAliasService aliasService;

    /**
     * @param aliasService сервис алиасов
     */
    public IpgLdMOgAliasGraphqlController(IpgLdMOgAliasService aliasService) {
        this.aliasService = aliasService;
    }

    /**
     * Алиасы зоны агента.
     */
    @QueryMapping
    public List<IpgLdMOgAliasDto> ipgLdMOgAliases(@Argument("agKey") int agKey) {
        return aliasService.listByAg(agKey).stream().map(this::toDto).collect(Collectors.toList());
    }

    /**
     * По ключу.
     */
    @QueryMapping
    public IpgLdMOgAliasDto ipgLdMOgAlias(@Argument("id") int id) {
        return aliasService.get(id).map(this::toDto).orElse(null);
    }

    /**
     * Создать алиас.
     */
    @MutationMapping
    public IpgLdMOgAliasDto createIpgLdMOgAlias(@Argument("input") CreateIpgLdMOgAliasInput input) {
        log.info(() -> "createIpgLdMOgAlias ag=" + input.agKey() + " alias=" + input.alias());
        return toDto(aliasService.create(input.agKey(), input.alias(), input.ogKey(), input.note()));
    }

    /**
     * Обновить алиас.
     */
    @MutationMapping
    public IpgLdMOgAliasDto updateIpgLdMOgAlias(
            @Argument("id") int id,
            @Argument("input") UpdateIpgLdMOgAliasInput input) {
        return toDto(aliasService.update(id, input.alias(), input.ogKey(), input.note()));
    }

    /**
     * Удалить алиас.
     */
    @MutationMapping
    public Boolean deleteIpgLdMOgAlias(@Argument("id") int id) {
        return aliasService.delete(id);
    }

    private IpgLdMOgAliasDto toDto(IpgLdMOgAlias row) {
        return new IpgLdMOgAliasDto(
                row.ildaKey(),
                row.ildaAg(),
                row.ildaAlias(),
                row.ildaOg(),
                row.ildaNote(),
                row.ildaCreated() != null ? row.ildaCreated().toString() : null);
    }

    /**
     * Ввод создания.
     */
    public record CreateIpgLdMOgAliasInput(int agKey, String alias, int ogKey, String note) {
    }

    /**
     * Ввод обновления.
     */
    public record UpdateIpgLdMOgAliasInput(String alias, int ogKey, String note) {
    }
}
