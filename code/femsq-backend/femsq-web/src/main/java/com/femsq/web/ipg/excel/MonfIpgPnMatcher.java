package com.femsq.web.ipg.excel;

import com.femsq.database.model.IpgPn;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Сопоставление Monf-строки с {@code ipgPn} (код+схема+SmTtl).
 *
 * <p>Общий блок для ProgPrep привязки пунктов (§6.6.4 / §6.6.9.13.6 / §6.11.7).
 * При {@code schemeKey != null} кандидаты ограничиваются {@code ipgpSh}.
 * Допуск матча по деньгам = <strong>0</strong> после {@code roundMln}.
 * Fallback «unique при lim≠Sm» запрещён (δ≠0 → очередь сверки, без тихой привязки).
 */
public final class MonfIpgPnMatcher {

    private MonfIpgPnMatcher() {
    }

    /** Причина отказа в привязке стройки к пункту ИП. */
    public enum MissKind {
        /** Лимит Excel не равен сумме пункта. */
        SM_MISMATCH,
        /** Несколько пунктов с той же суммой. */
        AMBIGUOUS,
        /** Код есть, пункта этой схемы нет. */
        NO_SCHEME,
        /** Кода нет в инвестиционной программе. */
        NO_CODE
    }

    /**
     * Отказ привязки одной ROOT-строки.
     *
     * @param kind            причина
     * @param candidateCount  пунктов-кандидатов после фильтра схемы
     * @param sole            единственный кандидат, если он один
     */
    public record Miss(MissKind kind, int candidateCount, IpgPn sole) {
    }

    /**
     * Исход матча: успех либо причина отказа.
     */
    public record Attempt(Match match, Miss miss) {
        /** Успешная привязка. */
        public boolean matched() {
            return match != null;
        }
    }

    /**
     * Индекс пунктов ИП по коду САК.
     */
    public static Map<String, List<IpgPn>> indexByCode(List<IpgPn> points) {
        Map<String, List<IpgPn>> map = new HashMap<>();
        for (IpgPn pn : points) {
            String code = pn.cstAgPnCode();
            if (code == null || code.isBlank()) {
                continue;
            }
            map.computeIfAbsent(code.trim(), key -> new ArrayList<>()).add(pn);
        }
        return map;
    }

    /**
     * Результат матча одной строки.
     */
    public record Match(IpgPn pn, String mode) {
    }

    /**
     * Матч без схемы (legacy): только код+SmTtl (δ=0).
     *
     * @return матч или null (unmatched / ambiguous — причина в {@code problems})
     */
    public static Match match(
            String code,
            BigDecimal limYear,
            Map<String, List<IpgPn>> byCode,
            String rowLabel,
            List<String> problems) {
        return match(code, null, limYear, byCode, rowLabel, problems);
    }

    /**
     * Матч: при схеме — только {@code ipgpSh==schemeKey}; иначе legacy.
     *
     * <p>Единственный путь успеха: {@code limYear ≡ ipgpSmTtl} после roundMln (ровно один
     * кандидат). Unique при δ≠0 не штампует (§6.6.9.13.6).
     *
     * @param schemeKey {@code ipgsKey} окна Monf или {@code null}
     * @return матч или null
     */
    public static Match match(
            String code,
            Integer schemeKey,
            BigDecimal limYear,
            Map<String, List<IpgPn>> byCode,
            String rowLabel,
            List<String> problems) {
        BigDecimal lim = FemsqMoney.roundMln(limYear);
        List<IpgPn> all = byCode.getOrDefault(code == null ? "" : code.trim(), List.of());
        List<IpgPn> candidates = filterByScheme(all, schemeKey);
        String schemeTag = schemeKey == null ? "" : " sh=" + schemeKey;

        Attempt attempt = classify(lim, all, candidates, schemeKey);
        if (attempt.matched()) {
            return attempt.match();
        }
        if (problems != null) {
            problems.add(missProblemLine(rowLabel, schemeTag, lim, attempt.miss(), all.size()));
        }
        return null;
    }

    /**
     * Матч с причиной отказа — для читаемого «Хода».
     *
     * @param schemeKey {@code ipgsKey} окна Monf или {@code null}
     */
    public static Attempt attempt(
            String code,
            Integer schemeKey,
            BigDecimal limYear,
            Map<String, List<IpgPn>> byCode) {
        BigDecimal lim = FemsqMoney.roundMln(limYear);
        List<IpgPn> all = byCode.getOrDefault(code == null ? "" : code.trim(), List.of());
        List<IpgPn> candidates = filterByScheme(all, schemeKey);
        return classify(lim, all, candidates, schemeKey);
    }

    private static Attempt classify(
            BigDecimal lim,
            List<IpgPn> all,
            List<IpgPn> candidates,
            Integer schemeKey) {
        List<IpgPn> byLim = new ArrayList<>();
        for (IpgPn pn : candidates) {
            if (moneyEquals(lim, pn.ipgpSmTtl())) {
                byLim.add(pn);
            }
        }
        if (byLim.size() == 1) {
            return new Attempt(
                    new Match(byLim.get(0), schemeKey == null ? "код+SmTtl" : "код+схема+SmTtl"),
                    null);
        }
        if (byLim.size() > 1) {
            return new Attempt(null, new Miss(MissKind.AMBIGUOUS, byLim.size(), null));
        }
        if (candidates.isEmpty()) {
            MissKind kind = (schemeKey != null && !all.isEmpty())
                    ? MissKind.NO_SCHEME
                    : MissKind.NO_CODE;
            return new Attempt(null, new Miss(kind, all.size(), null));
        }
        IpgPn sole = candidates.size() == 1 ? candidates.get(0) : null;
        return new Attempt(null, new Miss(MissKind.SM_MISMATCH, candidates.size(), sole));
    }

    private static String missProblemLine(
            String rowLabel,
            String schemeTag,
            BigDecimal lim,
            Miss miss,
            int allCount) {
        String head = rowLabel + schemeTag + " lim=" + plain(lim) + ": ";
        return switch (miss.kind()) {
            case AMBIGUOUS -> head + miss.candidateCount() + " пунктов с той же суммой";
            case NO_SCHEME -> head + "нет пункта этой схемы (есть " + allCount + " на других схемах)";
            case NO_CODE -> head + "нет пункта с этим кодом";
            case SM_MISMATCH -> head + miss.candidateCount()
                    + " пунктов по коду, сумма не совпала";
        };
    }

    private static List<IpgPn> filterByScheme(List<IpgPn> all, Integer schemeKey) {
        if (schemeKey == null) {
            return all;
        }
        List<IpgPn> filtered = new ArrayList<>();
        for (IpgPn pn : all) {
            if (pn.ipgpSh() == schemeKey) {
                filtered.add(pn);
            }
        }
        return filtered;
    }

    private static boolean moneyEquals(BigDecimal a, BigDecimal b) {
        BigDecimal left = FemsqMoney.roundMln(a);
        BigDecimal right = FemsqMoney.roundMln(b);
        if (left == null && right == null) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return left.compareTo(right) == 0;
    }

    private static String plain(BigDecimal value) {
        return value == null ? "—" : value.toPlainString();
    }
}
