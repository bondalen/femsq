# C2 §6.11 — Покрытие LdM (Rslt) vs Access: контракт

**Дата:** 2026-12-03 · **Задача:** 0081 · **План:** [chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md) §6.11  
**Опора:** [LdM Monf](./26-1127-c2-o6-ldm-monf.md) · [decomp](./26-1130-c2-ldm-decomp-graph.md) · Access `ipgLdMnRslt*` / `ipg>LdM_t>Rslt*`  
**Связь:** §6.7 `compareImpIpgLoadMonf` остаётся **per-Monf** (после Apply); §6.11 — **сессионный** обзор покрытия UtPlP ↔ Monf (аналог Access Rslt / RsltGr).

**Статус:** ✅ MVP закрыт — контракт ✅ · **6.11.1–.3 MVP ✅** · **6.11.4 ✅** (.4.1–.4) · **6.11.5–.8 ✅** · multi-Monf lim (полная) отложена  
**ADR:** [015](../../../../../project/decisions/015-ldm-scheme-split-coverage-agsh.md) · [scheme-split](./26-1216-c2-ldm-scheme-split.md)

---

## 0. Решение (зафиксировано 2026-12-03)

| # | Решение | Деталь |
|---|---------|--------|
| 1 | **Вариант A** | Покрытие = **все** `ipgPn` выбранной ИП / загрузки vs UtPlP в сессии Monf (не только строки staging текущего Parse) |
| 2 | **Lazy load** | Не грузить матрицу при открытии вкладки LdM / Form_Load; запрос **по действию** оператора («Покрытие» / выбор Monf+фильтры) |
| 3 | **Зерно + agg** | Одно зерно с сервера → `GROUP BY` / свёртка на клиенте (не N запросов на уровни дерева) |
| 4 | **UI-фильтр** | По умолчанию: расхождения / без UtPl / без lim; полный список — по переключателю |
| 5 | **Индексы** | Перед нагрузкой — проверить/добавить индексы под `(ipg, utPl, ipgPn)` / зерно compare (шаг 6.11.1) |
| 6 | **Multi-Monf lim** | Правило при нескольких Monf на одну UtPl — **TBD** (не выдумывать в MVP; зафиксировать в 6.11.0→доработка или ADR) |
| 7 | **Perf vs Access** | Цель: не хуже Access на типичной ИП (~600–700 pn); paging / POINT при необходимости |
| 8 | **Не блокер §6.10** | Операторский accept UI идёт своим курсом; §6.11 — отдельный хвост WBS |

---

## 1. Цель

Дать оператору в FEMSQ экран/панель **«Покрытие / Rslt»** на вкладке LdM:

- какие пункты ИП **есть** в UtPlP выбранной сессии Monf (и с какими лимитами/суммами по осям, где нужно);
- какие **отсутствуют** или **расходятся** с ожиданием сессии;
- аналог смысла Access nested Rslt / RsltGr **без** копирования Form_Load и без полного дерева Access.

**Не цель MVP:** замена §6.7 compare после Apply; полный паритет всех Access subforms; write-path из Rslt.

---

## 2. Контур

| Артефакт | Значение |
|----------|----------|
| БД | `FishEye_prod_noM6` |
| ИП smoke | ipg≈30 · load≈11 · sql_iii |
| Monf | 014≈2 / 051≈3 (и далее 060 после §6.10) |
| Транспорт | **GraphQL only** (домен) |
| Деньги | R-MONEY-AGG · `FemsqMoney` / UI `formatMln` |

---

## 3. DoD

1. Контракт (этот note) согласован и отражён в плане §6.11.  
2. GraphQL query покрытия по Monf (вариант A) + lazy.  
3. UI: кнопка/панель на LdM; фильтр расхождений по умолчанию.  
4. Smoke 014 (и по возможности 051): время ответа приемлемо; нет N+1.  
5. Multi-Monf lim: либо явное правило, либо documented TBD + safe default (не суммировать наугад).

---

## 4. WBS

| Шаг | Содержание | Статус |
|-----|------------|--------|
| **6.11.0** | Контракт / A / lazy / grain / non-goals (этот note) | ✅ 2026-12-03 |
| **6.11.1** | Индексы + план запроса (зерно) на noM6 | ✅ 2026-12-15 · `IX_ipgUtPlP_Pl_IpgPn` + UK `(ipgPn,pl,subAg)` |
| **6.11.2** | GraphQL query покрытия (Monf → ipgPn × UtPlP) | ✅ 2026-12-15 · `impIpgLoadMonfCoverage` |
| **6.11.3** | UI панель «Покрытие» + фильтр + lazy | ✅ 2026-12-15 · кнопка + «только проблемы» |
| **6.11.4** | Smoke 014/051 + фиксация; хвост multi-Monf | ✅ **.4.1–.4** 2026-12-17 · N_excel 051 **414** · 014 smoke **6**/6 · switch UtPl #209↔#206 · полная multi-Monf lim → бэклог |
| **6.11.5** | Оси T/C + `sitePass` в зерне покрытия | ✅ 2026-12-15 · pass = **`== 0`** после `roundMln`; UI колонки + фильтр «без зачёта»; матрица статья×месяц — §6.7.x |
| **6.11.6** | Сводка **агент × схема** (аналог Access `ipgLdMnRsltGrAgSh` / `ipgLdM_rsltGrSchAg`) + контроль остатка **`ipgpSh=4`** на вкладке «Покрытие» | ✅ 2026-12-16 · GQL `agShRows` / stub* · UI «Агент×схема» · ADR 015 |
| **6.11.7** | LdM **split** stub/`sh=4` → реальные схемы при Apply (эталон 2384/2669) | ✅ 2026-12-16 · [scheme-split](./26-1216-c2-ldm-scheme-split.md) |
| **6.11.8** | Типизированный фильтр (оператор+поле) + дерево агент→схема | ✅ 2026-12-21 · [6118](./26-1221-c2-ldm-6118-coverage-filter-tree.md) |

### 6.11.4 re-smoke 051 (2026-12-15, после cost-role fix)

| Шаг | Результат |
|-----|-----------|
| Prep | ROOT=414 · COST=988 · COST_FILTERED≈3223 · PENDING=3 · cost-named ROOT=0 |
| Apply (до fix sticky) | 55/56 · blockHard≈358 |
| Apply (после сброса sticky blockHard) | candidates=**414** · applied=**412** · dual=2 · errors=1 |
| Покрытие **051-** | **476 / 413 / 63 / 407 / 6** (non-051 в universe=187, все MISSING — вне скоупа) |
| Покрытие full | 663 / 413 / 250 / 407 / 6 |
| Compare | T **413**/413 · Ex **412**/413 · G-ip **407**/413 · PART **977**/978 · C **408**/413 |

**Вывод:** sticky `blockHard` с прошлого Prep (ALL) ломал Apply; после пересчёта в I-block запись @212 восстановлена. Для агента 051 покрытие: дыр **63** (не 250). Next: **6.11.5** sitePass / ==0.

### 6.11.4.1–.2 re-verify N_excel (2026-12-17)

**Критерий приёмки 051 (контур Excel):**  
`excelRowCount = excelSitePassCount + excelPassportCount + GIP(inExcel)` · unexpected failClass = 0 · `stubAfterPlanCount = 0`.

| Метрика | Эталон (0.16.143) | GQL monf3 2026-12-17 |
|---------|------------------:|---------------------:|
| excelRowCount | 414 | **414** |
| excelSitePassCount | 393 | **393** |
| excelPassportCount | 18 | **18** |
| GIP ∧ inExcel | 3 | **3** |
| stubAfterPlanCount | 0 | **0** |
| 2384 / 2669 | 2× sitePass | **OK** (sh 1+2) |

**Вердикт .4.1:** PASS · JAR **0.1.0.421** · taxonomy [26-1216-…-taxonomy](./26-1216-c2-ldm-coverage-fail-taxonomy.md).  
**UI Cursor (6.11.4.2):** ИП `2026 №4 · Корр. I пг.` · monf **3** LdM smoke 051 · вкладка Покрытие · сводка  
`N_excel 414 · зачёт Excel 393 · passport 18 · stub+план 0 · UtPl #206` (фильтр «без зачёта» → 21 = PASSPORT+GIP).  

### 6.11.4.3–.4 smoke 014 + multi-Monf switch (2026-12-17)

**Развилка .4.3:** выбран путь **smoke 014** (закрыть §6.11.4 до полировки «Ход» / 6.10.9).

| Monf | GQL / UI | Эталон |
|------|----------|--------|
| **2** ГИнф 014 (узкий e2e) | excel **6** / sitePass **6** / passport **0** / stub **0** · UtPl **#209** | Apply 6/6 ([61065](./26-1216-c2-ldm-61065-monf2-e2e.md)) |
| **3** LdM smoke 051 | excel **414** / sitePass **393** / passport **18** / stub **0** · UtPl **#206** | 0.16.143 |

UI Cursor: переключение monf2↔monf3 на «Покрытие» · зерно N_excel · 014-коды ×6 (T+/C+/δ0).  
**Полная** multi-Monf lim (общий якорь lim между сессиями) — **отложена** (приоритет плана §2).  
**§6.11.4 ✅** · **§6.11.7** split — ✅.

---

## 5. Non-goals

- Автозагрузка при входе на вкладку.  
- Дублирование Access Form_Load / всех nested Rslt*.  
- Подмена `compareImpIpgLoadMonf` (§6.7).  
- Write из экрана покрытия в MVP.  
- Блокировка §6.10 / §8 из‑за незакрытого 6.11 (хвост → бэклог при закрытии D1.1, если не успели).

---

## 6. Связь с Access

Изучены формы `ipgLdMnRslt*` / `ipg>LdM_t>Rslt*` и запросы в inventory. FEMSQ берёт **смысл покрытия**, реализацию — **A + lazy + одно зерно**, а не построчный порт UI Access.

---

## Changelog

| Дата | Изменение |
|------|-----------|
| 2026-12-17 | **6.11.4.3–.4 ✅**: развилка→smoke 014; monf2 N_excel 6/6 · monf3 414; §6.11.4 закрыт; next **6.10.7** / **6.10.9.0** |
| 2026-12-17 | **6.11.4.1–.2 ✅**: re-verify N_excel 414/393/18/GIP3; sync note + критерии приёмки; next **6.11.4.3** |
| 2026-12-16 | **fail taxonomy MVP**: ipgPn≡cstAgPn+схема; 051- N476/P409/F67; note `26-1216-c2-ldm-coverage-fail-taxonomy` |
| 2026-12-16 | **filter-aware C**: `axisCBlocksPass` только **ALL**; scoped (TRIPLET\|CUSTOM\|…) — C не блокирует sitePass; re-Apply problems=[]; Compare C-m **413**/413; sitePass **409**/413 (G-ip×3 + ε7235) |
| 2026-12-15 | **dual Σ + foreign PART**: sitePass **051-** **410**/413; хвост 3 = G-ip/TRIPLET (0618/0961/1182) |
| 2026-12-15 | **Q-fix C** после Apply: sitePass **051-** **405**/413 (+6 ulp); C− **5** struct · δ Sm **6**; C-m 408/413 |
| 2026-12-16 | **§6.11.6 UI**: подвкладки «Зерно» / «Агент×схема» (свои фильтры; без общего toggle) |
| 2026-12-16 | **§6.11.6 ✅**: GQL `agShRows` / `stubSchemePointCount` / `stubAfterPlanCount`; UI toggle Зерно\|Агент×схема; smoke monf3 agSh=37 · stub=0; unit 5/5; план 0.16.136 |
| 2026-12-16 | **§6.11.6–.7 заведены**: аналог Access GrAgSh на «Покрытие» + split stub→схемы; ADR 015 · note `26-1216-c2-ldm-scheme-split` · план 0.16.135 |
| 2026-12-15 | **§6.11.5 ✅**: `sumLm212`/`sumParts`/`axisTOk`/`axisCOk`/`sitePass`; smoke **051-** зачёт 399/413 (дыры 63 · δ Sm 6 · C− 11); full sitePassCount=399 |
| 2026-12-15 | **I-block sticky blockHard fix** → Apply 412/414; покрытие **051-** 476/413/63/407/6 (full 663/413/250); Compare T413 Ex412 G407; next **6.11.5** |
| 2026-12-15 | **6.11.4 re-Apply 051** после cost-role fix: Apply 55/56 (blockHard≈358); покрытие 663/413/250/407/6; Compare T413 Ex55 G407 PART977 C408; WBS **6.11.5** (sitePass / ==0) |
| 2026-12-15 | **6.11.4 smoke 051**: GQL `impIpgLoadMonfCoverage(3)` → rowCount=663 covered=413 missing=250 ok=407 delta=6 · ~0.78 с; 014 UtPl 205 ≈18 строк UtPlP (неполный); multi-Monf lim TBD |
| 2026-12-15 | **MVP 6.11.1–.3**: индекс Pl; `ImpIpgLoadMonfCoverageService`; GQL query; UI lazy + filter MISSING/DELTA; SQL `26-1215-c2-ldm-611-coverage` |
| 2026-12-03 | Контракт §6.11.0: вариант A, lazy, grain+agg, фильтр, индексы, multi-Monf TBD; не блокер 6.10 |
