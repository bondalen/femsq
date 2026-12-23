package com.femsq.web.ipg.excel;

import com.femsq.database.ipglog.ImpIpgLoadLogContext;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_END;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_START;
import static com.femsq.database.ipglog.ImpIpgLoadLogCodes.PROGPREP_STATS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.INFO;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.SUCCESS;
import static com.femsq.database.ipglog.ImpIpgLoadLogLevel.WARNING;
import static com.femsq.database.ipglog.ImpIpgLoadLogScope.PROGPREP;
import com.femsq.database.model.ImpIpgLoadMonfAgg;
import com.femsq.database.model.ImpIpgLoadMonfAggRowInsert;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * L1 «Разбор блоков строк агрегации…» + L2 по окнам + «Итог объединения» ∪ (C2 §6.6.9.11).
 *
 * <p>Whitelist для переноса на стройки = {@link UnionStats#unionKeys()}.
 */
public final class MonfAggBlocksLog {

    /** Сколько имён показывать в leaf (остальное — «и ещё N»). */
    public static final int TOP_N = 8;

    /** Техническая заметка окна: «r9–37», «cost» — строки Excel уже в заголовке. */
    private static final Pattern TECHNICAL_AGG_NOTE = Pattern.compile(
            "(?i).*(\\br\\d+|\\bcost\\b).*");

    private MonfAggBlocksLog() {
    }

    /**
     * Итог ∪ stamped пунктов по всем AGG-окнам.
     *
     * @param unionKeys    уникальные stamped stcKey (вход B2)
     * @param onlyAgent    ∈ агент, ∉ схемах
     * @param both         ∈ агент и ≥1 схема
     * @param onlySchemes  ∈ схемах, ∉ агент
     * @param warnCount    WARN/мягкие/дыры (сводка)
     * @param hasAgent     есть окно scheme IS NULL
     * @param stampedTotal сумма stamped по окнам (с повторами между блоками)
     * @param manualTotal  сумма manual
     */
    public record UnionStats(
            Set<Integer> unionKeys,
            int onlyAgent,
            int both,
            int onlySchemes,
            int warnCount,
            boolean hasAgent,
            int stampedTotal,
            int manualTotal) {
    }

    /**
     * Параметры разбора блоков для «Ход».
     *
     * @param profileKeys ключи PART-профиля ({@code TRIPLET}/{@code CUSTOM}); пусто = ALL
     */
    public record Input(
            List<ImpIpgLoadMonfAgg> windows,
            List<ImpIpgLoadMonfAggRowInsert> rows,
            Map<Integer, String> nameByKey,
            Map<Integer, String> schemeNameByKey,
            String filterLabel,
            Set<Integer> profileKeys,
            boolean reused,
            int skippedFilter,
            int ambiguous,
            List<String> warnLines,
            List<String> structureLines,
            boolean structureOk) {
    }

    /**
     * Подпись фильтра для leaf «Ход».
     */
    public static String formatFilterLabel(MonfStcFilterProfile filter) {
        if (filter == null) {
            return "—";
        }
        return switch (filter.mode()) {
            case ALL -> "Все статьи (без ограничения ключей)";
            case TRIPLET -> "Тройка (195+172+187)";
            case PART -> formatPartFilterLabel(filter);
            case CUSTOM -> {
                Set<Integer> keys = filter.effectivePartWhitelist();
                if (keys.isEmpty()) {
                    yield "Произвольный (пусто)";
                }
                List<Integer> sorted = new ArrayList<>(keys);
                sorted.sort(Integer::compareTo);
                StringBuilder sb = new StringBuilder("Произвольный (");
                for (int i = 0; i < sorted.size(); i++) {
                    if (i > 0) {
                        sb.append('+');
                    }
                    sb.append(sorted.get(i));
                }
                sb.append(')');
                yield sb.toString();
            }
        };
    }

    /**
     * Подпись PART как в комбобоксе «Параметры»: имя профиля · сверка / без ролей.
     */
    static String formatPartFilterLabel(MonfStcFilterProfile filter) {
        String name = filter.partName();
        if (name == null || name.isBlank()) {
            name = filter.partId() == null ? "Фильтр" : ("Фильтр #" + filter.partId());
        }
        return name + (filter.checkEnabled() ? " · сверка" : " · без ролей");
    }

    /**
     * Пишет L1 разбора блоков (агент / схемы / ∪) в {@code logCtx}.
     *
     * @return ∪ stamped keys и раскладка
     */
    public static UnionStats append(ImpIpgLoadLogContext logCtx, Input in) {
        Objects.requireNonNull(logCtx, "logCtx");
        Objects.requireNonNull(in, "in");
        List<ImpIpgLoadMonfAgg> windows = in.windows() == null ? List.of() : in.windows();
        List<ImpIpgLoadMonfAggRowInsert> rows = in.rows() == null ? List.of() : in.rows();
        Map<Integer, String> names = in.nameByKey() == null ? Map.of() : in.nameByKey();
        Map<Integer, String> schemeNames =
                in.schemeNameByKey() == null ? Map.of() : in.schemeNameByKey();

        String l1 = logCtx.beginSpan(
                INFO, PROGPREP, PROGPREP_START,
                "Разбор блоков строк агрегации по агенту и по схемам");
        String filterShown = in.filterLabel() == null || in.filterLabel().isBlank()
                ? "—"
                : in.filterLabel();
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "Фильтр статей: " + ImpIpgLoadLogContext.esc(filterShown)
                        + " · блоков: " + windows.size()
                        + " · "
                        + (in.reused()
                        ? "без повторного чтения Excel (уже распознано)"
                        : "чтение Excel в таблицу агрегатов"));

        ImpIpgLoadMonfAgg agentWin = null;
        List<ImpIpgLoadMonfAgg> schemeWins = new ArrayList<>();
        for (ImpIpgLoadMonfAgg win : windows) {
            if (win.iilmaScheme() == null) {
                if (agentWin == null) {
                    agentWin = win;
                }
            } else {
                schemeWins.add(win);
            }
        }
        schemeWins.sort(Comparator.comparingInt(ImpIpgLoadMonfAgg::iilmaNum));

        Set<Integer> agentKeys = agentWin == null
                ? Set.of()
                : stampedKeys(rows, agentWin.iilmaKey());
        Set<Integer> allSchemeKeys = new LinkedHashSet<>();
        for (ImpIpgLoadMonfAgg win : schemeWins) {
            allSchemeKeys.addAll(stampedKeys(rows, win.iilmaKey()));
        }

        int stampedTotal = 0;
        int manualTotal = 0;
        int warnCount = 0;
        if (in.warnLines() != null) {
            warnCount += in.warnLines().size();
        }
        if (!in.structureOk() && in.structureLines() != null) {
            warnCount += in.structureLines().size();
        }

        if (agentWin != null) {
            MonfAggCostLogStats stats = MonfAggCostLogStats.fromWindow(rows, agentWin.iilmaKey());
            stampedTotal += stats.stamped();
            manualTotal += stats.manual();
            warnCount += stats.soft() + stats.hole() + stats.dup();
            appendWindowSpan(
                    logCtx,
                    "Разбор блока строк агрегации в целом по агенту",
                    agentWin,
                    null,
                    stats,
                    agentKeys,
                    names,
                    in.skippedFilter(),
                    in.ambiguous(),
                    null);
        }

        for (ImpIpgLoadMonfAgg win : schemeWins) {
            String shNm = schemeNames.getOrDefault(win.iilmaScheme(), "sh=" + win.iilmaScheme());
            MonfAggCostLogStats stats = MonfAggCostLogStats.fromWindow(rows, win.iilmaKey());
            stampedTotal += stats.stamped();
            manualTotal += stats.manual();
            warnCount += stats.soft() + stats.hole() + stats.dup();
            Set<Integer> schemeKeys = stampedKeys(rows, win.iilmaKey());
            DeltaVsAgent delta = agentWin == null
                    ? null
                    : DeltaVsAgent.of(agentKeys, schemeKeys);
            appendWindowSpan(
                    logCtx,
                    "Разбор блока строк агрегации по схеме «"
                            + ImpIpgLoadLogContext.esc(shNm) + "»",
                    win,
                    shNm,
                    stats,
                    schemeKeys,
                    names,
                    0,
                    0,
                    delta);
        }

        Set<Integer> union = new LinkedHashSet<>();
        if (agentWin != null) {
            union.addAll(agentKeys);
        }
        union.addAll(allSchemeKeys);
        Set<Integer> profileEarly = in.profileKeys() == null ? Set.of() : in.profileKeys();
        if (!profileEarly.isEmpty()) {
            union.retainAll(profileEarly);
        }

        int onlyAgent = 0;
        int both = 0;
        int onlySchemes = 0;
        if (agentWin != null) {
            for (Integer k : agentKeys) {
                if (allSchemeKeys.contains(k)) {
                    both++;
                } else {
                    onlyAgent++;
                }
            }
            for (Integer k : allSchemeKeys) {
                if (!agentKeys.contains(k)) {
                    onlySchemes++;
                }
            }
        } else {
            onlySchemes = allSchemeKeys.size();
        }

        String unionSpan = logCtx.beginSpan(
                INFO, PROGPREP, PROGPREP_START, "Итог объединения блоков");
        Set<Integer> profile = in.profileKeys() == null ? Set.of() : in.profileKeys();
        if (!profile.isEmpty()) {
            Set<Integer> missingProfile = new LinkedHashSet<>(profile);
            missingProfile.removeAll(union);
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "Статей фильтра для разбора строк: " + union.size()
                            + " из " + profile.size()
                            + " (пересечение блоков и фильтра)");
            if (!missingProfile.isEmpty()) {
                logCtx.append(WARNING, PROGPREP, PROGPREP_STATS,
                        "дыры фильтра (первые " + TOP_N + "): "
                                + formatTopNames(missingProfile, names, TOP_N));
            }
        } else {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "Статей для разбора строк: " + union.size()
                            + " (объединение по всем блокам)");
        }
        if (agentWin == null) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "блока «в целом по агенту» нет · объединение = по схемам");
        } else if (schemeWins.isEmpty()) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "Только общий блок агента · в объединении: " + union.size());
        } else {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "только в «агент»: " + onlyAgent
                            + " · в нескольких блоках: " + both
                            + " · только в схемах: " + onlySchemes);
        }
        if (!union.isEmpty()) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "В объединении (первые " + TOP_N + "): "
                            + formatTopNames(union, names, TOP_N)
                            + " · см. обзор на вкладке «Статьи cost»");
        }
        if (in.structureLines() != null) {
            for (String line : in.structureLines()) {
                logCtx.append(
                        in.structureOk() ? INFO : WARNING,
                        PROGPREP,
                        PROGPREP_STATS,
                        ImpIpgLoadLogContext.esc(humanizeStructureLine(line, names)));
            }
        }
        logCtx.endSpan(unionSpan, SUCCESS, PROGPREP, PROGPREP_END,
                "В объединении статей: " + union.size());

        logCtx.endSpan(l1, SUCCESS, PROGPREP, PROGPREP_END,
                "Разбор блоков завершён · блоков: " + windows.size()
                        + " · статей в объединении: " + union.size()
                        + " · замечаний: " + warnCount);

        return new UnionStats(
                Set.copyOf(union),
                onlyAgent,
                both,
                onlySchemes,
                warnCount,
                agentWin != null,
                stampedTotal,
                manualTotal);
    }

    private static void appendWindowSpan(
            ImpIpgLoadLogContext logCtx,
            String title,
            ImpIpgLoadMonfAgg win,
            String schemeLabel,
            MonfAggCostLogStats stats,
            Set<Integer> keys,
            Map<Integer, String> names,
            int skippedFilter,
            int ambiguous,
            DeltaVsAgent delta) {
        String span = logCtx.beginSpan(INFO, PROGPREP, PROGPREP_START, title);
        String head = "строки Excel " + win.iilmaStart() + "–" + win.iilmaEnd()
                + " · окно №" + win.iilmaNum();
        if (schemeLabel != null) {
            head += " · схема «" + ImpIpgLoadLogContext.esc(schemeLabel) + "»";
        }
        String note = aggNoteForHod(win);
        if (note != null) {
            head += " · заметка: " + ImpIpgLoadLogContext.esc(note);
        }
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS, head);
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                stats.stampedLineRu(skippedFilter, ambiguous));
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS, stats.gridLineRu());
        logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                "Статьи блока: " + keys.size()
                        + (keys.isEmpty()
                        ? ""
                        : " · " + formatTopNames(keys, names, TOP_N)));
        if (delta != null) {
            logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                    "из блока агента: " + delta.fromAgent()
                            + " · только в этом блоке: " + delta.onlyHere()
                            + " · нет из агента: " + delta.missingFromAgent());
            if (delta.missingFromAgent() > 0) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                        "нет из агента (первые " + TOP_N + "): "
                                + formatTopNames(delta.missingKeys(), names, TOP_N));
            }
            if (delta.onlyHere() > 0) {
                logCtx.append(INFO, PROGPREP, PROGPREP_STATS,
                        "только здесь (первые " + TOP_N + "): "
                                + formatTopNames(delta.onlyHereKeys(), names, TOP_N));
            }
        }
        logCtx.endSpan(span, SUCCESS, PROGPREP, PROGPREP_END,
                "Опознано статей: " + stats.stamped() + " · уникальных: " + keys.size());
    }

    /**
     * Stamped {@code stcKey} одного окна (excelRow ≥ 0).
     */
    public static Set<Integer> stampedKeys(List<ImpIpgLoadMonfAggRowInsert> rows, int aggKey) {
        Set<Integer> out = new LinkedHashSet<>();
        if (rows == null) {
            return out;
        }
        for (ImpIpgLoadMonfAggRowInsert row : rows) {
            if (row == null || row.aggKey() != aggKey || row.excelRow() < 0 || row.stcKey() == null) {
                continue;
            }
            out.add(row.stcKey());
        }
        return out;
    }

    /**
     * ∪ stamped keys по всем окнам.
     */
    public static Set<Integer> unionStampedKeys(
            List<ImpIpgLoadMonfAgg> windows, List<ImpIpgLoadMonfAggRowInsert> rows) {
        Set<Integer> out = new LinkedHashSet<>();
        if (windows == null || rows == null) {
            return out;
        }
        for (ImpIpgLoadMonfAgg win : windows) {
            out.addAll(stampedKeys(rows, win.iilmaKey()));
        }
        return out;
    }

    /**
     * Заметка окна для «Хода». Техническую подпись диапазона не повторяем.
     *
     * @param win окно агрегации
     * @return заметка оператора или {@code null}, если пусто либо техническая
     */
    static String aggNoteForHod(ImpIpgLoadMonfAgg win) {
        if (win == null || win.iilmaNote() == null || win.iilmaNote().isBlank()) {
            return null;
        }
        String note = win.iilmaNote().trim();
        if (TECHNICAL_AGG_NOTE.matcher(note).matches()) {
            return null;
        }
        return note;
    }

    /**
     * Top-N «Имя» (номер статьи) · и ещё N.
     */
    public static String formatTopNames(
            Set<Integer> keys, Map<Integer, String> nameByKey, int topN) {
        if (keys == null || keys.isEmpty()) {
            return "—";
        }
        List<Integer> ordered = new ArrayList<>(keys);
        ordered.sort(Integer::compareTo);
        int limit = Math.max(0, topN);
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (Integer key : ordered) {
            if (shown >= limit) {
                break;
            }
            if (shown > 0) {
                sb.append(" · ");
            }
            String nm = nameByKey == null ? null : nameByKey.get(key);
            if (nm == null || nm.isBlank()) {
                sb.append("статья ").append(key);
            } else {
                sb.append('«').append(ImpIpgLoadLogContext.esc(nm.trim())).append("» (")
                        .append(key).append(')');
            }
            shown++;
        }
        int rest = ordered.size() - shown;
        if (rest > 0) {
            sb.append(" · и ещё ").append(rest);
        }
        return sb.toString();
    }

    /**
     * Операторская формулировка строки сверки пути структуры.
     */
    static String humanizeStructureLine(String line, Map<Integer, String> names) {
        if (line == null || line.isBlank()) {
            return line;
        }
        String t = line.trim();
        if (t.startsWith("дыры:") || t.startsWith("B1s дыры:")) {
            String tail = t.startsWith("дыры:")
                    ? t.substring("дыры:".length()).trim()
                    : t.substring("B1s дыры:".length()).trim();
            return "дыры (ожидались в фильтре): " + formatKeyListTail(tail, names);
        }
        if (t.startsWith("лишнее (родитель ∉ AGG):")
                || t.startsWith("B1s лишнее (родитель ∉ AGG):")) {
            String prefix = t.startsWith("лишнее (родитель ∉ AGG):")
                    ? "лишнее (родитель ∉ AGG):"
                    : "B1s лишнее (родитель ∉ AGG):";
            return "мягкие: родитель вне блока: "
                    + formatKeyListTail(t.substring(prefix.length()).trim(), names);
        }
        if (t.startsWith("дубли stcKey:") || t.startsWith("B1s дубли stcKey:")) {
            String tail = t.startsWith("дубли stcKey:")
                    ? t.substring("дубли stcKey:".length()).trim()
                    : t.substring("B1s дубли stcKey:".length()).trim();
            return "дубли статьи: " + formatKeyListTail(tail, names);
        }
        if (t.startsWith("B1s:")) {
            String rest = t.substring(4).trim();
            if (!rest.isEmpty()) {
                return Character.toUpperCase(rest.charAt(0)) + rest.substring(1);
            }
            return rest;
        }
        if (t.startsWith("B1s")) {
            return t.substring(3).trim();
        }
        return t;
    }

    private static String formatKeyListTail(String csvOrKeys, Map<Integer, String> names) {
        if (csvOrKeys == null || csvOrKeys.isBlank() || "—".equals(csvOrKeys)) {
            return "—";
        }
        Set<Integer> keys = new LinkedHashSet<>();
        for (String part : csvOrKeys.split("[,;\\s]+")) {
            if (part.isBlank()) {
                continue;
            }
            try {
                keys.add(Integer.parseInt(part.trim()));
            } catch (NumberFormatException ignored) {
                // оставить как есть ниже
            }
        }
        if (keys.isEmpty()) {
            return ImpIpgLoadLogContext.esc(csvOrKeys);
        }
        return formatTopNames(keys, names, TOP_N);
    }

    private record DeltaVsAgent(
            int fromAgent,
            int onlyHere,
            int missingFromAgent,
            Set<Integer> onlyHereKeys,
            Set<Integer> missingKeys) {

        static DeltaVsAgent of(Set<Integer> agent, Set<Integer> scheme) {
            Set<Integer> from = new HashSet<>();
            Set<Integer> only = new LinkedHashSet<>();
            Set<Integer> missing = new LinkedHashSet<>();
            for (Integer k : scheme) {
                if (agent.contains(k)) {
                    from.add(k);
                } else {
                    only.add(k);
                }
            }
            for (Integer k : agent) {
                if (!scheme.contains(k)) {
                    missing.add(k);
                }
            }
            return new DeltaVsAgent(from.size(), only.size(), missing.size(), only, missing);
        }
    }
}
