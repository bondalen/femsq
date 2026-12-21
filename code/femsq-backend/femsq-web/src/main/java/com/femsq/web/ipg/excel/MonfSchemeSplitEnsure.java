package com.femsq.web.ipg.excel;

import com.femsq.database.model.IpgPn;
import com.femsq.database.model.IpgStPn;
import com.femsq.database.service.IpgLeavesService;
import com.femsq.database.util.FemsqMoney;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Logger;

/**
 * ProgPrep D / §6.11.7: обеспечить {@code ipgPn} на каждую схему ROOT-окон
 * (create + разнесение Sm донора пропорционально lim).
 *
 * <p>Донор: stub {@code sh=4}, иначе единственный пункт кода, иначе пункт с max |SmTtl|.
 * Stub, не входящий в needed, после переноса Sm обнуляется (sh остаётся 4 до отдельного
 * audit/cleanup — не удаляем, чтобы не рвать уже записанный UtPl).
 *
 * <p>Одно ROOT-окно и один денежный пункт на другой схеме (не stub): <b>переназначаем</b>
 * {@code ipgpSh} на схему окна, без create-клона и без удвоения Sm (§6.10.9.1).
 */
public final class MonfSchemeSplitEnsure {

    private static final Logger log = Logger.getLogger(MonfSchemeSplitEnsure.class.getName());

    /** Схема «Не определена» (Access / ADR 015). */
    public static final int STUB_SCHEME = 4;

    private MonfSchemeSplitEnsure() {
    }

    /**
     * Итог ensure по одной ИП.
     */
    public record Result(int created, int updated, int codesTouched, List<String> logLines) {
    }

    /**
     * Создаёт недостающие схемные пункты и перераспределяет Sm донора.
     *
     * @param ipgKey          ключ ИП
     * @param rootCandidates  ROOT-кандидаты D (уже отфильтрованные)
     * @param monfShToScheme  {@code iilmrSh → ipgsKey}
     * @param byCode          индекс пунктов (мутируется: replace lists после create/update)
     * @param leaves          сервис Leaves
     */
    public static Result ensure(
            int ipgKey,
            List<RootWindow> rootCandidates,
            Map<Integer, Integer> monfShToScheme,
            Map<String, List<IpgPn>> byCode,
            IpgLeavesService leaves) {
        Objects.requireNonNull(rootCandidates, "rootCandidates");
        Objects.requireNonNull(monfShToScheme, "monfShToScheme");
        Objects.requireNonNull(byCode, "byCode");
        Objects.requireNonNull(leaves, "leaves");

        Map<String, CodeGroup> groups = new LinkedHashMap<>();
        for (RootWindow w : rootCandidates) {
            if (w.code() == null || w.code().isBlank() || w.schemeKey() == null) {
                continue;
            }
            String code = w.code().trim();
            CodeGroup g = groups.computeIfAbsent(code, c -> new CodeGroup(c, w.cstAgPnKey()));
            if (g.cstAgPnKey == null && w.cstAgPnKey() != null) {
                g.cstAgPnKey = w.cstAgPnKey();
            }
            g.schemes.add(w.schemeKey());
            g.limByScheme.merge(
                    w.schemeKey(),
                    FemsqMoney.roundMln(FemsqMoney.nz(w.limYear())),
                    (a, b) -> FemsqMoney.roundMln(a.add(b)));
        }

        int created = 0;
        int updated = 0;
        int codesTouched = 0;
        List<String> lines = new ArrayList<>();

        for (CodeGroup g : groups.values()) {
            if (g.schemes.isEmpty()) {
                continue;
            }
            List<IpgPn> existing = new ArrayList<>(
                    byCode.getOrDefault(g.code, List.of()));
            Map<Integer, IpgPn> bySh = indexByScheme(existing);
            Set<Integer> missing = new LinkedHashSet<>();
            for (Integer sh : g.schemes) {
                if (!bySh.containsKey(sh)) {
                    missing.add(sh);
                }
            }
            // Один ROOT на уже существующую схему — ничего не делаем.
            if (missing.isEmpty() && g.schemes.size() <= 1) {
                continue;
            }
            // Несколько схем, все уже есть — только rebalance если один носитель нёс Σ?
            // Spike: rebalance только когда есть missing или единственный донор на ≥2 схем.
            boolean multiScheme = g.schemes.size() >= 2;
            if (missing.isEmpty() && !multiScheme) {
                continue;
            }
            if (missing.isEmpty() && multiScheme && existing.size() >= g.schemes.size()) {
                // Уже по пункту на схему — Sm не трогаем в этом spike.
                continue;
            }
            // Одно окно LdM, один пункт ИП на другой схеме: retarget, не клон Sm.
            if (!multiScheme && missing.size() == 1 && existing.size() == 1) {
                IpgPn only = existing.get(0);
                int neededSh = missing.iterator().next();
                if (only.ipgpSh() != STUB_SCHEME && only.ipgpSh() != neededSh) {
                    IpgPn retargeted = leaves.updatePn(
                            only.ipgpKey(),
                            only.ipgpNum(),
                            only.ipgpCstAgPn(),
                            neededSh,
                            only.ipgpSmTtl(), only.ipgpSmWrk(), only.ipgpSmEqu(), only.ipgpSmOth(),
                            only.ipgpSmAgFee(), only.ipgpCostAdjust(), only.ipgpSmReserv(),
                            only.ipgpTskCms());
                    replaceInIndex(byCode, g.code, only, retargeted);
                    updated++;
                    codesTouched++;
                    lines.add("split retarget " + g.code
                            + " pn=" + only.ipgpKey()
                            + " sh=" + only.ipgpSh() + "→" + neededSh);
                    log.info(() -> "scheme-retarget " + g.code + " pn=" + only.ipgpKey()
                            + " sh " + only.ipgpSh() + "→" + neededSh);
                    continue;
                }
            }

            IpgPn donor = pickDonor(existing, g.schemes);
            if (donor == null) {
                lines.add("split skip " + g.code + ": нет донора Sm для схем " + g.schemes);
                continue;
            }
            if (g.cstAgPnKey == null) {
                g.cstAgPnKey = donor.ipgpCstAgPn();
            }

            LinkedHashMap<Integer, BigDecimal> weights = new LinkedHashMap<>();
            for (Integer sh : g.schemes) {
                weights.put(sh, g.limByScheme.getOrDefault(sh, BigDecimal.ZERO));
            }
            List<MonfSchemeSmSplit.Share> shares = MonfSchemeSmSplit.allocate(
                    fromPn(donor), weights);
            if (shares.isEmpty()) {
                continue;
            }

            Map<Integer, MonfSchemeSmSplit.SmAxis> smBySh = new HashMap<>();
            for (MonfSchemeSmSplit.Share share : shares) {
                smBySh.put(share.schemeKey(), share.sm());
            }

            List<Integer> stKeys = leaves.listStPn(donor.ipgpKey()).stream()
                    .map(IpgStPn::ipgspSt)
                    .toList();

            boolean touched = false;
            for (MonfSchemeSmSplit.Share share : shares) {
                int scheme = share.schemeKey();
                MonfSchemeSmSplit.SmAxis sm = share.sm();
                IpgPn have = bySh.get(scheme);
                if (have != null) {
                    if (have.ipgpKey() == donor.ipgpKey()
                            || needsSmRewrite(have, sm)) {
                        IpgPn rewritten = leaves.updatePn(
                                have.ipgpKey(),
                                have.ipgpNum(),
                                have.ipgpCstAgPn(),
                                have.ipgpSh(),
                                sm.ttl(), sm.wrk(), sm.equ(), sm.oth(),
                                sm.agFee(), sm.costAdjust(), sm.reserv(),
                                have.ipgpTskCms());
                        replaceInIndex(byCode, g.code, have, rewritten);
                        bySh.put(scheme, rewritten);
                        updated++;
                        touched = true;
                    }
                    continue;
                }
                // № ИП = у донора (Excel годовой ИП); не строка LdM.
                IpgPn createdPn = leaves.createPn(
                        ipgKey,
                        donor.ipgpNum(),
                        g.cstAgPnKey,
                        scheme,
                        sm.ttl(), sm.wrk(), sm.equ(), sm.oth(),
                        sm.agFee(), sm.costAdjust(), sm.reserv(),
                        donor.ipgpTskCms());
                if (!stKeys.isEmpty()) {
                    leaves.setStPn(createdPn.ipgpKey(), stKeys);
                }
                byCode.computeIfAbsent(g.code, k -> new ArrayList<>()).add(createdPn);
                bySh.put(scheme, createdPn);
                created++;
                touched = true;
                lines.add("split create " + g.code + " sh=" + scheme
                        + " pn=" + createdPn.ipgpKey()
                        + " num=" + donor.ipgpNum()
                        + " SmTtl=" + plain(sm.ttl())
                        + " limW=" + plain(share.limWeight()));
            }

            // Stub-донор вне needed: обнулить Sm, не удалять (UtPl мог ссылаться).
            if (donor.ipgpSh() == STUB_SCHEME && !g.schemes.contains(STUB_SCHEME)) {
                MonfSchemeSmSplit.SmAxis z = zeroSm();
                IpgPn cleared = leaves.updatePn(
                        donor.ipgpKey(),
                        donor.ipgpNum(),
                        donor.ipgpCstAgPn(),
                        donor.ipgpSh(),
                        z.ttl(), z.wrk(), z.equ(), z.oth(),
                        z.agFee(), z.costAdjust(), z.reserv(),
                        donor.ipgpTskCms());
                replaceInIndex(byCode, g.code, donor, cleared);
                updated++;
                touched = true;
                lines.add("split stub-clear " + g.code + " pn=" + donor.ipgpKey());
            }

            if (touched) {
                codesTouched++;
                log.info(() -> "scheme-split " + g.code + " donorPn=" + donor.ipgpKey()
                        + " schemes=" + g.schemes + " missingWas=" + missing);
            }
        }

        return new Result(created, updated, codesTouched, List.copyOf(lines));
    }

    /**
     * ROOT-окно для ensure (код × схема × lim).
     */
    public record RootWindow(
            String code,
            Integer cstAgPnKey,
            Integer schemeKey,
            BigDecimal limYear) {
    }

    private static final class CodeGroup {
        final String code;
        Integer cstAgPnKey;
        final Set<Integer> schemes = new LinkedHashSet<>();
        final Map<Integer, BigDecimal> limByScheme = new LinkedHashMap<>();

        CodeGroup(String code, Integer cstAgPnKey) {
            this.code = code;
            this.cstAgPnKey = cstAgPnKey;
        }
    }

    private static Map<Integer, IpgPn> indexByScheme(List<IpgPn> existing) {
        Map<Integer, IpgPn> map = new HashMap<>();
        for (IpgPn pn : existing) {
            map.putIfAbsent(pn.ipgpSh(), pn);
        }
        return map;
    }

    /**
     * Донор Sm: stub → единственный → max |SmTtl| (при равенстве — схема из needed).
     */
    static IpgPn pickDonor(List<IpgPn> existing, Set<Integer> neededSchemes) {
        if (existing == null || existing.isEmpty()) {
            return null;
        }
        for (IpgPn pn : existing) {
            if (pn.ipgpSh() == STUB_SCHEME) {
                return pn;
            }
        }
        if (existing.size() == 1) {
            return existing.get(0);
        }
        IpgPn best = null;
        BigDecimal bestAbs = null;
        for (IpgPn pn : existing) {
            BigDecimal abs = FemsqMoney.nz(pn.ipgpSmTtl()).abs();
            if (best == null || abs.compareTo(bestAbs) > 0) {
                best = pn;
                bestAbs = abs;
                continue;
            }
            if (bestAbs != null && abs.compareTo(bestAbs) == 0
                    && neededSchemes != null
                    && neededSchemes.contains(pn.ipgpSh())
                    && !neededSchemes.contains(best.ipgpSh())) {
                best = pn;
            }
        }
        return best;
    }

    private static MonfSchemeSmSplit.SmAxis fromPn(IpgPn pn) {
        return new MonfSchemeSmSplit.SmAxis(
                pn.ipgpSmTtl(), pn.ipgpSmWrk(), pn.ipgpSmEqu(), pn.ipgpSmOth(),
                pn.ipgpSmAgFee(), pn.ipgpCostAdjust(), pn.ipgpSmReserv());
    }

    private static MonfSchemeSmSplit.SmAxis zeroSm() {
        BigDecimal z = BigDecimal.ZERO.setScale(FemsqMoney.SCALE_MLN);
        return new MonfSchemeSmSplit.SmAxis(z, z, z, z, z, z, z);
    }

    private static boolean needsSmRewrite(IpgPn have, MonfSchemeSmSplit.SmAxis sm) {
        return cmp(have.ipgpSmTtl(), sm.ttl()) != 0
                || cmp(have.ipgpSmWrk(), sm.wrk()) != 0
                || cmp(have.ipgpSmEqu(), sm.equ()) != 0
                || cmp(have.ipgpSmOth(), sm.oth()) != 0;
    }

    private static int cmp(BigDecimal a, BigDecimal b) {
        return FemsqMoney.roundMln(FemsqMoney.nz(a))
                .compareTo(FemsqMoney.roundMln(FemsqMoney.nz(b)));
    }

    private static void replaceInIndex(
            Map<String, List<IpgPn>> byCode, String code, IpgPn oldPn, IpgPn newPn) {
        List<IpgPn> list = byCode.computeIfAbsent(code, k -> new ArrayList<>());
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).ipgpKey() == oldPn.ipgpKey()) {
                list.set(i, newPn);
                return;
            }
        }
        list.add(newPn);
    }

    private static String plain(BigDecimal v) {
        BigDecimal r = FemsqMoney.roundMln(v);
        return r == null ? "—" : r.stripTrailingZeros().toPlainString();
    }
}
