package com.femsq.web.ipg.excel;

import com.femsq.database.model.IpgPn;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * L3 «Привязка кодов строек» + сводки привязки пунктов ИП / «Проблемы»
 * (C2 §6.6.9.12.2 / читаемость §6.10.6.8 / §6.10.9.3).
 *
 * <p>RU-сводки без построчной простыни; top-N кодов и причин отказа привязки.
 */
public final class MonfCdHodLog {

    /** L3 привязка кодов (бывш. C → cstAgPn). */
    public static final String C_TITLE = "Привязка кодов строек";

    /** L2 привязка пунктов ИП (бывш. D). */
    public static final String BIND_TITLE = "Привязка пунктов инвестиционной программы";

    /** Top-N кодов по умолчанию. */
    public static final int DEFAULT_TOP = 10;

    private MonfCdHodLog() {
    }

    /**
     * Листья L3: коды → справочник строек.
     *
     * @param uniqueCodes   уникальных кодов в staging
     * @param hitCodes      кодов, найденных в справочнике
     * @param stampedRows   строк с проставленным ключом
     * @param missingRows   строек/статей без кода в справочнике
     * @param missingByCode код → число строк без кода
     * @param topN          лимит top
     */
    public static List<String> cSummaryLines(
            int uniqueCodes,
            int hitCodes,
            int stampedRows,
            int missingRows,
            Map<String, Integer> missingByCode,
            int topN) {
        Objects.requireNonNull(missingByCode, "missingByCode");
        int limit = Math.max(1, topN);
        List<String> lines = new ArrayList<>(5);
        lines.add("Уникальных кодов в таблице: " + uniqueCodes);
        lines.add("Найдено в справочнике строек: " + hitCodes);
        lines.add("Строк с проставленным кодом: " + stampedRows);
        if (missingRows <= 0) {
            lines.add("Без кода среди строек/статей: 0");
        } else {
            lines.add("Без кода среди строек/статей: " + missingRows);
            if (!missingByCode.isEmpty()) {
                lines.add("Не найдено в справочнике (top): " + formatTopCounts(missingByCode, limit));
            }
        }
        return List.copyOf(lines);
    }

    /**
     * Closing L3 привязки кодов.
     */
    public static String cClosing(int uniqueCodes, int hitCodes, int stampedRows, int missingRows) {
        String base = "Готово · кодов " + hitCodes + "/" + uniqueCodes
                + " · строк " + stampedRows;
        if (missingRows > 0) {
            return base + " · без кода " + missingRows;
        }
        return base;
    }

    /**
     * Одна строка-проблема вместо N× {@code C row …}.
     *
     * @return сообщение или {@code null}
     */
    public static String cProblemLine(int missingRows) {
        if (missingRows <= 0) {
            return null;
        }
        return "Привязка кодов · нет в справочнике строек ≈ " + missingRows
                + " (детали — top кодов в блоке)";
    }

    /**
     * Хвост привязки одной стройки для «Хода».
     *
     * @param code       код САК
     * @param schemeName имя схемы окна
     * @param excelRow   строка Excel
     * @param limYear    лимит Excel
     * @param miss       причина отказа
     */
    public record BindMiss(
            String code,
            String schemeName,
            int excelRow,
            BigDecimal limYear,
            MonfIpgPnMatcher.Miss miss) {
    }

    /**
     * Заголовок span привязки пунктов.
     */
    public static String bindTitle(int stamped, int candidates, int queue) {
        String base = BIND_TITLE + " · " + stamped + " из " + candidates;
        if (queue > 0) {
            return base + " · в очереди " + queue;
        }
        return base;
    }

    /**
     * Тело span: счётчики, очередь, причины и top хвостов.
     */
    public static List<String> bindBodyLines(
            int candidates,
            int stamped,
            MonfPassportBaskets.Result baskets,
            List<BindMiss> misses,
            int topN) {
        Objects.requireNonNull(baskets, "baskets");
        Objects.requireNonNull(misses, "misses");
        int unbound = Math.max(0, candidates - stamped);
        List<String> lines = new ArrayList<>();
        lines.add("Строек к привязке: " + candidates);
        lines.add("Привязано к пункту ИП: " + stamped);
        lines.add("Без привязки: " + unbound);
        lines.addAll(MonfPassportBasketLog.basket2SummaryLines(baskets, topN));
        if (!misses.isEmpty()) {
            lines.addAll(missReasonLines(misses, topN));
            lines.addAll(missDetailLines(misses, topN));
        }
        if (!misses.isEmpty() || baskets.basket2Count() > 0) {
            lines.add("Дальше: вкладка «Сверка с ИП»");
        }
        return List.copyOf(lines);
    }

    /**
     * Closing span привязки пунктов.
     */
    public static String bindClosing(int stamped, int candidates, int queue) {
        if (queue <= 0) {
            return "Готово · привязано " + stamped + " из " + candidates + " · очередь пуста";
        }
        return "Готово · привязано " + stamped + " из " + candidates
                + " · в очереди сверки " + queue;
    }

    /**
     * Шапка разнесения пунктов по схемам.
     */
    public static String schemeSplitHeader(int codes, int created, int updated) {
        return "Разнесение пунктов по схемам · кодов " + codes
                + " · создано " + created
                + " · обновлена сумма " + updated;
    }

    /**
     * Операторская строка внутреннего split-лога.
     */
    public static String schemeSplitOperatorLine(String raw, Map<Integer, String> schemeNames) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        Map<Integer, String> names = schemeNames == null ? Map.of() : schemeNames;
        if (raw.startsWith("split create ")) {
            return translateSplitCreate(raw, names);
        }
        if (raw.startsWith("split retarget ")) {
            return translateSplitRetarget(raw, names);
        }
        if (raw.startsWith("split stub-clear ")) {
            return raw.replace("split stub-clear ", "снята сумма stub · ")
                    .replace(" pn=", " · пункт ");
        }
        if (raw.startsWith("split skip ")) {
            return raw.replace("split skip ", "пропуск разнесения · ");
        }
        return raw;
    }

    /**
     * Маска млн ₽ для «Хода»: {@code 1 301,585 000 02}.
     */
    public static String formatMlnLog(BigDecimal value) {
        BigDecimal rounded = FemsqMoney.roundMln(value);
        if (rounded == null) {
            return "—";
        }
        boolean negative = rounded.signum() < 0;
        String plain = rounded.abs().toPlainString();
        int dot = plain.indexOf('.');
        String intPart = dot < 0 ? plain : plain.substring(0, dot);
        String frac = dot < 0 ? "" : plain.substring(dot + 1);
        StringBuilder fracPad = new StringBuilder(frac);
        while (fracPad.length() < FemsqMoney.SCALE_MLN) {
            fracPad.append('0');
        }
        String groupedInt = groupThousands(intPart);
        String f = fracPad.substring(0, FemsqMoney.SCALE_MLN);
        String groupedFrac = f.substring(0, 3) + " " + f.substring(3, 6) + " " + f.substring(6, 8);
        return (negative ? "−" : "") + groupedInt + "," + groupedFrac;
    }

    /**
     * Листья отказа привязки — оставлены для совместимости тестов группировки.
     *
     * @param missByCode код → число отказов
     * @param topN       лимит
     */
    public static List<String> dMissSummaryLines(Map<String, Integer> missByCode, int topN) {
        Objects.requireNonNull(missByCode, "missByCode");
        if (missByCode.isEmpty()) {
            return List.of();
        }
        int limit = Math.max(1, topN);
        int total = missByCode.values().stream().mapToInt(Integer::intValue).sum();
        List<String> lines = new ArrayList<>(2);
        lines.add("Без привязки: " + total);
        lines.add("Коды: " + formatTopCounts(missByCode, limit));
        return List.copyOf(lines);
    }

    /**
     * Closing span привязки — совместимость со старыми тестами.
     */
    public static String dClosing(int stampedIpg, int basket2Count, int missTotal) {
        return bindClosing(stampedIpg, stampedIpg + missTotal, basket2Count);
    }

    private static List<String> missReasonLines(List<BindMiss> misses, int topN) {
        Map<MonfIpgPnMatcher.MissKind, Map<String, Integer>> byKind = new LinkedHashMap<>();
        for (MonfIpgPnMatcher.MissKind kind : MonfIpgPnMatcher.MissKind.values()) {
            byKind.put(kind, new LinkedHashMap<>());
        }
        for (BindMiss miss : misses) {
            MonfIpgPnMatcher.MissKind kind = miss.miss() == null
                    ? MonfIpgPnMatcher.MissKind.SM_MISMATCH
                    : miss.miss().kind();
            String code = miss.code() == null || miss.code().isBlank() ? "—" : miss.code().trim();
            byKind.get(kind).merge(code, 1, Integer::sum);
        }
        List<String> lines = new ArrayList<>();
        lines.add("Причина отказа в привязке:");
        lines.add(reasonLine("сумма не совпала", byKind.get(MonfIpgPnMatcher.MissKind.SM_MISMATCH), topN));
        lines.add(reasonLine(
                "несколько пунктов с той же суммой",
                byKind.get(MonfIpgPnMatcher.MissKind.AMBIGUOUS),
                topN));
        lines.add(reasonLine("нет пункта этой схемы", byKind.get(MonfIpgPnMatcher.MissKind.NO_SCHEME), topN));
        lines.add(reasonLine(
                "кода нет в инвестиционной программе",
                byKind.get(MonfIpgPnMatcher.MissKind.NO_CODE),
                topN));
        return lines;
    }

    private static String reasonLine(String label, Map<String, Integer> byCode, int topN) {
        int n = byCode.values().stream().mapToInt(Integer::intValue).sum();
        if (n <= 0) {
            return "· " + label + ": 0";
        }
        return "· " + label + ": " + n + " · " + formatTopCounts(byCode, topN);
    }

    private static List<String> missDetailLines(List<BindMiss> misses, int topN) {
        int limit = Math.max(1, topN);
        int show = Math.min(limit, misses.size());
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < show; i++) {
            lines.addAll(detailLines(misses.get(i)));
        }
        if (misses.size() > show) {
            lines.add("… ещё " + (misses.size() - show) + " · полный список на вкладке «Сверка с ИП»");
        }
        return lines;
    }

    private static List<String> detailLines(BindMiss miss) {
        List<String> lines = new ArrayList<>(3);
        String scheme = miss.schemeName() == null || miss.schemeName().isBlank()
                ? "схема не указана"
                : miss.schemeName().trim();
        String code = miss.code() == null || miss.code().isBlank() ? "—" : miss.code().trim();
        lines.add(code + " · " + scheme + " · Excel стр. " + miss.excelRow());
        MonfIpgPnMatcher.Miss detail = miss.miss();
        lines.add("причина: " + reasonText(detail));
        if (detail != null && detail.kind() == MonfIpgPnMatcher.MissKind.SM_MISMATCH
                && detail.sole() != null) {
            IpgPn pn = detail.sole();
            BigDecimal lim = FemsqMoney.roundMln(miss.limYear());
            BigDecimal sm = FemsqMoney.roundMln(pn.ipgpSmTtl());
            BigDecimal delta = (lim == null || sm == null) ? null : lim.subtract(sm);
            lines.add("лимит Excel  " + formatMlnLog(lim)
                    + " · сумма ИП  " + formatMlnLog(sm)
                    + " · разница  " + formatMlnLog(delta)
                    + " · пункт ИП " + pn.ipgpKey());
        } else if (detail != null && detail.sole() != null) {
            lines.add("пункт ИП " + detail.sole().ipgpKey()
                    + " · сумма ИП  " + formatMlnLog(detail.sole().ipgpSmTtl()));
        }
        return lines;
    }

    private static String reasonText(MonfIpgPnMatcher.Miss miss) {
        if (miss == null) {
            return "стройка не привязана к пункту ИП";
        }
        return switch (miss.kind()) {
            case SM_MISMATCH -> "лимит Excel не равен сумме пункта ИП";
            case AMBIGUOUS -> "несколько пунктов ИП с той же суммой";
            case NO_SCHEME -> "нет пункта этой схемы";
            case NO_CODE -> "кода нет в инвестиционной программе";
        };
    }

    private static String translateSplitCreate(String raw, Map<Integer, String> schemeNames) {
        // split create CODE sh=N pn=K num=M SmTtl=X limW=Y
        String rest = raw.substring("split create ".length());
        String code = token(rest, 0);
        Integer sh = intAfter(rest, "sh=");
        Integer pn = intAfter(rest, "pn=");
        String sm = textAfter(rest, "SmTtl=");
        String scheme = schemeLabel(sh, schemeNames);
        StringBuilder sb = new StringBuilder();
        sb.append(code).append(" · ").append(scheme);
        if (pn != null) {
            sb.append(" · пункт ").append(pn);
        }
        if (sm != null) {
            try {
                sb.append(" · сумма ").append(formatMlnLog(new BigDecimal(sm)));
            } catch (NumberFormatException ignored) {
                sb.append(" · сумма ").append(sm);
            }
        }
        return sb.toString();
    }

    private static String translateSplitRetarget(String raw, Map<Integer, String> schemeNames) {
        // split retarget CODE pn=K sh=A→B
        String rest = raw.substring("split retarget ".length());
        String code = token(rest, 0);
        Integer pn = intAfter(rest, "pn=");
        String shPart = textAfter(rest, "sh=");
        String fromTo = shPart == null ? "" : shPart;
        String[] pair = fromTo.split("→", 2);
        String from = pair.length > 0 ? schemeLabel(parseInt(pair[0]), schemeNames) : "схема";
        String to = pair.length > 1 ? schemeLabel(parseInt(pair[1]), schemeNames) : "схема";
        StringBuilder sb = new StringBuilder();
        sb.append(code).append(" · схема ").append(from).append(" → ").append(to);
        if (pn != null) {
            sb.append(" · пункт ").append(pn);
        }
        return sb.toString();
    }

    private static String schemeLabel(Integer key, Map<Integer, String> schemeNames) {
        if (key == null) {
            return "схема";
        }
        String nm = schemeNames.get(key);
        if (nm == null || nm.isBlank()) {
            return "схема " + key;
        }
        return nm.trim();
    }

    private static String token(String rest, int index) {
        String[] parts = rest.trim().split("\\s+");
        return index < parts.length ? parts[index] : "—";
    }

    private static Integer intAfter(String raw, String marker) {
        String text = textAfter(raw, marker);
        return parseInt(text);
    }

    private static Integer parseInt(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String digits = text.replaceAll("[^0-9-].*$", "");
        if (digits.isBlank() || "-".equals(digits)) {
            return null;
        }
        try {
            return Integer.valueOf(digits);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String textAfter(String raw, String marker) {
        int at = raw.indexOf(marker);
        if (at < 0) {
            return null;
        }
        String tail = raw.substring(at + marker.length()).trim();
        int sp = tail.indexOf(' ');
        return sp < 0 ? tail : tail.substring(0, sp);
    }

    private static String groupThousands(String digits) {
        StringBuilder sb = new StringBuilder();
        int n = digits.length();
        for (int i = 0; i < n; i++) {
            if (i > 0 && (n - i) % 3 == 0) {
                sb.append(' ');
            }
            sb.append(digits.charAt(i));
        }
        return sb.toString();
    }

    private static String formatTopCounts(Map<String, Integer> counts, int topN) {
        List<Map.Entry<String, Integer>> ranked = new ArrayList<>(counts.entrySet());
        ranked.sort(Comparator
                .<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparing(Map.Entry::getKey));
        int show = Math.min(topN, ranked.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < show; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            Map.Entry<String, Integer> e = ranked.get(i);
            sb.append(e.getKey()).append('×').append(e.getValue());
        }
        if (ranked.size() > show) {
            sb.append(" · … ещё ").append(ranked.size() - show);
        }
        return sb.toString();
    }
}
