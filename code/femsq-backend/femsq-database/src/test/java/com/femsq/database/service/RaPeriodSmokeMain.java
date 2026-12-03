package com.femsq.database.service;

import com.femsq.database.config.ConfigurationFileManager;
import com.femsq.database.config.ConfigurationValidator;
import com.femsq.database.config.DatabaseConfigurationService;
import com.femsq.database.connection.ConnectionFactory;
import com.femsq.database.dao.JdbcRaPeriodDao;
import com.femsq.database.exception.DaoException;
import com.femsq.database.model.RaPeriod;
import com.femsq.database.model.RaPeriodSender;
import java.util.List;

/**
 * Приёмка §7.5: lookup label, senders list, create/update, delete-block, cleanup.
 *
 * <p>Запуск из {@code femsq-database}: {@code mvn -q exec:java
 * -Dexec.mainClass=com.femsq.database.service.RaPeriodSmokeMain
 * -Dexec.classpathScope=test}
 */
public final class RaPeriodSmokeMain {

    /** Период с известными отправителями на noM6. */
    private static final int SENDERS_PERIOD = 125;

    /** Период со ссылками ra (delete должен отказать). */
    private static final int REFS_PERIOD = 230;

    /** Год/месяц для временной строки smoke. */
    private static final int SMOKE_Y = 28;
    private static final int SMOKE_M = 12;
    private static final String SMOKE_P = "SMOKE-7.5";

    private RaPeriodSmokeMain() {
    }

    public static void main(String[] args) throws Exception {
        DatabaseConfigurationService config =
                new DatabaseConfigurationService(new ConfigurationFileManager(), new ConfigurationValidator());
        try (ConnectionFactory connections = new ConnectionFactory(config)) {
            JdbcRaPeriodDao dao = new JdbcRaPeriodDao(connections, config);
            RaPeriodService service = new DefaultRaPeriodService(dao);

            cleanupLeftover(service);

            List<RaPeriod> list = service.list();
            System.out.println("raPeriods=" + list.size());
            if (list.isEmpty()) {
                throw new IllegalStateException("Ожидались периоды на noM6");
            }
            RaPeriod sample = list.get(0);
            if (sample.label() == null || !sample.label().contains(",")) {
                throw new IllegalStateException("Enriched label пуст: key=" + sample.key());
            }
            System.out.println("sample label=" + sample.label());

            List<RaPeriodSender> senders = service.senders(SENDERS_PERIOD);
            System.out.println("senders(period=" + SENDERS_PERIOD + ")=" + senders.size());
            if (senders.size() < 1) {
                throw new IllegalStateException("Ожидались отправители у периода " + SENDERS_PERIOD);
            }
            System.out.println(
                    "first sender ogKey="
                            + senders.get(0).ogKey()
                            + " ra="
                            + senders.get(0).raCount()
                            + " rc="
                            + senders.get(0).rcCount());

            int raRefs = dao.countRaByPeriod(REFS_PERIOD);
            int rcRefs = dao.countRaChangeByPeriod(REFS_PERIOD);
            if (raRefs + rcRefs == 0) {
                throw new IllegalStateException("Период " + REFS_PERIOD + " без ссылок — смените константу");
            }
            boolean blocked = false;
            try {
                service.delete(REFS_PERIOD);
            } catch (DaoException ex) {
                blocked = ex.getMessage() != null && ex.getMessage().contains("ra=");
            }
            if (!blocked) {
                throw new IllegalStateException("delete-block не сработал на key=" + REFS_PERIOD);
            }
            System.out.println(
                    "delete-block ok on key=" + REFS_PERIOD + " (ra=" + raRefs + ", rc=" + rcRefs + ")");

            RaPeriod created = service.create(SMOKE_Y, SMOKE_M, SMOKE_P);
            System.out.println("created key=" + created.key() + " label=" + created.label()
                    + " date=" + created.rapDatePeriod());
            if (created.label() == null || !created.label().contains(SMOKE_P)) {
                throw new IllegalStateException("Lookup label без SMOKE_P: " + created.label());
            }
            if (created.yyyy() == null || created.yyyy() != 2026) {
                throw new IllegalStateException("yyyy ожидался 2026, got " + created.yyyy());
            }
            if (created.rapDatePeriod() == null) {
                throw new IllegalStateException("computed rap_datePeriod null после create");
            }

            boolean dupBlocked = false;
            try {
                service.create(SMOKE_Y, SMOKE_M, SMOKE_P);
            } catch (DaoException ex) {
                dupBlocked = ex.getMessage() != null && ex.getMessage().contains("уже есть");
            }
            if (!dupBlocked) {
                throw new IllegalStateException("Дубль (y,m,p) не заблокирован");
            }
            System.out.println("duplicate-block ok");

            RaPeriod updated = service.update(created.key(), SMOKE_Y, SMOKE_M, SMOKE_P + "-u");
            if (updated.label() == null || !updated.label().contains(SMOKE_P + "-u")) {
                throw new IllegalStateException("Update label: " + updated.label());
            }
            System.out.println("updated label=" + updated.label());

            if (!service.delete(updated.key())) {
                throw new IllegalStateException("Не удалось удалить smoke-период " + updated.key());
            }
            System.out.println("cleanup delete ok; PASS");
        }
    }

    private static void cleanupLeftover(RaPeriodService service) {
        for (RaPeriod row : service.list()) {
            String p = row.p();
            if (p != null && p.startsWith(SMOKE_P)) {
                try {
                    service.delete(row.key());
                    System.out.println("leftover deleted key=" + row.key());
                } catch (DaoException ex) {
                    System.out.println("leftover skip key=" + row.key() + ": " + ex.getMessage());
                }
            }
        }
    }
}
