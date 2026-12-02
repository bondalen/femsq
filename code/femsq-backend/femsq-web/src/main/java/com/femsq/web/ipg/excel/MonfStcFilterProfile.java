package com.femsq.web.ipg.excel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Профиль фильтра PART stCost на сессии Monf (C2 §6.9.1.4).
 *
 * <p>Сериализация в {@code iilmStcFilter}: {@code ALL} · {@code TRIPLET} ·
 * {@code CUSTOM:195,172,187}.
 */
public final class MonfStcFilterProfile {

    public static final String PRESET_ALL = "ALL";
    public static final String PRESET_TRIPLET = "TRIPLET";
    public static final String PRESET_CUSTOM = "CUSTOM";

    /** Канон тройки PART (без 212). */
    public static final Set<Integer> TRIPLET_KEYS = Set.of(195, 172, 187);

    public enum Mode {
        ALL,
        TRIPLET,
        CUSTOM
    }

    private final Mode mode;
    private final Set<Integer> customKeys;

    private MonfStcFilterProfile(Mode mode, Set<Integer> customKeys) {
        this.mode = Objects.requireNonNull(mode, "mode");
        this.customKeys = customKeys == null ? Set.of() : Set.copyOf(customKeys);
    }

    public Mode mode() {
        return mode;
    }

    public Set<Integer> customKeys() {
        return customKeys;
    }

    /** null / blank / ALL → полная загрузка. */
    public static MonfStcFilterProfile all() {
        return new MonfStcFilterProfile(Mode.ALL, Set.of());
    }

    public static MonfStcFilterProfile triplet() {
        return new MonfStcFilterProfile(Mode.TRIPLET, Set.of());
    }

    public static MonfStcFilterProfile custom(Set<Integer> keys) {
        return new MonfStcFilterProfile(Mode.CUSTOM, keys == null ? Set.of() : keys);
    }

    /**
     * Разбор строки БД / UI.
     */
    public static MonfStcFilterProfile parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return all();
        }
        String trimmed = raw.trim();
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (PRESET_ALL.equals(upper)) {
            return all();
        }
        if (PRESET_TRIPLET.equals(upper)) {
            return triplet();
        }
        if (upper.startsWith(PRESET_CUSTOM + ":")) {
            String body = trimmed.substring(PRESET_CUSTOM.length() + 1).trim();
            Set<Integer> keys = new LinkedHashSet<>();
            if (!body.isEmpty()) {
                for (String part : body.split(",")) {
                    String p = part.trim();
                    if (p.isEmpty()) {
                        continue;
                    }
                    keys.add(Integer.parseInt(p));
                }
            }
            return custom(keys);
        }
        if (PRESET_CUSTOM.equals(upper)) {
            return custom(Set.of());
        }
        throw new IllegalArgumentException("Неизвестный iilmStcFilter: " + raw);
    }

    /**
     * Сериализация для БД.
     */
    public String serialize() {
        return switch (mode) {
            case ALL -> PRESET_ALL;
            case TRIPLET -> PRESET_TRIPLET;
            case CUSTOM -> {
                if (customKeys.isEmpty()) {
                    yield PRESET_CUSTOM + ":";
                }
                // Стабильный порядок для round-trip / сравнения строк в БД.
                List<Integer> sorted = new ArrayList<>(customKeys);
                Collections.sort(sorted);
                StringBuilder sb = new StringBuilder(PRESET_CUSTOM).append(':');
                boolean first = true;
                for (Integer key : sorted) {
                    if (!first) {
                        sb.append(',');
                    }
                    sb.append(key);
                    first = false;
                }
                yield sb.toString();
            }
        };
    }

    /**
     * Оставляет ли PART-строку с данным {@code stcKey} (212 всегда «корень», не сюда).
     */
    public boolean allowsPart(int stcKey) {
        if (stcKey == 212) {
            return false;
        }
        return switch (mode) {
            case ALL -> true;
            case TRIPLET -> TRIPLET_KEYS.contains(stcKey);
            case CUSTOM -> customKeys.contains(stcKey);
        };
    }

    public Set<Integer> effectivePartWhitelist() {
        return switch (mode) {
            case ALL -> Collections.emptySet(); // пусто = нет ограничения
            case TRIPLET -> TRIPLET_KEYS;
            case CUSTOM -> customKeys;
        };
    }
}
