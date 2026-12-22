# C2 §6.9.1 — полная загрузка stCost с фильтрацией (контракт)

**Дата:** 2026-12-02 · **План:** [chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md) · **Опора:** [decomp §8](./26-1130-c2-ldm-decomp-graph.md#8-происхождение-cost-под-стройка-по-схеме-ta) · [table-to-db](./26-1202-c2-ldm-table-to-db.md)

**Статус:** ✅ **6.9.1 закрыт** (2026-12-02) — compare PART/ось C + smoke 014/051 + ALL глубже тройки · next **[§6.9.2 UI A+B](./26-1202-c2-ldm-692-ui-smoke-ab.md)**

---

## 1. Цель

Грузить из Excel LdM **все** однозначно опознанные пункты `stCost` (`stcKey` ∈ выбранной `stNet` type=2) внутри блока ROOT АД/ИД, с возможностью **сузить** перечень через UI (в т.ч. пресет тройки `212 = 195 + 172 + 187`).

## 2. Решения (зафиксировано)

| Вопрос | Решение |
|--------|---------|
| Default без фильтра | **ALL** — все loadable `stcKey` с stamp + суммами в блоке |
| Пресет «Тройка» | whitelist PART `{195, 172, 187}`; **ROOT@212 пишется всегда** |
| Пустой / null профиль | = **ALL** |
| СМР(195) vs Подрядные(182) | exact name → свой `stcKey`; загрузчик **не** сливает в 195 |
| Cost вне `[blockStart, blockEnd]` ROOT | не write; лог orphan |
| 0/>1 ROOT на строку / ambiguous stc | WARNING в лог; не write |
| Сироты `stCost` вне дерева | до ALL — инвентарь и чистка без сумм ([orphan](./26-1222-c2-stcost-orphan-cleanup.md); прод — `sql-server-deployment-rules.md` §6) |
| Фильтр | **сервер обязателен**; UI — редактор профиля сессии Monf |
| `applyTotalMonths212` | **не** обнуляет 195/172/187 (иначе PART сразу стирается) |
| Non-goals 6.9.1 | facet 〔F〕/〔W〕, подрядчики, multi-branch на LmMn, 060/ПИР-боковик, `cstAgPnBranch` |

## 3. WBS

| Шаг | Содержание | Статус |
|-----|------------|--------|
| **6.9.1.1** | Контракт / non-goals / DoD (этот note) | ✅ |
| **6.9.1.2** | Блок ROOT: заполнение `blockStart`/`blockEnd` | ✅ `MonfBlockBoundsAssigner` |
| **6.9.1.3** | Реестр loadable `stcKey` (дерево stNet) | ✅ `monfLoadableStCosts` |
| **6.9.1.4** | Профиль фильтра на `impIpgLoadMonf` (`iilmStcFilter`) | ✅ DDL + mutation |
| **6.9.1.5** | ProgPrep: COST→ROOT + filter → `COST` / `COST_FILTERED` | ✅ `MonfCostPartBinder` |
| **6.9.1.6** | Политика write 212 vs PART (+ без clear PART) | ✅ `applyTotalMonths212` не clear |
| **6.9.1.7** | MERGE selector PART + `applyMonthsAtStc` | ✅ |
| **6.9.1.8** | Compare: PART / ось C (минимум) | ✅ `partCount`/`partOk`/`axisC*` + лог |
| **6.9.1.9** | UI: пресеты ALL / Тройка / CUSTOM | ✅ MVP ALL/TRIPLET (CUSTOM later) |
| **6.9.1.10** | Smoke 014/051 + регрессия dual@212 | ✅ см. §6 |

## 4. Профиль `iilmStcFilter`

Строка (nvarchar):

| Значение | Смысл |
|----------|--------|
| `null` / `ALL` | все loadable |
| `TRIPLET` | PART ∈ {195,172,187} |
| `CUSTOM:195,172,182` | явный список `stcKey` |

212 в списке CUSTOM игнорируется для PART (корень пишется отдельно).

## 5. DoD §6.9.1

1. ProgPrep проставляет интервалы блоков и привязывает COST к `ipgpKey` ROOT. ✅  
2. Apply пишет LmMn@`stcKey` для kept PART + ROOT@212. ✅  
3. UI/API: пресет ALL и TRIPLET работают; CUSTOM сохраняется на сессии. ✅ MVP  
4. Smoke: 014/051 slice — 212 без регресса; TRIPLET даёт 195/172/187; ALL глубже тройки. ✅  
5. Unit: block bounds, filter parse, selector PART. ✅ (11/11)

## 6. Smoke 2026-12-02 (noM6)

| Кейс | Apply / Compare |
|------|-----------------|
| **014** monf=2 utPl=205 **TRIPLET** | ROOT 16/16; dual skip 16; **T/Ex 16/16**; G-ip 0/16; **PART 48/48**; **axisC 16/16** |
| **051** monf=3 utPl=206 **TRIPLET** slice | ROOT 7/7; dual skip 2; **T/Ex 7/7**; G-ip 5/7; **PART 12/12**; axisC 3/6 (BLOCK на части строк — Excel PART≠212, write PART ок) |
| **014 ALL** dryRun | staging PART **18** distinct `stc` · beyond-triplet **210** строк (vs TRIPLET 54) — глубже тройки |

`MonfStcFilterProfile.serialize(CUSTOM)` — стабильный sort ключей.
