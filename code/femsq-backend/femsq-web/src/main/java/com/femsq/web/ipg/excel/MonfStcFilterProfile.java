package com.femsq.web.ipg.excel;

import com.femsq.database.model.IpgLdMStcPart;
import com.femsq.database.model.IpgLdMStcPartMember;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Профиль фильтра PART stCost на сессии Monf (C2 §6.9.1.4 / §6.10.9.3.2c).
 *
 * <p>Сериализация в {@code iilmStcFilter}: {@code ALL} · {@code TRIPLET} ·
 * {@code PART:&lt;id&gt;} · устаревший {@code CUSTOM:ключи} (загрузка без сверки).
 */
public final class MonfStcFilterProfile {

    public static final String PRESET_ALL = "ALL";
    public static final String PRESET_TRIPLET = "TRIPLET";
    public static final String PRESET_CUSTOM = "CUSTOM";
    public static final String PRESET_PART = "PART";

    public static final String ROLE_SUM = "SUM";
    public static final String ROLE_INCLUSIVE = "INCLUSIVE";

    public static final int ROOT_STC = 212;
    public static final int WORK_CANON = 195;
    public static final int WORK_FILE = 182;

    /** Канон тройки PART (без 212). */
    public static final Set<Integer> TRIPLET_KEYS = Set.of(195, 172, 187);

    public enum Mode {
        ALL,
        TRIPLET,
        CUSTOM,
        PART
    }

    /**
     * Узел фильтра сложения.
     *
     * @param stcKey    ключ
     * @param role      SUM / INCLUSIVE / null
     * @param parentStc родитель сложения
     */
    public record Member(int stcKey, String role, Integer parentStc) {
        public boolean sum() {
            return ROLE_SUM.equals(role);
        }

        public boolean inclusive() {
            return ROLE_INCLUSIVE.equals(role);
        }
    }

    private final Mode mode;
    private final Set<Integer> customKeys;
    private final Integer partId;
    private final String partName;
    private final boolean loadAll;
    private final boolean checkEnabled;
    private final List<Member> members;

    private MonfStcFilterProfile(
            Mode mode,
            Set<Integer> customKeys,
            Integer partId,
            String partName,
            boolean loadAll,
            boolean checkEnabled,
            List<Member> members) {
        this.mode = Objects.requireNonNull(mode, "mode");
        this.customKeys = customKeys == null ? Set.of() : Set.copyOf(customKeys);
        this.partId = partId;
        this.partName = partName == null || partName.isBlank() ? null : partName.trim();
        this.loadAll = loadAll;
        this.checkEnabled = checkEnabled;
        this.members = members == null ? List.of() : List.copyOf(members);
    }

    public Mode mode() {
        return mode;
    }

    public Set<Integer> customKeys() {
        return customKeys;
    }

    public Integer partId() {
        return partId;
    }

    /** Наименование профиля PART, как на вкладке «Параметры»; иначе {@code null}. */
    public String partName() {
        return partName;
    }

    public boolean loadAll() {
        return loadAll || mode == Mode.ALL;
    }

    /** Сверка суммы включена: тройка или профиль с хотя бы одним слагаемым. */
    public boolean checkEnabled() {
        return checkEnabled;
    }

    public List<Member> members() {
        return members;
    }

    /** null / blank / ALL → полная загрузка без сверки. */
    public static MonfStcFilterProfile all() {
        return new MonfStcFilterProfile(Mode.ALL, Set.of(), null, null, true, false, List.of());
    }

    public static MonfStcFilterProfile triplet() {
        List<Member> nodes = List.of(
                new Member(195, ROLE_SUM, ROOT_STC),
                new Member(172, ROLE_SUM, ROOT_STC),
                new Member(187, ROLE_SUM, ROOT_STC));
        return new MonfStcFilterProfile(
                Mode.TRIPLET, TRIPLET_KEYS, null, null, false, true, nodes);
    }

    public static MonfStcFilterProfile custom(Set<Integer> keys) {
        return new MonfStcFilterProfile(
                Mode.CUSTOM, keys == null ? Set.of() : keys, null, null, false, false, List.of());
    }

    /** Ссылка на профиль до чтения ролей из БД. */
    public static MonfStcFilterProfile partRef(int partId) {
        return new MonfStcFilterProfile(Mode.PART, Set.of(), partId, null, false, false, List.of());
    }

    /**
     * Профиль из БД: роли SUM включают сверку; плоский список без ролей — только загрузка.
     */
    public static MonfStcFilterProfile fromPart(IpgLdMStcPart part) {
        Objects.requireNonNull(part, "part");
        List<Member> nodes = new ArrayList<>();
        Set<Integer> keys = new LinkedHashSet<>();
        boolean closed = false;
        if (part.members() != null) {
            for (IpgLdMStcPartMember m : part.members()) {
                if (m == null || m.stcKey() <= 0) {
                    continue;
                }
                keys.add(m.stcKey());
                String role = normalizeRole(m.role());
                nodes.add(new Member(m.stcKey(), role, m.parentStc()));
                if (ROLE_SUM.equals(role)) {
                    closed = true;
                }
            }
        } else if (part.stcKeys() != null) {
            keys.addAll(part.stcKeys());
        }
        return new MonfStcFilterProfile(
                Mode.PART,
                keys,
                part.ildspKey(),
                part.ildspNm(),
                part.ildspLoadAll(),
                closed,
                nodes);
    }

    /**
     * Разбор строки БД / UI. {@code PART:id} без ролей — нужен {@link MonfStcFilterResolver}.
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
        if (upper.startsWith(PRESET_PART + ":")) {
            String body = trimmed.substring(PRESET_PART.length() + 1).trim();
            int id = Integer.parseInt(body);
            if (id <= 0) {
                throw new IllegalArgumentException("Неизвестный iilmStcFilter: " + raw);
            }
            return partRef(id);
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
            case PART -> PRESET_PART + ":" + partId;
            case CUSTOM -> {
                if (customKeys.isEmpty()) {
                    yield PRESET_CUSTOM + ":";
                }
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
        if (stcKey == ROOT_STC) {
            return false;
        }
        if (loadAll()) {
            return true;
        }
        return switch (mode) {
            case ALL -> true;
            case TRIPLET -> TRIPLET_KEYS.contains(stcKey);
            case CUSTOM, PART -> customKeys.contains(stcKey);
        };
    }

    public Set<Integer> effectivePartWhitelist() {
        if (loadAll()) {
            return Collections.emptySet();
        }
        return switch (mode) {
            case ALL -> Collections.emptySet();
            case TRIPLET -> TRIPLET_KEYS;
            case CUSTOM, PART -> customKeys;
        };
    }

    /** Слагаемые указанного родителя. */
    public List<Member> summandsOf(int parentStc) {
        List<Member> out = new ArrayList<>();
        for (Member m : members) {
            if (m.sum() && m.parentStc() != null && m.parentStc() == parentStc) {
                out.add(m);
            }
        }
        return out;
    }

    /** Родители, у которых набор слагаемых объявлен закрытым. */
    public Set<Integer> closedParents() {
        Set<Integer> parents = new LinkedHashSet<>();
        for (Member m : members) {
            if (m.sum() && m.parentStc() != null) {
                parents.add(m.parentStc());
            }
        }
        return parents;
    }

    /** «Кроме того» указанного родителя. */
    public List<Member> inclusiveOf(int parentStc) {
        List<Member> out = new ArrayList<>();
        for (Member m : members) {
            if (m.inclusive() && m.parentStc() != null && m.parentStc() == parentStc) {
                out.add(m);
            }
        }
        return out;
    }

    public static String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return null;
        }
        String u = role.trim().toUpperCase(Locale.ROOT);
        if (ROLE_SUM.equals(u) || ROLE_INCLUSIVE.equals(u)) {
            return u;
        }
        return null;
    }
}
