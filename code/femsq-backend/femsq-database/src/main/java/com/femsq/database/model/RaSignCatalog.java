package com.femsq.database.model;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable lookup Excel «Признак» → домен / роль ветки type=5.
 * <p>
 * Строится из {@link RaSignMap} или {@link #defaults()} (канон до появления строк в БД).
 * </p>
 */
public final class RaSignCatalog {

    /** Роль признака в сверке. */
    public enum Kind {
        /** Собственно отчёт → {@code ags.ra}. */
        RA,
        /** Изменение → {@code ags.ra_change}. */
        RC
    }

    /**
     * Запись каталога.
     *
     * @param excel  Excel «Признак»
     * @param domain {@code ra_type} или {@code null} для RC
     * @param kind   RA/RC
     * @param note   комментарий
     */
    public record Entry(String excel, String domain, Kind kind, String note) {
    }

    private final Map<String, Entry> byExcel;

    private RaSignCatalog(Map<String, Entry> byExcel) {
        this.byExcel = Collections.unmodifiableMap(byExcel);
    }

    /**
     * Канонические три признака (как seed {@code ags.ra_sign_map}).
     *
     * @return каталог по умолчанию
     */
    public static RaSignCatalog defaults() {
        Map<String, Entry> map = new LinkedHashMap<>();
        put(map, "ОА", "ОА", Kind.RA, "Капитальный отчёт агента");
        put(map, "ОА прочие", "ОА, прочие", Kind.RA,
                "Некапитальный ОА; Excel без запятой → домен с запятой");
        put(map, "ОА изм", null, Kind.RC, "Изменение к базе");
        return new RaSignCatalog(map);
    }

    /**
     * Каталог из строк БД. Пустой список → {@link #defaults()}.
     *
     * @param rows строки {@code ra_sign_map}
     * @return каталог
     */
    public static RaSignCatalog fromRows(List<RaSignMap> rows) {
        if (rows == null || rows.isEmpty()) {
            return defaults();
        }
        Map<String, Entry> map = new LinkedHashMap<>();
        for (RaSignMap row : rows) {
            if (row == null) {
                continue;
            }
            String excel = trimToNull(row.rsmExcel());
            if (excel == null) {
                continue;
            }
            Kind kind = parseKind(row.rsmKind());
            if (kind == null) {
                continue;
            }
            String domain = trimToNull(row.rsmDomain());
            put(map, excel, domain, kind, trimToNull(row.rsmNote()));
        }
        if (map.isEmpty()) {
            return defaults();
        }
        return new RaSignCatalog(map);
    }

    /**
     * @return все записи
     */
    public Collection<Entry> entries() {
        return byExcel.values();
    }

    /**
     * @param excel Excel-признак
     * @return запись или {@code null}
     */
    public Entry get(String excel) {
        String key = trimToNull(excel);
        if (key == null) {
            return null;
        }
        return byExcel.get(key);
    }

    /**
     * Признак известен справочнику.
     *
     * @param excel Excel-признак
     * @return true, если есть запись
     */
    public boolean isKnown(String excel) {
        return get(excel) != null;
    }

    /**
     * Ветка собственно RA.
     *
     * @param excel Excel-признак
     * @return true при kind=RA
     */
    public boolean isRa(String excel) {
        Entry entry = get(excel);
        return entry != null && entry.kind() == Kind.RA;
    }

    /**
     * Ветка изменений RC.
     *
     * @param excel Excel-признак
     * @return true при kind=RC
     */
    public boolean isRc(String excel) {
        Entry entry = get(excel);
        return entry != null && entry.kind() == Kind.RC;
    }

    /**
     * Доменный {@code ra_type} для сравнения/записи. Неизвестный знак возвращается как есть
     * (поведение прежнего {@code mapToDomainRaType}).
     *
     * @param excel Excel-признак
     * @return домен или исходный знак
     */
    public String toDomain(String excel) {
        String key = trimToNull(excel);
        if (key == null) {
            return null;
        }
        Entry entry = byExcel.get(key);
        if (entry == null) {
            return key;
        }
        if (entry.kind() == Kind.RA) {
            return entry.domain() != null ? entry.domain() : key;
        }
        return key;
    }

    /**
     * RA-признак, чей домен равен {@code domainRaType}.
     *
     * @param excel         Excel-признак
     * @param domainRaType  целевой {@code ra_type}
     * @return true при совпадении
     */
    public boolean isRaForDomain(String excel, String domainRaType) {
        if (!isRa(excel) || domainRaType == null) {
            return false;
        }
        return Objects.equals(toDomain(excel), domainRaType);
    }

    private static void put(Map<String, Entry> map, String excel, String domain, Kind kind, String note) {
        map.put(excel, new Entry(excel, domain, kind, note));
    }

    private static Kind parseKind(String raw) {
        String kind = trimToNull(raw);
        if (kind == null) {
            return null;
        }
        String upper = kind.toUpperCase(Locale.ROOT);
        if ("RA".equals(upper)) {
            return Kind.RA;
        }
        if ("RC".equals(upper)) {
            return Kind.RC;
        }
        return null;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
