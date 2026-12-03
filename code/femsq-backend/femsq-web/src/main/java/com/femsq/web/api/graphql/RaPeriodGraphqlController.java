package com.femsq.web.api.graphql;

import com.femsq.database.config.DatabaseConfigurationService.MissingConfigurationException;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.RaPeriod;
import com.femsq.database.service.RaPeriodService;
import com.femsq.web.api.dto.RaPeriodDto;
import com.femsq.web.api.dto.RaPeriodMonthLookupDto;
import com.femsq.web.api.dto.RaPeriodSenderDto;
import com.femsq.web.api.dto.RaPeriodYearLookupDto;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.server.ResponseStatusException;

/**
 * GraphQL CRUD {@code ags.ra_period} (C2 §7.2 / P2 2.1.0).
 */
@Controller
public class RaPeriodGraphqlController {

    private static final Logger log = Logger.getLogger(RaPeriodGraphqlController.class.getName());

    private final RaPeriodService raPeriodService;

    /**
     * @param raPeriodService сервис периодов
     */
    public RaPeriodGraphqlController(RaPeriodService raPeriodService) {
        this.raPeriodService = raPeriodService;
    }

    /**
     * Полный список периодов.
     */
    @QueryMapping
    public List<RaPeriodDto> raPeriods() {
        log.info("GraphQL query raPeriods");
        return raPeriodService.list().stream().map(this::toDto).collect(Collectors.toList());
    }

    /**
     * Период по ключу.
     */
    @QueryMapping
    public RaPeriodDto raPeriod(@Argument("id") int id) {
        return raPeriodService.get(id).map(this::toDto).orElse(null);
    }

    /**
     * Lookup годов для формы.
     */
    @QueryMapping
    public List<RaPeriodYearLookupDto> raPeriodYearLookups() {
        return raPeriodService.yearLookups().stream()
                .map(y -> new RaPeriodYearLookupDto(y.yKey(), y.yyyy()))
                .collect(Collectors.toList());
    }

    /**
     * Lookup месяцев для формы.
     */
    @QueryMapping
    public List<RaPeriodMonthLookupDto> raPeriodMonthLookups() {
        return raPeriodService.monthLookups().stream()
                .map(m -> new RaPeriodMonthLookupDto(m.mKey(), m.mCs()))
                .collect(Collectors.toList());
    }

    /**
     * Distinct отправители периода (read-only).
     */
    @QueryMapping
    public List<RaPeriodSenderDto> raPeriodSenders(@Argument("periodKey") int periodKey) {
        log.info(() -> "GraphQL query raPeriodSenders periodKey=" + periodKey);
        return raPeriodService.senders(periodKey).stream()
                .map(
                        s ->
                                new RaPeriodSenderDto(
                                        s.periodKey(), s.ogKey(), s.ogNm(), s.raCount(), s.rcCount()))
                .collect(Collectors.toList());
    }

    /**
     * Создать период.
     */
    @MutationMapping
    public RaPeriodDto createRaPeriod(@Argument("input") RaPeriodCreateInput input) {
        log.info(() -> "createRaPeriod y=" + input.y() + " m=" + input.m());
        return mutate(() -> toDto(raPeriodService.create(input.y(), input.m(), input.p())));
    }

    /**
     * Обновить период.
     */
    @MutationMapping
    public RaPeriodDto updateRaPeriod(
            @Argument("id") int id, @Argument("input") RaPeriodUpdateInput input) {
        log.info(() -> "updateRaPeriod id=" + id);
        return mutate(() -> toDto(raPeriodService.update(id, input.y(), input.m(), input.p())));
    }

    /**
     * Удалить период (отказ при ссылках ra/ra_change).
     */
    @MutationMapping
    public Boolean deleteRaPeriod(@Argument("id") int id) {
        log.info(() -> "deleteRaPeriod id=" + id);
        return mutate(() -> raPeriodService.delete(id));
    }

    private RaPeriodDto toDto(RaPeriod period) {
        return new RaPeriodDto(
                period.key(),
                period.y(),
                period.m(),
                period.p(),
                period.rapDatePeriod(),
                period.label(),
                period.yyyy(),
                period.mCs());
    }

    private <T> T mutate(java.util.concurrent.Callable<T> action) {
        try {
            return action.call();
        } catch (MissingConfigurationException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage(), exception);
        } catch (DaoException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage(), exception);
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, exception.getMessage(), exception);
        }
    }

    /**
     * Ввод создания периода ({@code rap_datePeriod} — computed в БД).
     */
    public record RaPeriodCreateInput(int y, int m, String p) {
    }

    /**
     * Ввод обновления периода.
     */
    public record RaPeriodUpdateInput(int y, int m, String p) {
    }
}
