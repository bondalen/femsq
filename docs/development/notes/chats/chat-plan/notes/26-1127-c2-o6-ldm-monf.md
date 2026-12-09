# C2 §6 — LdM / Monf: уточнение планов из Excel (G2)

**Дата:** 2026-11-27 · **Задача:** 0081 · **План:** §6  
**Статус:** 🔶 §6.1–6.9.1 ✅ · **§6.9.2** ☐ UI-smoke A+B · next prep/browser / хвост §6.9 / §7  
**Контракт O1 (имена):** [excel-load §1–2 / §6](./26-1124-c2-o1-excel-load-contract.md)  
**Access map:** [template-study §Access LdM](./26-1127-c2-o2-utpl-template-study.md#access-ldm-какие-поля-excel-реально-читаются-2026-11-27)  
**O2 UI (ручной):** [utpl-lmmn-42](./26-1127-c2-o2-utpl-lmmn-42.md)  
**Образцы Excel:** `/mnt/nb-win-share/femsq/excel/2026-1127/ipg-utpl-26-III/`  
**Граф декомпозиции (доработка):** [26-1130-c2-ldm-decomp-graph.md](./26-1130-c2-ldm-decomp-graph.md) · ключ матча Excel↔ipgPn → [§6 стройка по схеме](./26-1130-c2-ldm-decomp-graph.md#6-паспорт-стройка-по-схеме-)

---

## 1. Цель

Аналог Access `Form_ipg>LdM_t`: помесячный Excel агента → `ipgUtPl` / широкие `ipgUtPlP` (семантика **212**) + сравнение сумм с `ipgpSmTtl`/`ipgPnLim`.  
**Не** годовая ИП (O1). Группа планов — только на цепи (`ipgcr*UtPlGr`).

---

## 2. Access → FEMSQ (migrate)

| Access | FEMSQ | Решение |
|--------|-------|---------|
| `ipgLdM` сессия | `impIpgLoad` (уже есть) или контекст ИП | **U** — переиспользовать load ИП |
| `ipgLdM_f` файл | **`impIpgLoadMonf`** | **P** — новая таблица |
| `ipgLdm_fSh` диапазоны схем | дети Monf (позже) | **P** §6.5 |
| `ipgLdm_fShCst` найденные объекты | staging parse (позже) | **P** §6.5–6.6 |
| Write `ipgUtPlP` M/Q/Lim (212) | тот же + sync LmMn@212 через O2 util | **P+U** §6.6 |
| C@195/172/187 из Excel | вне Access LdM | **X** — UI O2 / будущий парсер PART |
| Филиал | не читается | **X** (013) |
| `ipgLdM*_rslt*` / compare | отчёт G-ip / Sm vs Lim | ✅ §6.7 `compareImpIpgLoadMonf` |
| `impNewSumCompare` (цепь) | отдельно | **A**/backlog |
| VBA Filter / COM Excel | Apache POI + конфиг якорей | **U** |

**MVP write-path (когда §6.6):** TOTAL@212 → `UtPlP` + `upsert` LmMn@212 (AggAxis/FemsqMoney). PART C — не из LdM.

---

## 3. WBS

| # | Шаг | Статус |
|---|-----|--------|
| 6.1 | Inventory Access + migrate | ✅ |
| 6.2 | Контракт Monf + non-goals | ✅ (этот note) |
| 6.3 | DDL `ags.impIpgLoadMonf` (DEV + MSSQL2012) | ✅ noM6 `OBJECT_ID=205217223` |
| 6.4 | GraphQL CRUD Monf + UI вкладка «Загрузка ут. планов» | ✅ smoke create/update/delete |
| 6.5 | Parse skeleton (якоря/лист/quarter) → staging | ✅ 014 smoke |
| 6.6 | Apply → UtPlP + LmMn@212 | ✅ 014 smoke 32/32 |
| 6.6.1 | Схема блоков шаблона/агентов (граф stubs) | ✅ 2026-12-02 |
| 6.6.2 | Алгоритм table→DB (design gate) | ✅ [table-to-db](./26-1202-c2-ldm-table-to-db.md) |
| 6.6.3 | DDL staging импорта (DEV + MSSQL2012) | ✅ noM6 Sh=`525218363` Row=`637218762`; SQL `26-1202-imp-ipg-load-monf-staging/` |
| 6.6.4 | ProgPrep A–F: persist + id | ✅ 014 monf=2: 301 rows, ROOT ipgPn 32/32, orphans 0 |
| 6.6.5 | ProgPrep G: двоящуры (ADR 013) | ✅ E og + G merge; unit 3/3; short P→ogNmF = оператор |
| 6.6.6 | ProgPrep H: FemsqMoney + AggAxis | ✅ ось T; unit 11+3; MVP без PART C |
| 6.6.7 | Set-based MERGE UtPlP + LmMn@212 | ✅ selector + applyTotalMonths212; dual→max lim |
| 6.6.8 | Smoke 014, затем 051 | ✅ 014:16/16 limMatch; 051 slice:7/7 |
| 6.7 | Sum compare / G-ip | ✅ `compareImpIpgLoadMonf`; 014 T/Ex 16 G-ip 0 |
| 6.8 | HTML-лог + polish UI | ✅ spans → iilmResults; UI ProgPrep/Compare + «Ход» |
| 6.9 | PART C / F write / … | ✅ **6.9.1–6.9.3** (stCost / UI-smoke / филиалы) |
| 6.10 | Операторский accept UI | 🔶 [610](./26-1203-c2-ldm-610-operator-ui-accept.md) · next 6.10.2 |
| 6.11 | Покрытие Rslt (A/lazy) | 🔶 контракт ✅ [611](./26-1203-c2-ldm-611-coverage-rslt.md) · не блокер 6.10 |

---

## 4. `ags.impIpgLoadMonf` (каркас)

| Колонка | Смысл |
|---------|--------|
| `iilmKey` | PK |
| `iilmLoad` | FK → `impIpgLoad` |
| `iilmUtPl` | FK → `ipgUtPl` (nullable до привязки) |
| `iilmNm` | имя |
| `iilmFilePath` | путь Excel |
| `iilmSheet` | лист |
| `iilmLimColumn` | якорь Find текста колонки лимита |
| `iilmQuarter` | 1=16 чисел (Q+M), 0=12 M |
| `iilmSumFirst` | смещение первой суммы от колонки лимита |
| `iilmNote` | заметка |
| `iilmCreated` | дата |
| `iilmResults` | HTML-лог (как `iilResults`) |

SQL: `docs/development/notes/sql/26-1127-imp-ipg-load-monf/`

**Код:** `JdbcImpIpgLoadMonfDao` · `ImpIpgLoadMonfService` · `ImpIpgLoadMonfGraphqlController` · FE `imp-ipg-load-monf-api.ts` / store / вкладка `load-utpl`.

**GraphQL:** `impIpgLoadMonfs` / `impIpgLoadMonfsByLoad` / `create|update|deleteImpIpgLoadMonf`.

**Smoke CRUD (2026-11-27, noM6):** create id=1 @load=11 → update → delete → recreate id=2 «LdM demo 014».

---

## 4.1 §6.5 Parse skeleton

**Код:** `IpgMonfExcelParser` · `ImpIpgLoadMonfParseService` · mutation `parseImpIpgLoadMonf` · UI «Разобрать».

Якоря Access: код (`Код стройки`/…) + `limColumn` (подстрока) + `quarter`/`sumFirst`; маска `NNN-NNNNNNN`; отсев имён ∈ `ipgCostItsNmAll`; Round(8).

**As-is MVP (исторический smoke):** staging **только в ответе** (+ HTML → `iilmResults`); без apply / без `fSh`.

**To-be (зафиксировано 2026-12-08, §6.10 note §4.4–4.5):** «Разобрать» = **gate окон** → ∈ fSh → **persist** `impIpgLoadMonfRow` (+ хвост `impIpgLoadMonfRowRev`); без auto-Sh; без отсева costIts; без lim=0/OBJ. ProgPrep сужается (persist/fSh и идентификация C — разные этапы).

**Smoke 014** (`2026_sql`, limColumn=`по итогам`, sumFirst=2, quarter=true):  
codeCol=6 · limCol=11 · **hits=301 · loaded=32 · skipped=269** (as-is без fSh; после to-be — цифры в пределах окон оператора).

---

## 5. Non-goals (сейчас)

- Полный POI-парсер всех агентов 014/051/060 (051 flat / 060 — позже)  
- Авторазнесение C@stCost из Excel  
- ПИР-файл · филиал multi · `копейки`  
- 20×`801/901/905` (вне скоупа)  
- ~~Persist staging-таблица (достаточно ответа до §6.6)~~ — **снято**: to-be Parse пишет staging (§6.10 note §4.4)

---

## 4.2 §6.6 Apply

**Код:** `ImpIpgLoadMonfApplyService` · `IpgUtPlService.applyTotalMonths212` · mutation `applyImpIpgLoadMonf` · UI «Проверить»/«Применить».

Матч → узел графа **`стройка по схеме`**: Access `(ipg, cstAgPn, ipgpSmTtl = lim года Excel)` при `Count=1`; схема окна — не в ключе ([паспорт](./26-1130-c2-ldm-decomp-graph.md#6-паспорт-стройка-по-схеме-)).  
FEMSQ: тот же ключ + fallback **уникальный код на ИП** (Excel limYear ≠ `ipgpSmTtl` типично). Пишет только **212** (PART C не из LdM); wide M/Q/Lim; AggAxis STRUCT.

**Smoke:** utPl=205 @ipg=30 · dryRun 32/32 · apply 32/32 · UtPlP=16 · LmMn@212=106. Повтор кода в Excel → last-write-wins на один `ipgPn` (без `fSh`).

---

## 6. Next

**§6.6.3 ✅** — DDL `impIpgLoadMonfSh`/`Row` на noM6 + тонкий GraphQL CRUD. SQL: `docs/development/notes/sql/26-1202-imp-ipg-load-monf-staging/`.

**§6.6.4 ✅** — ProgPrep A–F: `progPrepImpIpgLoadMonf` → persist mask-hits ∈ fSh + stamps B/C/D; F=orphans. Smoke 014: ROOT ipgPn **32/32**.

**§6.6.5 ✅** — E: колонка «Филиал» → exact `ogNmF_allVariantsNoRepeat` (0/>1 → лог); G: `MonfDualBranchMerger` (max limYear, tie=excelRow). Краткие метки 051 (`Северо-Запад`) без правки Excel/ogNmF не резолвятся — зона оператора ([decomp §7](./26-1130-c2-ldm-decomp-graph.md#7-паспорт-стройка-по-схеме-по-филиалу-агента-)).

**§6.6.6 ✅** — ProgPrep H: `AggAxis.reconcileYearMonthsMln` (Q δ→M12 / A→год / A-hard→blockHard) + `MonfStagingMoneyNormalizer` на write-кандидатах; Q пересчёт из месяцев; без PART C.

**§6.6.7 ✅** — MERGE: `applyImpIpgLoadMonf` читает staging (после ProgPrep); `MonfStagingWriteSelector` (blockHard/merged skip; dual same `ipgPn` → max limYear); запись `applyTotalMonths212`. 014: 32 кандидата → 16 writers (АД/ИД dual).

**§6.6.8 ✅** — Smoke:
- **014** monf=2 / utPl=205: ProgPrep H fixed=8; MERGE dry 32→16; write **16/16** limMatch; LmMn@212=106. Fix: `List.of` NPE на null Q/M.
- **051** monf=3 / utPl=206 (slice fSh 30–200 + 5780–5820 + 10100–10150): limColumn=`Лимит КВ` (не `по итогам` — ловит title); alias ogNmF `Северо-Запад`; ProgPrep 9 ROOT; MERGE **7/7** (dual 2384/2669 → max lim). G multi=0 в срезе (метки АД=ИД). Полный Свод без узких fSh — слишком тяжёл (12k hits).

**§6.7 ✅** — `compareImpIpgLoadMonf`: Access Sm−UtPlLim + ось T (Σ LmMn@212≟UtPlLim) + G-ip (ΣM≟Sm, диагностика). Smoke 014: T/Ex **16/16**, G-ip **0/16** (частичный Excel vs годовой Sm — ожидаемо). 051 slice: T/Ex **7/7**, G-ip 5/7.

**§6.8 ✅** — HTML-лог как у годовой ИП: `ImpIpgLoadLogContext` spans (scopes PROGPREP/MERGE/COMPARE + коды MONF_*) → `iilmResults` (Monf: replace L0, не append как годовая). UI: toolbar Разобрать→Подготовить→Проверить/Применить→Сравнить; панель «Ход». **Канон деревьев:** [hod-log-catalog](./26-1209-c2-ldm-hod-log-catalog.md). Unit log context 5/5.

**ProgPrep B (эволюирует):** global exact-match → **AGG ∩ filter** ([agg-cost-b](./26-1209-c2-ldm-agg-cost-b.md) design gate ✅ 2026-12-09; impl ☐).

**§6.9.1 ✅** — полная загрузка stCost + фильтр ALL/TRIPLET/CUSTOM: block bounds, binder, `applyMonthsAtStc`, compare PART/ось C. Smoke: 014 TRIPLET T/PART/C **16/48/16**; 051 slice T/PART **7/12** (C 3/6); ALL dryRun — 18 distinct PART stc. Note: [26-1202-c2-ldm-69-stcost-part](./26-1202-c2-ldm-69-stcost-part.md).

**§6.9.2** ☐ — UI-smoke A (LdM) + B (грид «Планы») в Cursor browser: [26-1202-c2-ldm-692-ui-smoke-ab](./26-1202-c2-ldm-692-ui-smoke-ab.md).

Далее: **§6.9.2** → хвост **§6.9** (facet F/W, …) / **§7** RA.
