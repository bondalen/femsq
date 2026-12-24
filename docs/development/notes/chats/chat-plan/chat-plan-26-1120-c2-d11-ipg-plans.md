# План: C2 / D1.1 — ввод ИП, цепочек, планов и лимитов в FEMSQ (DEV)

**Дата создания:** 2026-11-20  
**Последнее обновление:** 2026-12-24  
**Образцы загрузки ИП:** `/mnt/nb-win-share/femsq/excel/2026-1120/ipg-sql-load/` (README там же)  
**Проект:** FEMSQ  
**Версия плана:** 0.16.204  
**Статус плана:** 🔶 in-progress — O1/**O2 ✅** · **§3.8 ✅** money pre-pass · **§5 ✅** · **§6.1–6.9.3 ✅** · **§6.6.9** 🔶 **.14 ✅** · **.13 ✅** (.13.6 ✅) · **.12 ✅** · **.9 ✅** · **§6.6.10–6.6.11 ✅** · **§6.7.x ✅** · **§6.10** 🔶 **6.10.6.5 ✅** · **6.10.7 ✅** · **6.10.9** 🔶 **.0–.1 ✅** · **.3 ✅** · **.3.1 ✅** · **.3.2a–e ✅** · **.3.2.6 ✅** · **.3.2.7 ✅** · **.3.2.8 ✅** · **.3.2.9 ✅** · **.3.2.10 ✅** · **.3.2.11 ✅** · **.3.2.12 ✅** · **.3.2.13 ✅** · **.3.2.14 ✅** · **.3.2.15 ✅** · **.3.2.16 ✅** · **.3.2.17 ✅** · **.4 ✅** · **.5 ✅** · **§6.11** 🔶 **.11.4 ✅** · **.11.5–.11.8 ✅** · **.11.9.0 ✅** · **.11.9.1 ✅** · **.11.9.2 ✅** · **.11.9.3 ✅** · **.11.9.3.1 ✅** · **.11.9.3.2 ✅** · **.11.9.3.3 ✅** · **.11.9.4 ✅** · **.11.9.5 ✅** · **.11.9.6 ✅** · taxonomy ✅ · N_excel **415/415** · склад 051- **415** · **§6.12–6.13/§7 ✅** · **clean reload ✅** (эталон **ipg33**)
 
**Приоритет (2026-12-24):**  
1. **6.10.11** полный прогон 051 на копии · **.11.1–.11.4 ✅** без Apply · next **.11.5** Покрытие · эталон не править · Apply только по просьбе · [61011](./notes/26-1224-c2-ldm-61011-copy-run-051.md)  
2. **6.10.9.2** полный 014 — после принятого 051 · отложено: multi-Monf lim · FE static refresh · авто-Sm  
3. **6.10.8** регрессия 060 · хвост: money-фильтр Leaves  
4. **6.10.10** хвосты чтения «Хода»  
5. B1s 195 / вне сверки — leave · PART 7235 2ε_q ACCEPT ([инвентарь](./notes/26-1221-c2-ldm-61090-tails-inventory.md) · [6107](./notes/26-1221-c2-ldm-6107-regression-051.md))  

**Эталон clean:** [clean-reload](./notes/26-1217-c2-clean-reload-ipg-ldm.md) — ipg **33** №6 · load **14** · UtPl **211** · monf **9**; legacy **30/32 удалены**.

**UI full-cycle smoke (monf3):** [66912](./notes/26-1211-c2-ldm-66912-ui-full-cycle-smoke.md) · Apply [6611](./notes/26-1214-c2-ldm-6611-apply-bulk.md) · Compare [6612](./notes/26-1214-c2-ldm-6612-compare-perf.md) · timestamps [61066](./notes/26-1214-c2-ldm-61066-hod-timestamps.md) · I-block [iblock](./notes/26-1215-c2-ldm-iblock-identity-gate.md) · monf2 e2e [61065](./notes/26-1216-c2-ldm-61065-monf2-e2e.md)  



**§6 LdM note:** [notes/26-1127-c2-o6-ldm-monf.md](./notes/26-1127-c2-o6-ldm-monf.md) · SQL `26-1127-imp-ipg-load-monf/` · staging `26-1202-imp-ipg-load-monf-staging/`  
**§6.9.1 stCost:** [notes/26-1202-c2-ldm-69-stcost-part.md](./notes/26-1202-c2-ldm-69-stcost-part.md) · DDL `26-1202-imp-ipg-load-monf-stc-filter/`  
**§6.9.2 UI-smoke A+B:** [notes/26-1202-c2-ldm-692-ui-smoke-ab.md](./notes/26-1202-c2-ldm-692-ui-smoke-ab.md) — LdM + грид «Планы» в Cursor browser  
**§6.9.3 филиалы:** [notes/26-1203-c2-ldm-branch-alias.md](./notes/26-1203-c2-ldm-branch-alias.md) — `branchColumn` + `ipgLdMOgAlias` UNIQUE(ag, alias)  
**§6.10 операторский accept UI:** [notes/26-1203-c2-ldm-610-operator-ui-accept.md](./notes/26-1203-c2-ldm-610-operator-ui-accept.md) — **1.4 ✅** · **6.10.6.2–.3 ✅** · next после конвейера **.13/.14**  
**§6.10.6 канон «Ход»:** [notes/26-1209-c2-ldm-hod-log-catalog.md](./notes/26-1209-c2-ldm-hod-log-catalog.md) — контракт + деревья; полный ProgPrep-лог → **6.6.9.12** (после .14/.13.0.1) · **6.10.9.3.1** [61093](./notes/26-1221-c2-ldm-61093-bind-sverka-hod.md) · год/месяцы [610932](./notes/26-1222-c2-ldm-610932-year-months-hod.md) · вне сверки [610932b](./notes/26-1222-c2-ldm-610932b-outside-sverka-hod.md) · фильтр сложения [610932c](./notes/26-1222-c2-ldm-610932c-stc-filter-tree.md) · UI фильтра [610932d](./notes/26-1222-c2-ldm-610932d-stc-filter-ui.md) · объём ALL [610932e](./notes/26-1222-c2-ldm-610932e-all-volume-051-filter.md) · имя 195 / фильтр #6 [6109326](./notes/26-1222-c2-ldm-6109326-agg-filter-recognize.md) · проверка `d7369fe` [6109327](./notes/26-1223-c2-ldm-6109327-verify-d7369fe.md) · карточка I-block [6109328](./notes/26-1223-c2-ldm-6109328-iblock-operator-card.md) · closing/нумерация [6109329](./notes/26-1223-c2-ldm-6109329-l0-closing-hod.md) · рамка L1 [61093210](./notes/26-1223-c2-ldm-61093210-l1-before-ipgp.md) · рамка L1 `2.2` [61093211](./notes/26-1223-c2-ldm-61093211-l1-after-ipgp.md) · хвосты L2 [61093212](./notes/26-1223-c2-ldm-61093212-l2-tails.md) · имя фильтра [61093213](./notes/26-1223-c2-ldm-61093213-filter-name-hod.md) · округление копейки [61093214](./notes/26-1223-c2-ldm-61093214-quantum-hod.md) · год не сошёлся [61093215](./notes/26-1223-c2-ldm-61093215-year-mismatch-hod.md) · фразы года [61093216](./notes/26-1223-c2-ldm-61093216-year-wording-hod.md) · сумма года [61093217](./notes/26-1223-c2-ldm-61093217-year-sum-wording-hod.md) · accept чтения [61093c](./notes/26-1223-c2-ldm-61093-operator-accept.md) · эталон Parse [etalon-parse](./notes/26-1223-c2-ldm-etalon-051-parse.md) · эталон Prep [etalon-prep](./notes/26-1223-c2-ldm-etalon-051-prep.md)  
**§6.6.9 AGG+cost:** [agg-cost-b](./notes/26-1209-c2-ldm-agg-cost-b.md) · инвентарь [66912](./notes/26-1211-c2-ldm-66912-progprep-hod-inventory.md)  
**§6.6.9.13 корзины + D-финал:** [four-baskets](./notes/26-1211-c2-ldm-progprep-four-baskets.md) — **.13.0–.13.5 ✅ закрыт** · smoke [669135](./notes/26-1211-c2-ldm-669135-passport-accept-smoke.md) · фаза «Паспорта»  
**§6.6.9.14 фазы UI Файл:** [ui-phases](./notes/26-1211-c2-ldm-ui-phases.md) — **.14.0–.14.4 ✅ закрыт**  
**§6.10 RowRev DDL:** [sql/26-1208-imp-ipg-load-monf-row-rev](../../sql/26-1208-imp-ipg-load-monf-row-rev/) — `impIpgLoadMonfRowRev` на noM6 ✅  
**§6.11 покрытие Rslt:** [notes/26-1203-c2-ldm-611-coverage-rslt.md](./notes/26-1203-c2-ldm-611-coverage-rslt.md) — вариант A · lazy · зерно+agg · **.11.6–.11.8 ✅** · **.11.9.0–.11.9.6 ✅** итоги агента · **6.10.11.1–.11.4 ✅** цикл без Apply · next **6.10.11.5** ([61011](./notes/26-1224-c2-ldm-61011-copy-run-051.md) · [6119](./notes/26-1224-c2-ldm-6119-agent-totals-coverage.md) · [ADR 015](../../../../project/decisions/015-ldm-scheme-split-coverage-agsh.md))  

**§6.12 раскладка UI LdM:** [notes/26-1203-c2-ldm-612-ui-layout.md](./notes/26-1203-c2-ldm-612-ui-layout.md) — ✅ 2026-12-04 · **п.4 липкий тулбар + фазы** канон **6.6.9.14.4** (2026-12-11)  
**§6.13 UI polish UtPl/LdM:** [notes/26-1204-c2-ldm-613-ui-polish.md](./notes/26-1204-c2-ldm-613-ui-polish.md) — ✅  
**`ipgpNum` / формулы Excel:** [notes/26-1203-c2-ipgpnum-formula-cache.md](./notes/26-1203-c2-ipgpnum-formula-cache.md) — фикс парсера + renumber ipg 30 ✅  
**§7 G5 / 2.1.0:** [notes/26-1203-c2-g5-ra-period-sender.md](./notes/26-1203-c2-g5-ra-period-sender.md) — периоды `ra_period` + отправители (MVP)  

**§6.6.1 блоки:** [ldm-decomp-graph](./notes/26-1130-c2-ldm-decomp-graph.md)  
**§3.8 алгоритм годовой ИП:** [ipg-excel-to-db](./notes/26-1216-c2-o1-ipg-excel-to-db.md) — Prep→Parse→Gate→sti→sh→**money pre-pass**→Apply · контракт §5.9  
**§6.6.2 алгоритм Monf:** [ldm-table-to-db](./notes/26-1202-c2-ldm-table-to-db.md) — design gate ✅ · цель конвейера: E→G′→filter→**D**→SE ([корзины §1.3](./notes/26-1211-c2-ldm-progprep-four-baskets.md#13-конвейер-подготовки-d--финал-идентификации-одна-таблица-vs-вторая))  
**§6.6.3–6.6.8:** DDL · ProgPrep A–H · MERGE · smoke — ✅  
**§6.6.9:** gates **.12.0/.13.0/.14.0 ✅** · **.14 ✅** · **.13 ✅** · **.12 ✅** · **.9** явные колонки ✅  
**§6.6.10:** perf Apply ✅ — `writeMonthsAtStc` · smoke **591 с** · [6610](./notes/26-1214-c2-ldm-6610-apply-perf.md)  
**§6.6.11:** bulk Apply ✅ — `#tmp` + кэш plPn · smoke **30 с** · [6611](./notes/26-1214-c2-ldm-6611-apply-bulk.md)  
**§6.7 compare:** `compareImpIpgLoadMonf` — ✅ (глубина «Ход» Compare → 6.10.6.4 после .13/.14)  
**§6.8 HTML/UI:** spans `iilmResults`; тулбар → липкий на Файл (**14.2**)  

 
 
 
**Блокер O2:** снят — [C4b cost-net](./chat-plan-26-1127-c4-2606-costnet-correctness.md) (**0096** completed)  
**Хвост филиал multi:** вне O2 — [Решение 013](../../../../project/decisions/013-utpl-branch-multi-defer.md) · `P-2026-11-27-001`  
**O2 контракт агрегаций:** [§1 канон-зерно](./notes/26-1127-c2-o2-utpl-lim-contract.md#1-канон-зерно-4005-) · деньги A/B/G-agg · G-ip  
**§4.0 Structure затрат:** [stcost-structure-40](./notes/26-1127-c2-o2-stcost-structure-40.md) — процесс A, **CRUD**; планы = только `stcKey` · чистка сирот [orphan](./notes/26-1222-c2-stcost-orphan-cleanup.md)  
**§4.1 Access G3 UtPl:** [g3-utpl-access-41](./notes/26-1127-c2-o2-g3-utpl-access-41.md) — inventory+VBA+migrate ✅  
**§4.2 GraphQL+UI LmMn:** [utpl-lmmn-42](./notes/26-1127-c2-o2-utpl-lmmn-42.md) — DoD A+B+G-agg ✅  
**§4.3 G-ip/_2606:** [gip-2606-43](./notes/26-1127-c2-o2-gip-2606-43.md) — @507×212 + G-ip 3/3 ✅  
**§5 P2 1.4 хвосты:** [p14-dict-tails-5](./notes/26-1127-c2-p14-dict-tails-5.md) — блокеров нет ✅  




**§3.6 note:** [notes/26-1126-c2-o1-2606-feasibility-36.md](./notes/26-1126-c2-o1-2606-feasibility-36.md)  
**§3.7 note:** [notes/26-1126-c2-o1-ipgpsh-step2-37.md](./notes/26-1126-c2-o1-ipgpsh-step2-37.md)  
**O2 контракт:** [notes/26-1127-c2-o2-utpl-lim-contract.md](./notes/26-1127-c2-o2-utpl-lim-contract.md)  
**O2 шаблон/примеры:** [notes/26-1127-c2-o2-utpl-template-study.md](./notes/26-1127-c2-o2-utpl-template-study.md) · шара `excel/2026-1127/ipg-utpl-26-III/`  
 
**Хвост факт×stCost в RS:** → [fn2-stcost-fact-rs](./chat-plan-26-1126-fn2-stcost-fact-rs.md) (**0094** ✅)  
**Хвост денег/осей Excel:** [money-agg-axes](./chat-plan-26-1126-money-agg-axes.md) (**0095** ✅ · [ADR 012](../../../../project/decisions/012-money-agg-axes.md)); O2 UtPl — Round(8)+AggAxis с первого дня  



 
**Фильтр Leaves:** [notes/26-1125-c2-treelist-filter-parity-b.md](./notes/26-1125-c2-treelist-filter-parity-b.md) (В13 = B)  
**Приёмка O1 §3.4:** [notes/26-1125-c2-o1-acceptance-34.md](./notes/26-1125-c2-o1-acceptance-34.md)


**O1 дельта/требования:** [notes/26-1123-c2-o1-prod-delta-requirements.md](./notes/26-1123-c2-o1-prod-delta-requirements.md)  
**O1 контракт загрузки (вердикт):** [notes/26-1124-c2-o1-excel-load-contract.md](./notes/26-1124-c2-o1-excel-load-contract.md) · §5.9 money  
**O1 алгоритм Excel→домен (§3.8):** [notes/26-1216-c2-o1-ipg-excel-to-db.md](./notes/26-1216-c2-o1-ipg-excel-to-db.md)  
**Пилот Structure 2026:** [notes/26-1124-c2-o1-structure-pilot-2026.md](./notes/26-1124-c2-o1-structure-pilot-2026.md)  
**Prep пунктов §3.2.0:** [notes/26-1124-c2-o1-points-prep-320.md](./notes/26-1124-c2-o1-points-prep-320.md)  
**Дорожная карта:** [chat-plan-26-1116-roadmap-r1.md](./chat-plan-26-1116-roadmap-r1.md) — веха **D1.1** = трек **C2**  
**Задача:** 0081  
**Автор:** Александр  
**Access UI 2.1:** [notes/26-1120-c2-access-ui-g1-g4-stipg.md](./notes/26-1120-c2-access-ui-g1-g4-stipg.md)  
**VBA/таблицы 2.2:** [notes/26-1120-c2-vba-tables-g1-g4.md](./notes/26-1120-c2-vba-tables-g1-g4.md)  
**Migrate 2.3:** [notes/26-1120-c2-migrate-1-1.md](./notes/26-1120-c2-migrate-1-1.md)  
**Leaves UI tree (черновик):** [notes/26-1123-c2-leaves-tree-ui.md](./notes/26-1123-c2-leaves-tree-ui.md)

> **Зачем.** Без уточнённых помесячных планов UtPl с разбивкой по stCost (212/195/172/187) расчёт `_2606` неполный. Веха D1.1: **P2.1 (ввод) доступен в FEMSQ на DEV** — ИП/цепи/планы/лимиты/загрузка Excel/нужные справочники и периоды RA (2.1.0), чтобы C3 и C4 опирались на данные из FEMSQ, а не только Access.  
> **Ось разработки (2026-11-23):** как у оператора — **O1** годовая ИП (структура→пункты) → **O2** планы/лимиты → справочники по касанию → **LdM**; факт (O3) и отчёты (O4) — **вне C2** (C3 / C5).

---

## 0. Цель и критерий успеха

1. На DEV (`FishEye_prod_noM6`) в FEMSQ можно **ввести и/или загрузить** то, без чего `_2606` не опирается на актуальный UtPl по нужным stCost.
2. Решения **В1–В5** по затронутым объектам зафиксированы в этом плане (перенести / упростить / оставить в Access до переключения R1 / вне объёма).
3. Прод (JAR 156, Access, `_2605`) и рабочий DEV `FishEye` (СУДЗ) **не изменены**.

**Критерий закрытия D1.1:** сценарий приёмки на noM6 «создал/загрузил план → данные видны для `_2606`»; `business-processes.md` обновлён (колонка FEMSQ для 1.1–1.4, 2.1.0); задача 0081 → `completed` (или `paused` с явным хвостом).

**Не входит:** выкладка на прод; план «Переключение R1»; C3–C5/C7; СУДЗ/M6; полный разбор всех 243 форм C1; доработка Access.

---

## 0.1 Метод работы (решение владельца, 2026-11-20)

**Не ломает** общий план вехи и дорожную карту: объём D1.1 и критерий успеха те же. Меняется только **порядок и глубина** внутри C2.

| Было в 0.1.0 (гипотеза агента) | Согласовано с владельцем |
|--------------------------------|---------------------------|
| Shortcut MVP: сразу G3 (LmMn), CRUD ИП позже | Старт с **P2 1.1 (ИП)** → затем планы и далее по этапам |
| Минимум разбора Access до кода | Перед кодом каждого этапа — **тщательное описание Access**, начиная с **UI**, затем VBA/классы/таблицы |

**Цикл на этап (шаблон):**

1. UI Access (формы/подформы, что видно оператору, bound vs код).
2. VBA / классы / записи в SQL Server.
3. Решение migrate: перенести / упростить / оставить в Access до переключения R1 / вне объёма.
4. GraphQL + UI FEMSQ (FemsqTable / паттерны feQuLib).
5. Приёмка этапа на noM6.

Порядок этапов внутри вехи (**ось оператора**, 2026-11-23):  
**O1-foundation (ручной 1.1) → O1 годовая ИП из Excel (структура→пункты, §2.0.1) → O2 планы/лимиты (1.3) → 1.4/2.1.0 по касанию → LdM (уточнение планов, G2) → приёмка D1.1.**

Не смешивать: **годовая ИП (§2.0.1 / O1)** ≠ **LdM (G2)**. Приёмка §2.6 закрыла только **каркас CRUD**, не сценарий «оператор ввёл год с Excel».

Критерий вехи («UtPl@stCost для `_2606`») достигается **после O2**, а не на foundation / O1 — осознанный обмен: сначала полный контур ввода года, затем планы.

---

## 1. Стенд и опора

| Что | Где | Статус на старте (2026-11-20) |
|-----|-----|-------------------------------|
| БД кода/UI C2 | `FishEye_prod_noM6` | ✅ MCP DBHub DSN; таблицы `ipg*` / `ipgUtPl*` / `ra_period` на месте |
| Рабочий DEV (СУДЗ) | `FishEye` | не смешивать; `ra_change_au` откачена |
| Прод | JAR 156 + Access + `_2605` | не трогать |
| Цепи ИП в FEMSQ | GraphQL read + `InvestmentChainsView` (FemsqTable) | ✅ только чтение |
| Lookups ИП / группы планов | GraphQL read | ✅ |
| Вкладки «инвестпрограммы» на стройках | `ConstructionSites*View` | `disable` |
| Ревизии / Au / `_2606` smoke | noM6 после R1.0 | для C3/C4, не UI ввода планов C2 |
| API | GraphQL only (REST — таблица исключений `.cursorrules`) | обязательно |

---

## 2. Разведка G1–G5 (что правит данные)

Источник: [registry.md](../../../../project/proposals/vba-analysis/c1-inventory/registry.md), `raw/forms.tsv`, VBA UTF-8.

| Группа | Этап P2 | Объекты Access (ядро) | Что правит / пишет | FEMSQ сейчас |
|--------|---------|------------------------|--------------------|--------------|
| **G1** | 1.1 | `ipg`, `ipgMin`, `ipgMinBranch`, `ipgCh`, `ipgChMin` + подформы; классы `ipg`/`ipgCh`/`ipgPn` | Карточки ИП, пунктов, цепей и связей (`ags.ipg`, `ipgPn`, `ipgCh`, `ipgChRl*`). Много подформ **без кода** (bound forms) | Цепи — **read-only**; вкладки ИП на стройках — disable |
| **G2** | 1.2 | `ipg>LdM_*`, `ipgCh>impNewSumCompare` | Excel → staging Access `ipgLdM*` → `UPDATE ags.ipgPn` / `ags.ipgUtPlP`; сравнение сумм | нет |
| **G3** | 1.3 | `ipg>Pn_*`, `ipg>UtPl*`, `…UtPlPnLm*`, класс `ipgPnLim` | Помесячные планы (`ipgUtPlP` M01…M12), лимиты по stCost (`ipgUtPlPnLmMn`), `ipgPnLim` | нет (на DEV есть fixture К-12/К-13) |
| **G4** | 1.4 | `stNet*`, `stCost*`, `stIpg*`, `ipgSt*`, `ipgStRlSh*` | Справочники сетей/статей/связей разделов ИП | **CRUD** stIpg/stCost (+ cstAgPn); `ipgSh` lookup; §5 ✅ |
| **G5** | 2.1.0 | `yyyy>ra_period*`, `…>sender`, `yyyy_ra_period_f*` | Периоды RA (`ags.ra_period`); sender = distinct `ra_org_sender` | ✅ §7 MVP; period_f → C3 |
| **G19** | опора | классы `ipg*`, `stCost`, … | Семантика полей при реализации | разбор по касанию |

---

## 3. Дерево работ

Легенда: ☐ не начато · 🔶 в работе · ✅ готово · ⏸ пауза.

```text
1. C2 / D1.1 Ввод ИП и планов (DEV)                            🔶
│
├─ 0. Старт / синхронизация документации                       ✅ 2026-11-20
│  ├─ 0.1 План чата + задача 0081 in-progress + журнал + §5    ✅
│  └─ 0.2 Стенд noM6 подтверждён (MCP); WireGuard хоста — ⚠️
│
├─ 1. Метод и решения migrate                                  🔶
│  ├─ 1.1 Карта G1–G5 (§2)                                     ✅
│  ├─ 1.2 Метод: Access UI→VBA→migrate→FEMSQ на этап (§0.1)   ✅ 2026-11-20
│  └─ 1.3 В1–В6 — по мере этапов (не априори)                  🔶
│
├─ 2. O1-foundation — ручной CRUD P2 1.1 (Structure/Leaves/цепи) ✅ 2026-11-23
│     Каркас для O1; **не** = «оператор ввёл год с Excel».
│     (хвост UX Leaves FemsqTreeList — §2.5.2a / §3.2.8.4 ✅)
│  ├─ 2.0 Образцы Excel+staging на шаре (2026)                 ✅ 2026-11-20
│  │  │   excel/2026-1120/ipg-sql-load/ (sql_0…iii, tbl.txt)
│  │  ├─ 2.0.1 Процесс загрузки ИП (владелец) → §2.0.1         ✅ 2026-11-20
│  │  ├─ 2.0.2 Модель DAG stIpg/stNet (+ stCost) → §2.0.2      ✅ 2026-11-20
│  │  ├─ 2.0.3 Решения владельца / эталон прода → §2.0.3       ✅ 2026-11-20
│  │  └─ 2.0.4 Эталон прод: SQLCMD .tsv + from-prod            ✅ 2026-11-20
│  ├─ 2.1 Описание Access: UI G1 + G4 stIpg (от Access)        ✅ 2026-11-20
│  │      notes/…-access-ui-g1-g4-stipg.md; Q1–Q5 владельцу
│  ├─ 2.2 Описание VBA/классов + таблицы (узкий A)             ✅ 2026-11-20
│  │      notes/…-vba-tables-g1-g4.md; кандидаты mutations §3
│  ├─ 2.3 Решение migrate                                      ✅ 2026-11-20
│  │      notes/…-migrate-1-1.md; Access≠эталон качества
│  ├─ 2.4 GraphQL/сервисы: структура → листья → цепи           ✅ 2026-11-23
│  │  ├─ 2.4.1 Structure                                       ✅ 2026-11-23
│  │  ├─ 2.4.2 Leaves                                          ✅ 2026-11-23
│  │  └─ 2.4.3 Цепи                                            ✅ 2026-11-23
│  ├─ 2.5 UI FEMSQ: структура → ipg/ipgPn → цепи               ✅ 2026-11-23
│  │  ├─ 2.5.1 Structure UI                                    ✅ 2026-11-23
│  │  ├─ 2.5.2 Leaves UI (UtPl lazy)                           ✅ 2026-11-23
│  │  │       хвост UX FemsqTreeList → §2.5.2a / **§3.2.8.4**  ✅
│  │  └─ 2.5.3 Цепи UI                                         ✅ 2026-11-23
│  └─ 2.6 Приёмка foundation 1.1 на noM6 (эталон прода)        ✅ 2026-11-23
│         notes/26-1123-c2-accept-1-1-nom6.md · JAR 0.1.0.382
│
├─ 3. O1 — загрузка годовой ИП (_2606, §2.0.1)                 🔶 (§3.6–3.7 ✅; хвост §3.4)
│     Не путать с LdM (блок 6). DoD: оператор ввёл год с Excel на noM6.
│     Порядок: Structure (ПТСФ) → Leaves (загрузка пунктов → пункты).
│  ├─ 3.0 Дельта прод↔DEV + Excel 2026 → требования O1         ✅ 2026-11-23
│  │      notes/26-1123-c2-o1-prod-delta-requirements.md
│  │      сети 4/5; sti 255–263; ИП 30/31/33/34; ipgSh=4
│  ├─ 3.1 Структура: clone + alias + attach/move + сверка      ✅ 2026-11-24
│  │  ├─ 3.1.1 ipgSh=4 на noM6 + SQL-пакет 26-1123-ipgsh-4     ✅ 2026-11-23
│  │  ├─ 3.1.2 cloneStIpgNetwork (BE/FE уже было) подтверждено ✅
│  │  ├─ 3.1.3 addStIpgNodeName / stIpgNodeNames + UI           ✅ UI-smoke 383/387
│  │  ├─ 3.1.4 attach/move/createChild + UI                     ✅ UI-smoke 387; createChild через stIpg_insert
│  │  ├─ 3.1.5 Контракт сверки/ПТСФ/impIpgLoad (вердикт)       ✅ 2026-11-24 notes/26-1124-…
│  │  └─ 3.1.6 Реализация сверки (вертикальный срез)           ✅ 2026-11-24
│  │     ├─ 3.1.6.1 DDL + GraphQL impIpgLoad / impIpg (каркас) ✅ 2026-11-24 noM6 + BE compile
│  │     ├─ 3.1.6.2 Парсер разделов → impIpg (ПТСФ)            ✅ 2026-11-24 sql_0/sql_iii smoke
│  │     └─ 3.1.6.3 Сверка UI Structure («+», вкладка, map)    ✅ 2026-11-24 reconcile+UI
│  │            CardStrip/TreeList «+»; вкладка «не сопоставлено»;
│  │            ручной stiKey; alias-кнопка; warn truncate
│  ├─ 3.1.7 Пилот Structure UI — 4 ИП 2026 (оператор в browser) ✅ 2026-11-24
│  │      notes/26-1124-c2-o1-structure-pilot-2026.md
│  │      Прод = шпаргалка (не MERGE). ID на DEV свои → реестр.
│  │      Режим: UI Cursor browser ≈ оператор; баг→fix→пересборка.
│  │  ├─ 3.1.7.0 Prep: thin JAR+FE §3.1.6.*; app up; шара JVM   ✅ 2026-11-24
│  │  │      JAR 0.1.0.389; UI http://127.0.0.1:8080/; шара OK; stNet2 OK
│  │  ├─ 3.1.7.1 Сеть U + ИП A (sql_0) — «утверждённая»         ✅ 2026-11-24
│  │  │      stNet U=5; ipg A=27; load=8; ПТСФ open=0 (39 S);
│  │  │      JAR 393; map/alias/move; баг-лог §6 notes pilot
│  │  ├─ 3.1.7.2 ИП B (sql_i) на сети U                         ✅ 2026-11-24
│  │  │      ipg B=28; load=9; open=0 (50 S); узлы 266–269;
│  │  │      JAR 395: parser #6 fixed; UI Cursor smoke ✓
│  │  ├─ 3.1.7.3 Сеть R + ИП C (sql_ii) — разблокировка         ✅ 2026-11-24
│  │  │      R=6; unlock 270–276; ipg C=29; load=10; open=0;
│  │  │      edge≡etalon5 (remap); JAR 396
│  │  ├─ 3.1.7.4 ИП D (sql_iii) на сети R                       ✅ 2026-11-24
│  │  │      ipg D=30; load=11; open=0 (54 S); UI ✓
│  │  └─ 3.1.7.5 Реестр DEV↔прод ключей + UX/баг-лог пилота    ✅ 2026-11-24
│  │         DoD: 2 stNet + 4 ipg + ПТСФ×4 open=0
│  ├─ 3.2 Пункты: gate → impIpg → ipgPn + ipgStPn              ✅ 2026-11-25
│  │      A=398; B partial 576/621 (45 CSTAGPN); partial UX ✅
│  │      notes: …-points-prep-320 + контракт §5.7–5.8 + smoke-3274
│  │  ├─ 3.2.0 Prep: колонки L, маппинг Excel→ipgPn, Leaves API ✅ 2026-11-24
│  │  │      load8: 398 L, sti-ready 398; cstAgPn exact 306/398;
│  │  │      gaps G1–G7 в notes prep-320
│  │  ├─ 3.2.1 Gate: ПТСФ open=0 + ipg.ipgStRlSh иначе ERROR   ✅ 2026-11-24
│  │  │      ImpIpgPointsGateService + query impIpgPointsGate;
│  │  │      JAR 397; load8 ready=true; unit ✓
│  │  ├─ 3.2.2 Наследование stiKey: L ← закрытый родитель S     ✅ 2026-11-25
│  │  │      ImpIpgStiInheritService + query impIpgStiInherit;
│  │  │      load8 398/398 hole=0; unit ✓; без записи staging/домена
│  │  ├─ 3.2.3 ipgpSh: prev-IP → else 4; дубли cstAgPn→схемы/ERR ✅ 2026-11-25
│  │  │      ImpIpgShResolveService + query impIpgShResolve;
│  │  │      load8 no-prev: 398×4; vs ipg17: 202/196; unit ✓
│  │  ├─ 3.2.4 Bulk apply: транзакция ipgPn + ipgStPn           ✅ 2026-11-25
│  │  │      fail-closed пилот A; см. 3.2.7 → partial
│  │  │      load8→ipg27: 398 pn+398 stPn; sh=4; unique=0; unit ✓
│  │  ├─ 3.2.5 UI: «Загрузить пункты» в контексте load + отчёт  ✅ 2026-11-25
│  │  │      временно на Structure; перенос → §3.2.8.3
│  │  ├─ 3.2.6 Smoke ИП A (sql_0/load8): apply + выборочная     ✅ 2026-11-25
│  │  │      398/398 unique=0 sh=4 ttl match; note smoke-a-326
│  │  ├─ 3.2.7 Partial apply + идемпотентный повтор + лог       ✅ 2026-11-25
│  │  │      ├─ 3.2.7.1 Контракт/сервис: skip → лог; TX/лист   ✅ 2026-11-25
│  │  │      ├─ 3.2.7.2 Идемпотентность unique→skip OK         ✅ 2026-11-25
│  │  │      ├─ 3.2.7.3 UI один клик + панель лога             ✅ 2026-11-25
│  │  │      └─ 3.2.7.4 Smoke A повтор / B partial             ✅ 2026-11-25
│  │  │             A skipped=398; B 576/45; UI browser ✓
│  │  └─ 3.2.8 UX: Structure≠Leaves; вкладки ИП; TreeList      ✅ 2026-11-25
│  │         Решения владельца 2026-11-25 (чат):
│  │         (1) шапка ИП → вкладка «Общее»; (2) «цели» отложить;
│  │         (3) parse/сверка только Structure; apply — Leaves.
│  │         notes: …-leaves-tree-ui.md §2/§4.6; Access ipg/ipgMin.
│  │     ├─ 3.2.8.1 Тема FemsqCardStrip (Structure + Leaves)   ✅ 2026-11-25
│  │     │         --fequlib-card-strip-* ← femsq-theme; feQuLib 0.1.20
│  │     ├─ 3.2.8.2 Leaves: strip ИП сверху + QTabs             ✅ 2026-11-25
│  │     │         Общее | Пункты | Загрузка пунктов |
│  │     │         Группы планов* | Планы* | Загрузка ут.* (*stub)
│  │     │         без вкладки «цели»; apply-панель — placeholder
│  │     ├─ 3.2.8.3 Перенос apply UI → «Загрузка пунктов»      ✅ 2026-11-25
│  │     │         Structure: только ПТСФ; Leaves: load/prev/
│  │     │         Проверить/Загрузить + лог; UI smoke ✓
│  │     ├─ 3.2.8.4 §2.5.2a FemsqTreeList на вкладке Пункты    ✅ 2026-11-25
│  │     │         корни ipgPn; оси; columnSets; контекст
│  │     │         по selection (не постоянный detail)
│  │     │         + контекст ≈ Access ipgMin (код/стройка/агент;
│  │     │           SmOth/AgFee/CostAdjust/Reserv)
│  │     └─ 3.2.8.5 TreeList: колонки Стройка/Агент (узкие)    ✅ 2026-11-25
│  │                ~110px, ellipsis, session-resize; после §3.2.9
│  ├─ 3.2.9 Фильтр TreeList ≈ FemsqTable — вариант **B**       ✅ 2026-11-25
│  │      Решение В13; notes/26-1125-c2-treelist-filter-parity-b.md
│  │      Порядок: **3.2.9 → 3.2.8.5 → 3.4**
│  │  ├─ 3.2.9.1 feQuLib L6: API filter/columnFilters/chrome   ✅ 2026-11-25
│  │  │         feQuLib 0.1.21; unit ✓; ellipsis title
│  │  ├─ 3.2.9.2 Локальный пакет file:feQuLib (check-fequlib)  ✅ 2026-11-25
│  │  │         origin publish — по желанию владельца feQuLib
│  │  └─ 3.2.9.3 FEMSQ Leaves: TreeList chrome; без QInput     ✅ 2026-11-25
│  │             один путь фильтра; суммы filterable:false
│  ├─ 3.3 Цикл Access→migrate по касанию (только O1)           ☐
│  │      если apply упрётся в правило/поле Access
│  └─ 3.4 Приёмка O1 на noM6 (пункты/цепи vs эталон)           🔶
│         notes/26-1125-c2-o1-acceptance-34.md · JAR 411
│         A–D counts/unique/UI Leaves ✅ · цепи 507–510 ✅
│         residual CSTAGPN → закрывается в §3.5.1 (full-diff)
│  └─ 3.5 Prep перед O2 / smoke _2606                          ✅ 2026-11-26
│         chat-plan §3.5; notes sql + log contract
│     ├─ 3.5.1 G5 full-diff cstAgPn (продОбмен) + sync noM6   ✅ 2026-11-26
│     │         отПрод + вариант **B** (remap/insert/verify/re-apply)
│     │         **Выбран вариант B** (выровнять key+code с прод):
│     │   ├─ 3.5.1.prep Подготовка SQL-пакета B (snapshot/     ✅
│     │   │         remap/update/import/verify + RUNBOOK)
│     │   │         `docs/.../sql/26-1126-cstagpn-full-diff/`
│     │   ├─ 3.5.1.0 Снимок `00b_SNAPSHOT_…`                   ✅ 2026-11-26
│     │   │         ags._bak_cstagpn_B_20261126_*
│     │   ├─ 3.5.1.1 Remap 7: `03_REMAP_…` (temp-code +        ✅ 2026-11-26
│     │   │         INSERT prod_key + FK; без DELETE DEV_key)
│     │   │         INSERT без computed-колонок имён
│     │   ├─ 3.5.1.2 UPDATE displaced: `04_UPDATE_…`          ✅ 2026-11-26
│     │   │         ключи 4577/4583–88 ← коды прод с TSV
│     │   ├─ 3.5.1.3 ключ 3804 / код `051-1002605`             ✅
│     │   │         опечатка на прод (`1002605`) исправлена
│     │   │         владельцем → `05_UPDATE_3804` **не выполнять**
│     │   ├─ 3.5.1.4 INSERT ~72: `02_IMPORT_…` + родители      ✅ 2026-11-26
│     │   │         cstAgPn=4559 (=прод)
│     │   ├─ 3.5.1.5 Verify: `06_VERIFY_…`                     ✅ 2026-11-26
│     │   │         4559 / remap0 / dup0 / 15 контрольных OK
│     │   └─ 3.5.1.6 Re-apply loads 9|10|11                    ✅ 2026-11-26
│     │         C/D ready errors=0; B: +25 applied, **20** ERR
│     │         `801/901/905` — разделы ИП вне рабочего контура
│     │         (нет в прод cstAgPn; **оставить в Excel**, не чинить)
│     │         Runbook: `open/RUNBOOK_B.md`
│     │         Отклонены: A · C · D
│     │         §3.5.1 sync B **закрыт**
│     ├─ 3.5.2 ipgChRl_2606 даты на цепях 507–510 (+ хвост UI) ✅
│     │         DEV SQL applied; хвост UI/GraphQL дат — бэклог
│     ├─ 3.5.3 Smoke spMstrg_2606 без UtPl (цепь A)            ✅
│     │         SQL @507 stCost=NULL; без ревизий с шары
│     │         notes/26-1126-c2-spmstrg-2606-smoke.md
│     └─ 3.5.4 Структурированный лог загрузки ИП ≈ ревизии     ✅
│               код+DDL DEV+UI; прод DDL — при выкладке
│     └─ 3.5.5 UI-smoke C: лог на новой SMOKE_LOG_* ИП         ✅ 2026-11-26
│               Cursor browser ≈ оператор; **не** трогать load 9–11
│               note: [26-1126-…-355](notes/26-1126-c2-o1-ipg-load-log-ui-smoke-355.md)
│               JAR **412**; ipg31/load12 → cleanup; loads 9–11 целы
│        ├─ 3.5.5.0 Prep: JAR с ipglog · :8080 · шара Excel     ✅
│        ├─ 3.5.5.1 Создать ИП `SMOKE_LOG_261126` (+ stNet)    ✅
│        ├─ 3.5.5.2 Создать load + путь Excel (копия/sql_*)    ✅
│        ├─ 3.5.5.3 Разобрать → вкладка «Ход загрузки»         ✅
│        ├─ 3.5.5.4 Сверить → накопление лога (Parse+Reconcile) ✅
│        ├─ 3.5.5.5 Проверить (dryRun) + Загрузить пункты      ✅
│        ├─ 3.5.5.6 Чеклист: фазы / вложенность / уровни       ✅
│        └─ 3.5.5.7 Cleanup: ipgPn → deleteImpIpgLoad → SQL ipg ✅
│                  (+ цепь/сеть только если создавали)
│     └─ 3.5.6 UX «Загрузка пунктов»: один лог + toolbar A     ✅ 2026-11-26
│               без дубля errors[]; лог на всю высоту; JAR **413**
│               note: [26-1126-…-356](notes/26-1126-c2-o1-load-points-ux-356.md)
│
│  └─ 3.6 Повтор _2606 после sync САК (без UtPl)               ✅ 2026-11-27
│         notes/26-1126-c2-o1-2606-feasibility-36.md
│         Цель: осуществимость освоения на O1-данных + факт
│         с шары; закрытый контур stCost; **не** O2 (планов нет)
│     ├─ 3.6.0 Prep: JAR 411 · UI Cursor · шара · dir=15        ✅
│     │         `/mnt/nb-win-share/femsq/excel/2026-1119/` key **15**
│     ├─ 3.6.1 UI Audits: type=5 ОА                             ✅
│     │         adt **15** · exec **1230** COMPLETED ~848 с
│     ├─ 3.6.2 UI Audits: type=6 АВ + type=3 аренда             ✅
│     │         adt **16**/1231 · adt **17**/1232 COMPLETED
│     │         (execute 16/17: GraphQL — hang fetchAudits UI)
│     ├─ 3.6.3 SQL smoke `spMstrg_2606` @507 · saveToTables=1   ✅
│     │         `@stCostKey` NULL/212/195/172/187 — **EXIT=0** ×5
│     ├─ 3.6.4 Аддитивность (закрытый контур)                   ✅
│     │         **лим** `ipgPn`/`ipgPnLim` + RS `ag_lim` — PASS
│     │         **план** ≈0 (UtPl=0) — OK
│     │         **факт** `ag_*` ожил (§3.7); аддитив stCost в RS →
│     │         [fn2-stcost-fact-rs](./chat-plan-26-1126-fn2-stcost-fact-rs.md)
│     └─ 3.6.5 Smoke B–D `@508–510` × stCost                   ✅ 2026-11-27
│               EXIT=0 ×15; agNN>0 на всех; §3.6 закрыт
│
│  └─ 3.7 Шаг 2 контракта ipgpSh → ag_* / §3.6.4               ✅
│         note: [26-1126-…-37](notes/26-1126-c2-o1-ipgpsh-step2-37.md)
│     ├─ 3.7.0 Note: диагноз + политика хвоста «нет в prev → 2» ✅
│     ├─ 3.7.1 prev ИП = **26** (2025 Д644)                     ✅
│     ├─ 3.7.2 UPDATE sh A–D + seed `ipgPnLim`←Sm*              ✅
│     │         COUNT(sh=4)=0; lim helper >0
│     ├─ 3.7.3 Повтор spMstrg_2606 @507; gate ag_* NN           ✅
│     ├─ 3.7.4 Аддитив лим из RS ✅; факт×stCost → 0094 ✅     ✅
│     ├─ 3.7.5 Контракт/код: default хвоста = **2**             ✅
│     │         DEFAULT_UNDEFINED_SH=2; §5.2 обновлён
│     └─ (шаг 3 ipgpSh из планов — **не здесь**) → §4.2.x / O2
│
│  ├─ 3.8 Алгоритм apply годовой ИП + money pre-pass           ✅ 2026-12-16
│  │      note: [26-1216-c2-o1-ipg-excel-to-db](./notes/26-1216-c2-o1-ipg-excel-to-db.md)
│  │      контракт §5.9 · закрыт; next LdM 6.10.6.4
│  │  ├─ 3.8.0 Design gate: note-алгоритм (mermaid, фазы)     ✅ 2026-12-16
│  │  ├─ 3.8.1 Контракт O1 §5.9 + правка §2.0.1 п.3           ✅ 2026-12-16
│  │  ├─ 3.8.2 BE: pre-pass в ImpIpgPointsApplyService        ✅ 2026-12-16
│  │  │         SKIP_EMPTY · DUP_CSTAGPN_MONEY · SKIP_LIM_MATCH
│  │  │         запрет insert нулевого Sm; nnn gaps survivors
│  │  ├─ 3.8.3 Unit: empty · 1+empty · multi ERROR ·           ✅ 2026-12-16
│  │  │         lim-match · UK skip — 14/14 DefaultImpIpg…
│  │  ├─ 3.8.4 Smoke sql_iii + UI Cursor browser               ✅ 2026-12-16
│  │  │         ipg **32** / load **13**; JAR **420**; applied=573
│  │  │         skippedEmpty=90; zeroSm=0; idempotent skip=573
│  │  │         UI: Пункты=573, gaps №; «Проверить» ready
│  │  │         ipg30: удалены 72 zeroSm без UtPl (осталось 18 с UtPl)
│  │  └─ 3.8.5 Changelog · next → LdM 6.10.6.4                 ✅ 2026-12-16
│
│  (спин-офф) факт RS × stCost — НЕ в C2:
│     [chat-plan-26-1126-fn2-stcost-fact-rs.md](./chat-plan-26-1126-fn2-stcost-fact-rs.md)
│
├─ 4. O2 — P2 1.3: помесячные планы и лимиты UtPl@stCost       🔶 2026-11-27
│     контракт: [26-1127-c2-o2-utpl-lim-contract.md](./notes/26-1127-c2-o2-utpl-lim-contract.md)
│  ├─ 4.00 Изучение шаблона Прил.1 + примеры 26-III            ✅
│  │      note: [26-1127-…-template-study](./notes/26-1127-c2-o2-utpl-template-study.md)
│  │      шара: `/mnt/nb-win-share/femsq/excel/2026-1127/ipg-utpl-26-III/`
│  │  ├─ 4.00.0 Артефакты на шаре (000/014/051/060)           ✅
│  │  ├─ 4.00.1 Scope: 52 виды / 53 цели; Стройки=**56**;     ✅
│  │  │         ПИР=**45**×2; **51**=фильтр _2606 (не в сетях)
│  │  │         Excel ИП = ветка **53**; ПИР-файл — 4.00.1a ☐
│  │  │         выгрузка: `excel/2026-1127/ipg-st-26-III/`
│  │  ├─ 4.00.2 Ось T (M→Q; limYear; минимум 12 мес.)         ✅
│  │  ├─ 4.00.3 Ось C (идеал vs минимум 212=195+172+187)      ✅
│  │  ├─ 4.00.4 Сверка; филиал 013; копейки A–C (ADR 012)     ✅
│  │  ├─ 4.00.4a Access LdM: поля Excel→ipgUtPlP (не LmMn)    ✅
│  │  └─ 4.00.5 Схема агрегаций → контракт O2                 ✅
│  ├─ 4.0 UI структуры затрат (процесс A, CRUD)                ✅
│  │      note: [26-1127-…-stcost-structure-40](./notes/26-1127-c2-o2-stcost-structure-40.md)
│  │      accept: […-40-accept](./notes/26-1127-c2-o2-stcost-structure-40-accept.md)
│  │  ├─ 4.0.0 Prep: инвентарь + scope CRUD                    ✅
│  │  ├─ 4.0.1 GraphQL+DAO stnType=2 (CRUD, stCostNm)         ✅
│  │  ├─ 4.0.2 UI клон Structure + охрана канона 212/195…     ✅
│  │  ├─ 4.0.3 Приёмка справочника (fnSt(3,214))              ✅
│  │  └─ 4.0.4 Чистка сирот stCost вне дерева                 ✅ 2026-12-22
│  │        note: [orphan](./notes/26-1222-c2-stcost-orphan-cleanup.md)
│  │        noM6: 11 узлов без сумм удалены; 174→227 однозначно
│  │        прод: инвентарь на FishEye, пакет MSSQL2012; не копировать ключи стенда
│  ├─ 4.1 Access UI→VBA (G3 UtPl) → migrate                    ✅
│  │      note: [26-1127-…-g3-utpl-access-41](./notes/26-1127-c2-o2-g3-utpl-access-41.md)
│  ├─ 4.2 GraphQL + UI LmMn / UtPlP; DoD A+B+G-agg            ✅
│  │      note: [26-1127-…-utpl-lmmn-42](./notes/26-1127-c2-o2-utpl-lmmn-42.md)
│  │      комбо UtPl фильтр iuplIpg=текущая ipg (контракт)     ✅
│  │      browser accept вкладки «Планы» → **§6.9.2 B**        ☐
│  │  └─ 4.2.x Шаг 3 ipgpSh из помесячных планов (бывш. 3.7.6) ☐
│  └─ 4.3 Приёмка _2606 + gate G-ip                            ✅
│         note: [26-1127-…-gip-2606-43](./notes/26-1127-c2-o2-gip-2606-43.md)
│
├─ 5. P2 1.4 — хвосты справочников (не закрытые в O1/O2)       ✅
│     note: [26-1127-…-p14-dict-tails-5](./notes/26-1127-c2-p14-dict-tails-5.md)
│     блокеров нет; residuals → backlog / §6 / §8.1
│
├─ 6. LdM — уточнение планов из Excel + сравнение сумм (G2)    🔶
│     note: [26-1127-…-o6-ldm-monf](./notes/26-1127-c2-o6-ldm-monf.md)
│     После O2; **не** годовая ИП. `impIpgLoadMonf`→`ipgUtPl`;
│     группа планов только на цепи. Аналог Form_ipg_gt_LdM_t.
│  ├─ 6.1 Inventory Access + migrate                          ✅
│  ├─ 6.2 Контракт Monf + non-goals                           ✅
│  ├─ 6.3 DDL `ags.impIpgLoadMonf` (DEV + MSSQL2012)          ✅
│  ├─ 6.4 GraphQL CRUD + UI «Загрузка ут. планов»             ✅
│  ├─ 6.5 Parse skeleton (якоря/лист/quarter)                 ✅ 014
│  ├─ 6.6 Apply → UtPlP + LmMn@212 (skeleton)                 ✅ 32/32
│  ├─ 6.6.1 Схема блоков шаблона/агентов (граф)               ✅ 2026-12-02
│  ├─ 6.6.2 Алгоритм table→DB (design gate)                   ✅ 2026-12-02
│  │         note: [26-1202-c2-ldm-table-to-db](./notes/26-1202-c2-ldm-table-to-db.md)
│  │         Prep · ProgPrep A–H (G двоящуры, H копейки) · Access §3.3
│  ├─ 6.6.3 DDL staging импорта (DEV + MSSQL2012)             ✅ 2026-12-02
│  │         Sh/Row noM6; SQL `26-1202-imp-ipg-load-monf-staging/`; GraphQL CRUD
│  ├─ 6.6.4 ProgPrep A–F: persist + id (B→C→D, E/F)          ✅ 2026-12-02
│  │         `progPrepImpIpgLoadMonf`; smoke 014: 301 rows, ROOT ipgPn 32/32
│  ├─ 6.6.5 ProgPrep G: двоящуры → филиал-носитель (ADR 013)  ✅ 2026-12-02
│  │         E Филиал→ogNmF exact; G `MonfDualBranchMerger`; unit 3/3
│  ├─ 6.6.6 ProgPrep H: FemsqMoney + AggAxis на staging       ✅ 2026-12-02
│  │         ось T Q→M12 / A→год / A-hard→blockHard; MVP без PART C
│  ├─ 6.6.7 Set-based MERGE UtPlP + LmMn@212                  ✅ 2026-12-02
│  │         `MonfStagingWriteSelector` + applyTotalMonths212; dual→max lim
│  ├─ 6.6.8 Smoke 014, затем 051 (двоящуры)                      ✅ 2026-12-02
│  │         014: 32→16 writers limMatch; 051 slice: 9→7; G multi не в срезе
│  ├─ 6.6.9 ProgPrep AGG + корзины + фазы UI                  🔶 · .12/.13/.14 ✅
│  │         notes: [agg-cost-b](./notes/26-1209-c2-ldm-agg-cost-b.md) ·
│  │           [four-baskets](./notes/26-1211-c2-ldm-progprep-four-baskets.md) ·
│  │           [ui-phases](./notes/26-1211-c2-ldm-ui-phases.md) ·
│  │           [hod §4](./notes/26-1209-c2-ldm-hod-log-catalog.md#progprep)
│  │         приоритет: **14**✅ → **13**✅ → **12**✅ · хвост **.9** / Compare
│  │         нумерация: только цифры; уровни = вложенность
│  │     ├─ 6.6.9.0 Design gate (AGG ≥1 · filter∩AGG · B0…B2) ✅ 2026-12-09
│  │     ├─ 6.6.9.1 DDL AGG-окон Monf (DEV + MSSQL2012)      ✅ 2026-12-09
│  │     │     `ags.impIpgLoadMonfAgg` noM6 OBJECT_ID=1805222923
│  │     ├─ 6.6.9.2 GraphQL CRUD AGG-окон                     ✅ 2026-12-09
│  │     │     queries/mutations ImpIpgLoadMonfAgg*; DAO/service
│  │     ├─ 6.6.9.3 UI «Общая»: AGG cost (≥1)                 ✅ 2026-12-09
│  │     │     вкладка + CRUD; smoke 051 r8–37 (iilmaKey=2)
│  │     ├─ 6.6.9.4 Gate AGG в ProgPrep; снять global-B       ✅ 2026-12-09
│  │     │     ERROR если AGG=0; L2 B0; stcStamped=0 до B1
│  │     ├─ 6.6.9.5 B1 stamp ∈ AGG ∩ iilmStcFilter            ✅ 2026-12-09
│  │     │     WARN filter∖AGG; `MonfAggCostStamp` + unit; monf8 stc=2
│  │     │  ├─ 6.6.9.5.1 UX C «Распознать cost» + review      ✅ 2026-12-09
│  │     │  │     (бывш. 5a) mutation + грид; soft gate ProgPrep
│  │     │  ├─ 6.6.9.5.2 Design gate AggRow (cost ≠ fSh)      ✅ 2026-12-09
│  │     │  │     (бывш. 5b) note §8/§9; без расширения окон схем
│  │     │  ├─ 6.6.9.5.3 DDL `impIpgLoadMonfAggRow`           ✅ 2026-12-09
│  │     │  │     (бывш. 5c) noM6 OBJECT_ID=2125224063 · SQL `…-agg-row/`
│  │     │  ├─ 6.6.9.5.4 DAO / GraphQL AggRow + обзор         ✅ 2026-12-09
│  │     │  │     (бывш. 5d) `impIpgLoadMonfAggRows`; deleteAgg→clear
│  │     │  ├─ 6.6.9.5.5 Extract Excel∈AGG → AggRow; B1       ✅ 2026-12-09
│  │     │  │     (бывш. 5e) `extractAggCostWindows` + `stampAggRows`
│  │     │  └─ 6.6.9.5.6 UI обзор из AggRow; smoke 051 r9–37  ✅ 2026-12-09
│  │     │        (бывш. 5f) monf3: 29/2 (172·187) WARN 195; fSh≥39
│  │     ├─ 6.6.9.6 B1s структура + B2 перенос + perf         ✅ 2026-12-10
│  │     │  ├─ 6.6.9.6.1 B1s AGG ↔ DAG stCost                 ✅ 2026-12-10
│  │     │  ├─ 6.6.9.6.2 B2 перенос whitelist ∪ → ROOT        ✅ 2026-12-10
│  │     │  └─ 6.6.9.6.3 ProgPrep updateBatch / dirty G–PART  ✅ 2026-12-10
│  │     │        smoke monf8 11с; B1s дыра 195
│  │     ├─ 6.6.9.7 Таксономия сетки + ручной stcKey          ✅ 2026-12-10
│  │     │  ├─ 6.6.9.7.1 MATCH…DUP · RU UI · detail           ✅ 2026-12-10
│  │     │  ├─ 6.6.9.7.2 Override AUTO/MANUAL + модалка       ✅ 2026-12-10
│  │     │  └─ 6.6.9.7.3 «Подготовить»=принятие; sibling→бэклог ✅
│  │     ├─ 6.6.9.8 Smoke 051 recognize+Hod (ALL)             ✅ 2026-12-10
│  │     │     29/29 manual=2; ProgPrep ~244с reuse; 060/014 → .9
│  │     ├─ 6.6.9.9 Явные колонки кода/имени (ADR 016)        ✅ 2026-12-16
│  │     │     iilmCodeColumn/NameColumn; 014 AF/AG; не суффикс `_СМР`
│  │     ├─ 6.6.9.10 Лог «Ход» L2 B0…B2 + краткий recognize   ✅ 2026-12-10
│  │     │     MonfAggCostLogStats; recognize→iilmResults; FE patch
│  │     ├─ 6.6.9.11 Разбор блоков AGG + ∪ + unique окон      ✅ 2026-12-10
│  │     │  ├─ 6.6.9.11.0 L1 агент/схемы · Итог ∪ · DDL ≤1    ✅ 2026-12-10
│  │     │  └─ 6.6.9.11.1 ∪∩filter · «вне профиля» · problems  ✅ 2026-12-11
│  │     │        TRIPLET smoke monf3: stamped=3 · problems=[];
│  │     │        MANUAL∉filter вне ∪; скрин `…-triplet-051.png`
│  │     ├─ 6.6.9.12 Читаемый «Ход» полного ProgPrep (C…PART) ✅ 2026-12-11
│  │           note: [26-1211-…-66912-…inventory](./notes/26-1211-c2-ldm-66912-progprep-hod-inventory.md)
│  │           smoke: [26-1211-…-669125-…](./notes/26-1211-c2-ldm-669125-progprep-hod-smoke.md)
│  │        ├─ 6.6.9.12.0 Инвентарь «Ход» monf3 vs §4.1       ✅ 2026-12-11
│  │        ├─ 6.6.9.12.1 B2: stCost на стройках + L2 лог     ✅ 2026-12-11
│  │        │     MonfB2HodLog: ∪/COST/stc/схемы/строек/PENDING
│  │        ├─ 6.6.9.12.2 C/D лог + сводка корзины 2          ✅ 2026-12-11
│  │        │     MonfCdHodLog; top кодов; без простыни C/D
│  │        ├─ 6.6.9.12.3 F / корзина 4 в логе                ✅ 2026-12-11
│  │        │     MonfFHodLog: PENDING/фильтр/доноры/сироты
│  │        ├─ 6.6.9.12.4 G / H / блоки / PART — лог RU       ✅ 2026-12-11
│  │        │     MonfGhpHodLog; H Q/A/A-hard/struct/ок; unit 7
│  │        └─ 6.6.9.12.5 Smoke полный «Подготовить» 051      ✅ 2026-12-11
│  │              TRIPLET+ALL · без D row · скрин G′/H/PART
│  │     ├─ 6.6.9.13 Четыре корзины + D-финал + Паспорта     ✅ 2026-12-11
│  │           note: [26-1211-…-four-baskets](./notes/26-1211-c2-ldm-progprep-four-baskets.md)
│  │           1 ROOT↔ipgPn · 2 очередь · 3 COST/PART · 4 прочее
│  │           UI = фаза «Паспорта» (**14**), не вкладка «Стройки»
│  │        ├─ 6.6.9.13.0 Design gate корзины + SE + UI-эскиз ✅ 2026-12-11
│  │        ├─ 6.6.9.13.0.1 Конвейер E→G′→D (+H после D)       ✅ 2026-12-11
│  │        │     G′ code+≥2 og; D skip merged_into; filter→D хвост
│  │        ├─ 6.6.9.13.0.2 I-block: classify/bounds без ipgPn ✅ 2026-12-15
│  │        │     MonfBlockClassify + bounds/PART до D; note [iblock](./notes/26-1215-c2-ldm-iblock-identity-gate.md)
│  │        ├─ 6.6.9.13.0.3 I-block C+T + G′ post-identity (2a) ✅ 2026-12-15
│  │        │     MonfBlockIdentityGate; G′ только identified ROOT
│  │        ├─ 6.6.9.13.1 GraphQL контракт корзин 2 и 4       ✅ 2026-12-11
│  │        │     `impIpgLoadMonfPassportBaskets`; unit 4/4; FE fetch
│  │        ├─ 6.6.9.13.2 UI фазы «Паспорта» (rebind / polish) ✅ 2026-12-11
│  │        │     rebind dialog; АД/ИД; schemeKey; row select
│  │        ├─ 6.6.9.13.3 «Принять lim из ipgPn» + SE         ✅ 2026-12-11
│  │        │     accept mutation; SE→last M; PART; unit 6
│  │        ├─ 6.6.9.13.4 «Ход»: сводки корзин 2/4 в D/F      ✅ 2026-12-11
│  │        │     MonfPassportBasketLog; F после PART; unit 3
│  │        ├─ 6.6.9.13.5 Smoke 051 очередь 2→1 (+ multi)     ✅ 2026-12-11
│  │        │     persist fix accept; note 669135
│  │        └─ 6.6.9.13.6 Матч δ=0 / unique-bypass → корз.2   ✅ 2026-12-17
│  │              допуск матча = 0; unique при lim≠Sm запрещён;
│  │              D clear stamp → корз.2; accept-lim (без порогов);
│  │              smoke monf9 · 7235 → N_excel **415/415**
│  │           ├─ 6.6.9.13.6.0 Design/sync note               ✅
│  │           ├─ 6.6.9.13.6.1 Matcher + ProgPrep D clear     ✅
│  │           ├─ 6.6.9.13.6.2 UI/Ход: δ видна (корз.2)       ✅
│  │           └─ 6.6.9.13.6.3 Smoke UI clean monf9 · 7235    ✅
│  │     └─ 6.6.9.14 Фазовая раскладка UI «Файл»             ✅ 2026-12-11
│  │           note: [26-1211-…-ui-phases](./notes/26-1211-c2-ldm-ui-phases.md)
│  │           фазы: Параметры|Разбор|Статьи|Паспорта|Ход
│  │           липкий тулбар; §6.12 п.4 канон
│  │        ├─ 6.6.9.14.0 Design gate                         ✅ 2026-12-11
│  │        ├─ 6.6.9.14.1 Перегруппировка вкладок → фазы 1–3+5 ✅ 2026-12-11
│  │        ├─ 6.6.9.14.2 Липкий тулбар пайплайна на Файл     ✅ 2026-12-11
│  │        ├─ 6.6.9.14.3 Каркас фазы 4 «Паспорта»            ✅ 2026-12-11
│  │        └─ 6.6.9.14.4 Accept оператора + правка §6.12 п.4 ✅ 2026-12-11
│  ├─ 6.6.10 Perf Apply: batch LmMn / одна connection         ✅ 2026-12-14
│  │         note: [26-1214-…-6610-apply-perf](./notes/26-1214-c2-ldm-6610-apply-perf.md)
│  │         корень: `upsertLmMnCell` = createConnection на ячейку (~31м monf3)
│  │     ├─ 6.6.10.1 DAO writeMonthsAtStc + replace series    ✅ 2026-12-14
│  │     │     DELETE(plPn,stc)+batch INSERT; ensure+wide на одной сессии
│  │     ├─ 6.6.10.2 Wire applyTotalMonths212 / applyMonthsAtStc ✅ 2026-12-14
│  │     └─ 6.6.10.3 Smoke Apply monf3 (замер wall)           ✅ 2026-12-14
│  │           GraphQL dryRun=false: **591 с** · applied=413 · errors=0
│  │           JDBC opens≈620 (1/writer); DoD ≪31м ✅
│  ├─ 6.6.11 Bulk Apply: #tmp + кэш plPn (A+B+C)              ✅ 2026-12-14
│  │         note: [26-1214-…-6611-apply-bulk](./notes/26-1214-c2-ldm-6611-apply-bulk.md)
│  │     ├─ 6.6.11.1 DAO writeMonthSeriesBatch (#tmp)         ✅ 2026-12-14
│  │     ├─ 6.6.11.2 Service normalize + applyMonthSeriesBatch ✅
│  │     ├─ 6.6.11.3 Wire ImpIpgLoadMonfApplyService          ✅
│  │     └─ 6.6.11.4 Smoke monf3                              ✅ **30 с** · series=1392 · errors=0
│  ├─ 6.7 Sum compare / G-ip                                  ✅ 2026-12-02
│  │         `compareImpIpgLoadMonf`; 014 T/Ex 16/16 G-ip 0; 051 T/Ex 7/7
│  │     └─ 6.7.x Apply/Compare gate: ∀m ΣPART(m)=212(m); read pass==0 ✅ 2026-12-15
│  ├─ 6.8 HTML-лог + polish UI                                ✅ 2026-12-02
│  │         ImpIpgLoadLogContext spans → iilmResults; UI ProgPrep/Compare + «Ход»
│  └─ 6.9 PART C / F write / …                                🔶
│     ├─ 6.9.1 Полная загрузка stCost + фильтр UI             ✅ 2026-12-02
│     │     note: [26-1202-…-69-stcost-part](./notes/26-1202-c2-ldm-69-stcost-part.md)
│     │  ├─ 6.9.1.1 Контракт / non-goals                      ✅
│     │  ├─ 6.9.1.2 Блок ROOT blockStart/End                  ✅
│     │  ├─ 6.9.1.3 Реестр loadable stcKey (GraphQL)          ✅
│     │  ├─ 6.9.1.4 Профиль iilmStcFilter                     ✅
│     │  ├─ 6.9.1.5 ProgPrep COST→ROOT + filter               ✅
│     │  ├─ 6.9.1.6 Политика write (без clear PART)           ✅
│     │  ├─ 6.9.1.7 MERGE PART + applyMonthsAtStc             ✅
│     │  ├─ 6.9.1.8 Compare PART / ось C                      ✅
│     │  ├─ 6.9.1.9 UI пресеты ALL/Тройка (+ CUSTOM later)    ✅ MVP
│     │  └─ 6.9.1.10 Smoke 014/051 + регрессия @212           ✅
│     ├─ 6.9.2 UI-smoke A+B (Cursor browser ≈ оператор)       ✅ 2026-12-03
│     │     note: [26-1202-…-692-ui-smoke-ab](./notes/26-1202-c2-ldm-692-ui-smoke-ab.md)
│     │  ├─ 6.9.2.0 Контракт / DoD A+B / запреты              ✅ 2026-12-02
│     │  ├─ 6.9.2.1 Prep: FE→Boot, шара, UI→noM6              ✅
│     │  ├─ 6.9.2.2 (опц.) data-test ячейки грида + monf UtPl ⏭
│     │  ├─ 6.9.2.3 A: LdM 014 TRIPLET полный цикл            ✅ T/PART/C 16/48/16
│     │  ├─ 6.9.2.4 B: грид «Планы» месяц + откат             ✅ 205/14278 м.6
│     │  ├─ 6.9.2.5 (опц.) 051 slice                         ⏭
│     │  └─ 6.9.2.6 Фиксация note + журнал                   ✅
│     └─ 6.9.3 Филиалы LdM: колонка + алиасы (зона агента)   ✅ 2026-12-03
│           note: [26-1203-…-branch-alias](./notes/26-1203-c2-ldm-branch-alias.md)
│        ├─ 6.9.3.0 Контракт / UNIQUE(ag, alias) / non-goals  ✅ 2026-12-03
│        ├─ 6.9.3.1 DDL iilmBranchColumn                     ✅
│        ├─ 6.9.3.2 DDL ipgLdMOgAlias + UNIQUE               ✅
│        ├─ 6.9.3.3 GraphQL Monf + CRUD алиасов              ✅
│        ├─ 6.9.3.4 ProgPrep E: колонка + lookup alias       ✅
│        ├─ 6.9.3.5 UI поле колонки на Monf                  ✅
│        ├─ 6.9.3.6 UI справочник алиасов                    ✅
│        ├─ 6.9.3.7 Unit trim / skip                         ✅
│        └─ 6.9.3.8 Smoke 051 slice без правки Excel         ✅
│     ├─ 6.10 Операторский accept UI LdM (три файла)         🔶
│           note: [26-1203-…-610-operator-ui-accept](./notes/26-1203-c2-ldm-610-operator-ui-accept.md)
│           Метод: агент = 1 указание; оператор = Cursor browser; вместе разбор/UI
│           Откат noM6: utPl 207 / monf 4 / Apply 060 удалены (2026-12-03)
│           2026-12-07: возобновлён после §6.13 ✅ на новом UI
│           2026-12-08: 6.10.6 глубина лога; **1.4** = Разобрать на 3 файлах (объём)
│        ├─ 6.10.0 Контракт / метод оператора                ✅ уточнён
│        ├─ 6.10.1 Prep: Boot, шара, UI→noM6                 ✅ 2026-12-03
│        ├─ 6.10.2 Фаза A · 014 (пошагово)                   ✅ 2026-12-07
│        ├─ 6.10.3 Фаза A · 051                              ✅ 2026-12-07
│        ├─ 6.10.4 Фаза A · 060 (создание Monf в UI)         ✅ 2026-12-07
│        ├─ 6.10.5 Доработки UI «Ход» (оператор)             ✅
│        │     ├─ 6.10.5.1 Тулбар 4 слота; ProgPrep→Подготовить;
│        │     │     Проверить/Применить стопкой; шапка L/R;
│        │     │     без «Ход загрузки»; hints; Применить warning ✅ 2026-12-07
│        │     ├─ 6.10.5.2 L0 «1..4.»; replace журнала; заглушки
│        │     │     неактивных; ImpIpgMonfStageLog              ✅ 2026-12-07
│        │     ├─ 6.10.5.3 Семантика журнала: 1..N−1 сохранить
│        │     │     + «не обновлялся»; N перезаписать;
│        │     │     N+1..4 сброс заглушками                     ✅ 2026-12-08
│        │     └─ 6.10.5.4 Слот Проверить/Применить: подписи
│        │           в 1 ряд; muted warning «Применить»         ✅ 2026-12-08
│        ├─ 6.10.6 Глубина «Ход» · иерархия лога (monf 2)     🔶
│        │     │   канон: notes/26-1209-c2-ldm-hod-log-catalog.md
│        │     ├─ 6.10.6.0 Контракт L0..Ln / open·collapse /
│        │     │     summary vs body; non-goals                  ✅ 2026-12-08
│        │     ├─ 6.10.6.1 Кнопка 1 · Разобрать — лог вглубь  🔶
│        │     │     ├─ 6.10.6.1.1 Инвентарь текущего L0/L1
│        │     │     │     Parse (снимок + разбор)               ✅ 2026-12-08
│        │     │     ├─ 6.10.6.1.2 Целевое дерево лога Parse
│        │     │     │     (+ поправки §4.4)                      ✅ 2026-12-08
│        │     │     ├─ 6.10.6.1.2a Рамка «Разобрать»: fSh gate ·
│        │     │     │     staging · вкладка · без auto-Sh       ✅ 2026-12-08
│        │     │     ├─ 6.10.6.1.2b Середина Parse: отсев +
│        │     │     │     Row/RowRev (§4.5)                     ✅ 2026-12-08
│        │     │     ├─ 6.10.6.1.3 Spans + persist Row+RowRev +
│        │     │     │     вкладки + unit + ProgPrep no-auto     ✅ 2026-12-08
│        │     │     └─ 6.10.6.1.4 Accept · 3 файла · объём (§4.6) ✅ 2026-12-08
│        │     │           ├─ 1.4.0 DoD / измерения / heartbeat ✅
│        │     │           ├─ 1.4.1 batch + прогресс в «Ход»     ✅ 2026-12-08
│        │     │           ├─ 1.4.2 Excel только ∈ fSh          ✅ 2026-12-08
│        │     │           ├─ 1.4.3 прогон 014 · измерить       ✅ 2026-12-08
│        │     │           ├─ 1.4.4 прогон 051 · измерить       ✅ 2026-12-08
│        │     │           ├─ 1.4.5 прогон 060 · измерить       ✅ 2026-12-08
│        │     │           └─ 1.4.6 сводка → закрытие 1.4      ✅ 2026-12-08
│        │     ├─ 6.10.6.2 Кнопка 2 · Подготовить — каркас L1
│        │     │     + accept                                   ✅ 2026-12-09
│        │     │     эволюция B (AGG) → **§6.6.9** (не дублировать WBS)
│        │     ├─ 6.10.6.3 Кнопка 3 · Проверить|Применить —
│        │     │     L1 Режим/Отбор/Запись/PART; dry monf3     ✅ 2026-12-10
│        │     ├─ 6.10.6.4 Кнопка 4 · Сравнить — L1 осей/
│        │     │     PART/G-ip + perf bulk LmMn                 ✅ 2026-12-14
│        │     ├─ 6.10.6.5 Сквозной 1→4 на monf 2 + фиксация
│        │     │     контракта (хвосты → 6.10.9)               ✅ 2026-12-16
│        │     │     note: [26-1216-…-61065-…](./notes/26-1216-c2-ldm-61065-monf2-e2e.md)
│        │     │     AggRow code>64 (шапка AF) → null; JAR 421
│        │     ├─ 6.10.6.6 Метки времени / длительность (A3·B0) ✅ 2026-12-14
│        │     │     note: [26-1214-…-61066-…](./notes/26-1214-c2-ldm-61066-hod-timestamps.md)
│        │     │     L0 start; closing L0/L1+ end+t=; B1 отложен
│        │     ├─ 6.10.6.7 Читаемость Gate «Ход» (структура затрат) ✅ 2026-12-14
│        │     │     MonfGateHodLog: «Проверка исходных данных»; без Gate/fSh/AGG
│        │     ├─ 6.10.6.8 Читаемость статьи/коды строек (B→C) ✅ 2026-12-14
│        │     │     MonfB2HodLog / MonfCdHodLog: без ∪/stc/shN/cstAgPn в summary
│        │     ├─ 6.10.6.9 Читаемость E / G′ (филиалы, двоящуры) ✅ 2026-12-14
│        │     │     MonfEHodLog · MonfGhpHodLog G1; сырой 051 на шаре 2026-1214
│        │     ├─ 6.10.6.10 Читаемость «Окна схем» Parse       ✅ 2026-12-14
│        │     │     MonfParseShHodLog: без main/zeroLim/fSh/RowRev
│        │     ├─ 6.10.6.11 Читаемость разбора блоков AGG      ✅ 2026-12-15
│        │     │     MonfAggBlocksLog RU: без ∪/stamped/AggRow/stc=
│        │     ├─ 6.10.6.12 Читаемость G′ двоящур (L3)         ✅ 2026-12-15
│        │     │     MonfGhpHodLog.appendGroupSpans; PENDING→G′
│        │     └─ 6.10.6.13 G′ семантика строк / I-block «Ход»  🔶 фаза 0 ✅
│        │           «слито строк» · «уже слито»; ∩ stc — после .0.3
│        ├─ 6.10.7 Регрессия 051 + «Ход» (после / ≈1.4.4)   ✅ 2026-12-21
│        │     note [6107](./notes/26-1221-c2-ldm-6107-regression-051.md)
│        │     контур clean: ipg**33** · UtPl**211** · monf**9** · JAR **422** · склад 051- **415**
│        │     ├─ 6.10.7.0 Предусловие: pn051=415 · sh=4=0 · Boot noM6     ✅
│        │     ├─ 6.10.7.1 Разобрать → Подготовить → accept 7235 → Применить ✅ 415/415
│        │     ├─ 6.10.7.2 Сравнить: lim 415 · PART 743/744 ACCEPT · L0=4 ✅
│        │     ├─ 6.10.7.3 Покрытие N_excel 415/415 · склад 415 без фантомов ✅
│        │     └─ 6.10.7.4 UI «Ход» L0×4 + note + docs                    ✅
│        ├─ 6.10.8 Регрессия 060 + «Ход» (после / ≈1.4.5)   ☐
│        ├─ 6.10.9 Аудит «Ход» + хвосты (+ вширь при нужде)  🔶
│        │     хвосты с [61065](./notes/26-1216-c2-ldm-61065-monf2-e2e.md); канон [hod §7](./notes/26-1209-c2-ldm-hod-log-catalog.md)
│        │     ├─ 6.10.9.0 Инвентарь хвостов (вердикт/действие/критерий) ✅ 2026-12-21
│        │     │     note [61090](./notes/26-1221-c2-ldm-61090-tails-inventory.md)
│        │     │     **FIX** 32 фантома · B1s 195 ACCEPT · GIP/PASSPORT сняты
│        │     ├─ 6.10.9.1 Точечные хвосты Prep (фантомы · DUP · корзина 4) ✅ 2026-12-21
│        │     │     note [61091](./notes/26-1221-c2-ldm-61091-phantom-fix.md)
│        │     │     retarget `ipgpSh` без клона Sm · склад 051- **415** · DUP снят · корз.4/B1s leave
│        │     ├─ 6.10.9.2 «Вширь» полный 014 (по решению после .0) ☐
│        │     │     1→4 fSh 180…13233 **или** «не нужно / после 6.10.7»
│        │     │     владелец 2026-12-21: сначала дочитать «Ход» (не стартовать 014)
│        │     ├─ 6.10.9.3 Аудит «Ход» vs каталог + закрытие   ✅ 2026-12-23
│        │           чеклист Prep ✅ · оператор согласовал чтение · [61093c](./notes/26-1223-c2-ldm-61093-operator-accept.md) · [61093a](./notes/26-1223-c2-ldm-61093-hod-catalog-audit.md) · UX-хвосты → **6.10.10**
│        │           ├─ 6.10.9.3.1 Привязка пунктов ИП + вкладка «Сверка с ИП» ✅ 2026-12-21
│        │           │     note [61093](./notes/26-1221-c2-ldm-61093-bind-sverka-hod.md)
│        │           │     без буквы D · очередь/вне сверки · monf9 415/415
│        │           ├─ 6.10.9.3.2a Согласование года с месяцами + пункт ИП на статьи ✅ 2026-12-22
│        │           │     note [610932](./notes/26-1222-c2-ldm-610932-year-months-hod.md)
│        │           │     без буквы H · год при A не менять · monf9 415/415
│        │           ├─ 6.10.9.3.2b Строки вне сверки с ИП ✅ 2026-12-22
│        │           │     note [610932b](./notes/26-1222-c2-ldm-610932b-outside-sverka-hod.md)
│        │           │     без буквы F · без повтора 3431 в «Проблемы» · monf9 3431
│        │           ├─ 6.10.9.3.2c Фильтр сложения stCost + UI ✅ 2026-12-22
│        │           │     note [610932c](./notes/26-1222-c2-ldm-610932c-stc-filter-tree.md)
│        │           │     сверку включает оператор · голый ALL без сверки · без авто 195/182
│        │           │     smoke monf9: ALL 415 без C · TRIPLET 237 ошибок · PART:4 415/415
│        │           ├─ 6.10.9.3.2d UI фильтра: дерево без ручного родителя ✅ 2026-12-22
│        │           │     note [610932d](./notes/26-1222-c2-ldm-610932d-stc-filter-ui.md)
│        │           │     схлопывание cost-net · без заготовок и loadAll · lookup как _2606
│        │           ├─ 6.10.9.3.2e Фильтр объёма ALL для 051 + Prep ✅ 2026-12-22
│        │           │     note [610932e](./notes/26-1222-c2-ldm-610932e-all-volume-051-filter.md)
│        │           │     фильтр #5 · 27 ключей · COST 4175 · I-block 414/415 · ipgPn 415
│        │           ├─ 6.10.9.3.2.6 Имя «Подрядные работы» → 195 · агрегация → фильтр → распознание ✅ 2026-12-22
│        │           │     note [6109326](./notes/26-1222-c2-ldm-6109326-agg-filter-recognize.md)
│        │           │     SQL `26-1222-stcost-nm-podryad-195` · фильтр #6 · 195=182+169 · Prep I-block 414/415
│        │           ├─ 6.10.9.3.2.7 Проверка результатов коммита `d7369fe` ✅ 2026-12-23
│        │           │     note [6109327](./notes/26-1223-c2-ldm-6109327-verify-d7369fe.md)
│        │           │     каталог · фильтр #6 · блоки 195=182+169 · 051-2005420 · unit 26/26
│        │           ├─ 6.10.9.3.2.8 Карточка отказа I-block · строки пустого родителя ✅ 2026-12-23
│        │           │     note [6109328](./notes/26-1223-c2-ldm-6109328-iblock-operator-card.md)
│        │           │     2669: строки 99/106/109 · «Всего 3» · 5420 без тревоги · I-block 414/415
│        │           ├─ 6.10.9.3.2.9 Closing «не завершена» · карточки строек · нумерация «Хода» ✅ 2026-12-23
│        │           │     note [6109329](./notes/26-1223-c2-ldm-6109329-l0-closing-hod.md)
│        │           │     L0/L1/L2 «не завершена» · 2.1.7.1 · лимит 10 · детали — 2.1.7
│        │           ├─ 6.10.9.3.2.10 Рамка L1 «До сопоставления с пунктами ИП» ✅ 2026-12-23
│        │           │     note [61093210](./notes/26-1223-c2-ldm-61093210-l1-before-ipgp.md)
│        │           │     2.1.5 границы блоков · 2.1.6 статьи к записи · Проблемы без ложного B1s
│        │           ├─ 6.10.9.3.2.11 Рамка L1 «Сопоставление с пунктами ИП» ✅ 2026-12-23
│        │           │     note [61093211](./notes/26-1223-c2-ldm-61093211-l1-after-ipgp.md)
│        │           │     лист привязки внутри 2.2.1 · closing WARNING · пунктов ИП · к записи 414
│        │           ├─ 6.10.9.3.2.12 Хвосты L2: 2.1.1 · 2.1.2.1 · 2.1.7 ✅ 2026-12-23
│        │           │     note [61093212](./notes/26-1223-c2-ldm-61093212-l2-tails.md)
│        │           │     без PART/ROOT · без r9–37 и «ключ» · «прошли проверку»
│        │           ├─ 6.10.9.3.2.13 Имя фильтра в «Ходе» как на «Параметрах» ✅ 2026-12-23
│        │           │     note [61093213](./notes/26-1223-c2-ldm-61093213-filter-name-hod.md)
│        │           │     `051 закрытый 195=182+169 · сверка` · без `Фильтр #6`
│        │           ├─ 6.10.9.3.2.14 Читаемое округление копейки в 2.1.7 / 2.2.2 ✅ 2026-12-23
│        │           │     note [61093214](./notes/26-1223-c2-ldm-61093214-quantum-hod.md)
│        │           │     без «изменено строк» и `I-block row` · 7235 остаётся отказом оператору
│        │           ├─ 6.10.9.3.2.15 Closing 2.1.7 «год не сошёлся» считает отказ года ✅ 2026-12-23
│        │           │     note [61093215](./notes/26-1223-c2-ldm-61093215-year-mismatch-hod.md)
│        │           │     `год не сошёлся 1` как в 2.2.4 · 7235 tAuthor · без автоfix
│        │           ├─ 6.10.9.3.2.16 Развёрнутые фразы года в 2.1.7 / 2.2.2 / 2.2.4 ✅ 2026-12-23
│        │           │     note [61093216](./notes/26-1223-c2-ldm-61093216-year-wording-hod.md)
│        │           │     «год оставлен как в файле» · «год не равен сумме месяцев»
│        │           ├─ 6.10.9.3.2.17 «сумма года оставлена как в файле» в 2.1.7 / 2.2.2 ✅ 2026-12-23
│        │           │     note [61093217](./notes/26-1223-c2-ldm-61093217-year-sum-wording-hod.md)
│        │           │     пара «сумма года / сумма месяцев» · сверка «год не равен сумме месяцев» без изменений
│        │           └─ 6.10.9.3.2 Чеклист Prep vs каталог ✅ 2026-12-23 · [61093a](./notes/26-1223-c2-ldm-61093-hod-catalog-audit.md)
│        │     ├─ 6.10.9.4 Эталон 051 с прода · «Разобрать» monf9 ✅ 2026-12-23
│        │           note [etalon-parse](./notes/26-1223-c2-ldm-etalon-051-parse.md)
│        │           путь 2026-1214 · окна 39–128 / 130–12729 · staging 4628 · двоящуры на «Своде»
│        │     └─ 6.10.9.5 Эталон 051 · «Подготовить» monf9 ✅ 2026-12-23
│        │           note [etalon-prep](./notes/26-1223-c2-ldm-etalon-051-prep.md)
│        │           I-block 2669 + 7235 · двоящуры 3 · closing не завершена
│        ├─ 6.10.10 Фиксация; next §8                         ☐
│        └─ 6.10.11 Полный прогон 051 на копии эталона        🔶
│              note [61011](./notes/26-1224-c2-ldm-61011-copy-run-051.md)
│              после **6.11.9** · эталон не править · сначала as-is, затем копия
│              прогон A: **6.11.9.3–.6 ✅** на эталоне as-is · ошибки 8 / 2669 / 7235 видны в «Покрытии» / «Сравнить»
│              прогон B: копия + три правки · полный цикл до достоверного плана
│              UI 1→4 · Покрытие «Итоги агента» · сверка UtPl ≡ ipgPn ≡ итоги
│              ├─ 6.10.11.1 Копия эталона · SHA256 оригинала     ✅ 2026-12-24
│              │     `…_work_26-1224.xlsx` · SHA256 эталона `ae29b894…54fa9f` · путь monf 9 — **6.10.11.3**
│              ├─ 6.10.11.2 Правки копии: 2669 родитель 233 · 7235 месяцы к году · 8 «ВСЕГО» год/месяцы 2ε_q ✅ 2026-12-24
│              │     `2669` строка **106** ✅ год 3 · месяцы как **105** · итог **15** +3
│              │     `7235` **9640/9656/9657** ✅ · строка **8** сошлась · строка **24** δ +2e−8
│              │     подгон `+1e−8` снят: итоги `SUMIF`, файл не подгонять
│              ├─ 6.10.11.3 monf9 путь копии · окно итогов 8–37 ✅ 2026-12-24
│              │     UI «Параметры» · GraphQL `filePath` копия `_work_26-1224` · AGG **8–37** · эталон SHA256 прежний
│              ├─ 6.10.11.4 UI Разобрать→Распознать→Подготовить→Проверить→Сравнить · без Apply ✅ 2026-12-24
│              │     staging **4629** (+строка **106**) · блоки строек **418/418** · лимит файла **415/415**
│              │     итоги: отказ строки **24** · PART **737/4171** · C **178/415** склад Apply · UtPl **211** без записи
│              └─ 6.10.11.5 Покрытие · Ход · тройная сверка     ☐
│     ├─ 6.11 Покрытие LdM (Rslt) vs Access                   🔶 MVP UI ✅ · .11.5–.11.8 ✅ · **.11.9 ✅**
│           note: [26-1203-…-611-coverage-rslt](./notes/26-1203-c2-ldm-611-coverage-rslt.md)
│           A: все ipgPn vs UtPlP сессии; lazy; зерно+agg
│           ADR 015 · [scheme-split](./notes/26-1216-c2-ldm-scheme-split.md) · taxonomy
│        ├─ 6.11.0 Контракт / A / lazy / grain / non-goals    ✅ 2026-12-03
│        ├─ 6.11.1 Индексы + план запроса (зерно)            ✅ 2026-12-15
│        ├─ 6.11.2 GraphQL query покрытия                    ✅ 2026-12-15
│        ├─ 6.11.3 UI панель «Покрытие» + фильтр + lazy      ✅ 2026-12-15
│        ├─ 6.11.4 Smoke 014/051 + multi-Monf lim TBD        ✅ 2026-12-17
│        │     N_excel accept (0.16.143): **414** = sitePass **393** + PASSPORT×18 + GIP×3
│        │     taxonomy: [26-1216-…-taxonomy](./notes/26-1216-c2-ldm-coverage-fail-taxonomy.md)
│        │     ├─ 6.11.4.1 Re-verify 051 N_excel после §3.8/monf2   ✅ 2026-12-17
│        │     │     JAR 421 · monf3: excel **414** / sitePass **393** / PASSPORT **18** /
│        │     │     GIP **3** · unexpected=0 · stubAfterPlan=0 · 2384/2669×2 sitePass
│        │     ├─ 6.11.4.2 Sync notes §6.11 + критерии приёмки .4   ✅ 2026-12-17
│        │     │     coverage-rslt §6.11.4.1–.2; taxonomy re-verify; UI smoke Покрытие
│        │     ├─ 6.11.4.3 Развилка после .4.1 PASS                ✅ → **.4.4**
│        │     │     выбрано: smoke 014 (закрыть §6.11.4 до полировки «Ход»)
│        │     └─ 6.11.4.4 Smoke 014 покрытие + multi-Monf switch  ✅ 2026-12-17
│        │           UI+GQL monf2 N_excel **6**/6 · UtPl **#209**; monf3 **414**/393/18 · #206
│        │           полная multi-Monf lim — отложено (приоритет §2)
│        ├─ 6.11.5 Оси T/C + sitePass в зерне (pass==0)      ✅ 2026-12-15
│        │     sumLm212 · sumParts · axisTOk/COk · sitePass; read ==0;
│        │     smoke **051-** sitePass **399**/413 · missing 63 · δ6 · C−11;
│        │     матрица статья×месяц → §6.7.x / Apply gate
│        ├─ 6.11.6 Покрытие agg агент×схема (GrAgSh) + sh=4 ✅ 2026-12-16
│        │     GQL agShRows · stubScheme*/stubAfterPlan*; UI подвкладки Зерно|Агент×схема
│        ├─ 6.11.7 LdM split stub→схемы (ProgPrep/Apply)     ✅ 2026-12-16
│        │     Sm ∝ lim · matcher (code,sh); 2384/2669 → 2 ipgPn; Apply 414/414; sitePass×4
│        ├─ 6.11.8 Фильтр оператор+поле · дерево агент→схема ✅ 2026-12-21
│              note [6118](./notes/26-1221-c2-ldm-6118-coverage-filter-tree.md)
│              после **6.10.7**
│              ├─ 6.11.8.A feQuLib: filterKind + оператор у поля · bump · unit ✅
│              │     `columnFilters` остаётся Record string; число: `"op\\tvalue"` (op default `eq`)
│              │     parse млн: запятая/точка · сравнение `roundMln` · server `@request` тот же контракт
│              ├─ 6.11.8.B FEMSQ: check-fequlib · AgSh → FemsqTreeList · smoke δ=0 ✅
│              └─ 6.11.8.C FEMSQ: зерно Покрытия на тот же filterKind ✅
│                    хвост вне .8: снова включить money-фильтр Leaves (сейчас filterable:false)
│        └─ 6.11.9 Покрытие: итоги агента (год · месяцы · структура) ✅ 2026-12-24
│              note [6119](./notes/26-1224-c2-ldm-6119-agent-totals-coverage.md)
│              дыра: нет контроля «план ≡ итоги агента при согласованном блоке»
│              ├─ 6.11.9.0 Контракт / дыра / non-goals           ✅ 2026-12-24
│              ├─ 6.11.9.1 Staging: «Всего» + месяцы AggRow · DDL MSSQL2012 ✅ 2026-12-24
│              ├─ 6.11.9.2 Prep: внутренняя сверка блока + «Ход» ✅ 2026-12-24
│              ├─ 6.11.9.3 Coverage GraphQL + UI «Итоги агента» ✅ 2026-12-24
│              │     эталон as-is · вердикт «противоречие блока итогов» · Excel не править
│              │     JAR 431 · GQL+UI monf9 · отказ строки 8 · склад UtPl 211 только 172/187/212
│              ├─ 6.11.9.3.1 Подписи сверки на вкладках Покрытия ✅ 2026-12-24
│              │     колонка «Сверка»: совпало / округление / не сошлось / нет разбивки
│              │     зерно и агент×схема: русские причины и колонки, без букв A/Q
│              ├─ 6.11.9.3.2 Фильтр 051: вложенные статьи — слагаемые ✅ 2026-12-24
│              │     PART **7** `051 закрытый 172=233+227 · 187=дети` · 29 ключей SUM · #6 сохранён
│              │     as-is: отказ строки 8 · 233≠дети δ −3 · 172≠233+227 δ +3 · эталон не править
│              ├─ 6.11.9.3.3 UI «Итоги агента»: раскладка и читаемый отказ ✅ 2026-12-24
│              │     список проблем со скроллом · таблицы видны · строки как в «Ходе» `2.1.9`
│              │     «Сверка» строки учитывает структуру фильтра · месяцы «Всего» на своей подвкладке
│              │     JAR 432 · monf9: строки 14/15 «не сошлось» · зерно и агент×схема видны
│              ├─ 6.11.9.4 Compare: Σ UtPl vs итоги агента     ✅ 2026-12-24
│              │     «Ход» `4.7` · вердикт как на «Покрытии» · JAR 433 · as-is противоречие блока
│              ├─ 6.11.9.5 Smoke monf9 эталон as-is, без Apply ✅ 2026-12-24
│              │     прогон A: отказы 8 / 2669 / 7235 · «Ход» / «Покрытие» / «Сравнить» · противоречие блока
│              │     UtPl 211 без записи 415 · эталон SHA256 прежний · зерно 178/415 — склад прошлого Apply
│              └─ 6.11.9.6 Подписи Compare / подвала / контура ✅ 2026-12-24
│                    L1 4.2–4.7 без T/Ex/G-ip/PART/C-m · фильтр по имени · JAR 434 · UI+GQL
│     ├─ 6.12 Раскладка UI LdM + «Сессии загрузки»           ✅ 2026-12-04
│           note: [26-1203-…-612-ui-layout](./notes/26-1203-c2-ldm-612-ui-layout.md)
│        ├─ 6.12.0 Контракт (решения 1–7)                    ✅ 2026-12-03
│        ├─ 6.12.1 Вкладка «Сессии загрузки» FemsqTable      ✅
│        ├─ 6.12.2 Shell: rename, полосы, Общая/Ход/Покрытие ✅
│        ├─ 6.12.3 Общая: поля + CRUD Monf + алиасы         ✅
│        ├─ 6.12.4 Общая: fSh + справочник ipgSh            ✅
│        ├─ 6.12.5 Ход: toolbar пайплайна + лог             ✅
│        └─ 6.12.6 Операторский accept (с замечаниями→6.13) ✅ 2026-12-04
│     └─ 6.13 UI polish UtPl/LdM после accept                ✅ 2026-12-07
│           note: [26-1204-…-613-ui-polish](./notes/26-1204-c2-ldm-613-ui-polish.md)
│           Access группы: 2 уровня (группа → вложенные планы) → FemsqTreeList
│        ├─ 6.13.0 Контракт / решения 1–7                    ✅ 2026-12-04
│        ├─ 6.13.1 Enrich лукап UtPl (GQL+FE util)           ✅ 2026-12-04
│        ├─ 6.13.2 Заметка-подвкладка; og-lookup алиасов     ✅ 2026-12-04
│        ├─ 6.13.3 Раскладка Файл/Покрытие/Настройки + PART ✅ 2026-12-04
│        ├─ 6.13.4 Объединить «Планы»+«Группы» (Table+Tree) ✅ 2026-12-04
│        ├─ 6.13.5 CRUD ipgSh на Общее ИПГ                  ✅ 2026-12-04
│        │     2026-12-04 accept: решение A — подвкладки Лимиты|Группы
│        └─ 6.13.6 Операторский accept §6.13                ✅ 2026-12-07
│
├─ 7. P2 2.1.0 — периоды RA и отправители (G5)                 ✅ 2026-12-03
│     note: [26-1203-…-g5-ra-period-sender](./notes/26-1203-c2-g5-ra-period-sender.md)
│     MVP: CRUD `ra_period` + read-list отправителей (distinct og);
│     полный UI `yyyy_ra_period_f` (RA/RC/суммы) → C3, не D1.1
│  ├─ 7.0 Контракт / DoD / non-goals + рамка В5               ✅ 2026-12-03
│  ├─ 7.1 Access inventory+VBA+migrate (period*, sender)      ✅ 2026-12-03
│  ├─ 7.2 GraphQL + service CRUD `ra_period`                  ✅ 2026-12-03
│  ├─ 7.3 UI список/форма периодов (y/m/p; дата computed)     ✅ 2026-12-03
│  ├─ 7.4 Отправители периода: distinct og (без CRUD таблицы) ✅ 2026-12-03
│  ├─ 7.5 Unit + smoke noM6 (period→lookup; senders list)     ✅ 2026-12-03
│  └─ 7.6 Фиксация note + журнал + business-processes 2.1.0   ✅ 2026-12-03
│
└─ 8. Закрытие вехи D1.1                                       ☐ (после §6.10; 6.11 → бэклог если не закрыт)
   ├─ 8.1 business-processes.md (FEMSQ 1.1–1.4; 2.1.0 уже ✅)   ☐
   ├─ 8.2 Журнал + 0081 completed + реестр §5                  ☐
   └─ 8.3 Хвосты → бэклог / C3 (O3 факт) / C5 (O4 отчёты)      ☐
```


**Сшивка с дорожной картой:** O1–O2 = C2/D1.1 · O3 факт = C3/D1.2 · O4 отчёты = C5 (в D1.3).

Артефакты описания Access по этапам — в плане или рядом (`docs/development/notes/...`), без обязательной правки всего `registry.md`.

---

## 2.0.1 Процесс ввода ИП (зафиксировано владельцем, 2026-11-20)

Образцы: шара `excel/2026-1120/ipg-sql-load/` · DDL staging-образца `tbl.txt` → `ags.[impIpg_2026-3]` (исторический плоский лист `sql`).

### A. Как на проде сейчас (фон, не цель FEMSQ)

```text
Excel (лист «sql», stiKey вручную в dag)
    │  SSMS → Tasks
    ▼
ags.impIpg_YYYY-N
    │  Access: INSERT вручную
    ├─①  ipgPn
    ├─②  ipgStPn
    └─③  importIpgSt_*   ← суррогат вместо _2606; в FEMSQ НЕ переносим
```

### B. Целевой контур FEMSQ (DEV / D1.1) — решение 2026-11-20; уточнение 2026-11-24

**Без** листа `sql`, **без** ручного `stiKey` в исходнике, **без** суррогата `importIpgSt_*` (`_2606` как раз чтобы от него уйти).

**Полный контракт:** [notes/26-1124-c2-o1-excel-load-contract.md](./notes/26-1124-c2-o1-excel-load-contract.md) (`impIpgLoad` / `impIpg` / ПТСФ / gate / этап 2 Monf).

```text
ipg (ipgStRlSh = единственный выбор stNet)
  └─ impIpgLoad          ← процесс загрузки (путь к файлу; UI в контексте load)
        │
«Сырой» Excel → парсер → ags.impIpg (тело: разделы+листья; ПТСФ = разделы)
        │  сверка Structure: имя∪alias + OR путь; «+» только на закрытых
        │  ручной stiKey / alias-кнопка / правка схемы
        ▼  gate: ПТСФ закрыт; у ipg задан ipgStRlSh
        ├─①  → ags.ipgPn
        └─②  → ags.ipgStPn (каждый пункт со stiKey)
```

| # | Решение | Следствие |
|---|---------|-----------|
| 1 | Импорт staging — **FEMSQ** с основного листа, не SSMS+лист sql | Парсер «Приложение № 1» / аналог; превью несопоставленных |
| 2 | Домен после gate: только **① ipgPn + ② ipgStPn** | Без `stiKey` — **не пишем** пункт (ERROR в логе строки); пакет не валим |
| 3 | `ipgSh`: Excel не даёт схему. Загрузка: **из предшествующей ИП** по `cstAgPn`, иначе default (см. §3.7 / §5.2). **Дубли cstAgPn:** empty drop; multi без покрытия → ERROR; покрытие lim-match/UK → OK (§5.9 / §3.8). Истина схем — план O2/LdM + ручной CRUD | [ipg-excel-to-db](./notes/26-1216-c2-o1-ipg-excel-to-db.md) · контракт §5.9 |
| 4 | **Суррогат не грузим** | `importIpgSt_*` — вне объёма C2 |
| 5 | Ручной CRUD `ipg` / `ipgPn` | Карточки UI как Access |
| 6 | Excel шире исторического `sql` | Маппинг колонок на экране **ipg** → полный `ipgPn` |
| 7 | Корень процесса — **`impIpgLoad`**; тело — **`impIpg`** | Несколько load на ipg OK; stNet только на `ipg` |
| 8 | Помесячные — этап 2: `impIpgLoadMonf`→`ipgUtPl`; группа на цепи | Не блокирует и не пишет этап 1 |
| 9 | Apply пунктов — **partial + идемпотентный повтор** (решение 2026-11-25) | Ошибка строки → лог, остальные грузятся; повтор догружает дыры; «готово» = лог без ошибок. Контракт §5.8 · план §3.2.7 |

### Исторические колонки листа `sql` (справочно)

| Колонка | Смысл |
|---------|--------|
| `nnn` | `ipgpNum` (порядковый № пункта в Excel; формулы A не читать — [note](./notes/26-1203-c2-ipgpnum-formula-cache.md)) |
| `cstAgPn` / `cstName` | код САК / имя |
| `ttl`/`work`/`equip`/`others` | `ipgpSmTtl`/`Wrk`/`Equ`/`Oth` |
| `comissioning` | `ipgpTskCms` |
| `dag` | был ручной `stiKey` → в целевом контуре **вычисляется** |
| `list` | метка для суррогата → **не нужна** в FEMSQ |
| `ipgSh` | схема; Excel не даёт → prev-IP или 4 (см. §2.0.1 п.3 / notes O1 §5.2) |

### Открыто (уточнено §2.0.2)

Простое «имя раздела → stiKey» **недостаточно**. См. §2.0.2: сначала согласование/правка `stNet`+узлов+имён (UI уровня Access G4), затем привязка строек. Остаётся: создание `cstAgPn`, порядок `ipgCh`, перенос расхождений Excel→DEV.

---

## 2.0.2 Модель структуры ИПГ (DAG) и следствия для загрузки — 2026-11-20

Источники: `docs/development/notes/sql/26-0604/docs/01-schema-analysis.md`, Q1–Q4, noM6, Access forms-src `stNetIpg` / `stIpg` / `stNetCost` / `stCost*`, образец `sql_iii.xlsx`.

### Слои данных (актуальное семейство `st`, 2022-04)

```text
ags.st            универсальный узел (stKey, stType)
 ├── stIpg         узел структуры ИПГ (stiKey = stKey, stiType→stType)
 │    └── stIpgNm  имя(ена) узла: stinIpg → stiKey  (! не ipg.ipgKey)
 └── stCost        узел структуры затрат (stcKey = stKey) + stCostNm

ags.stRel         ребро DAG: strParent → strChild  (общий keyspace st)
ags.stNet         именованная схема обхода: stnKey, stnType (1=ИПГ / 2=затраты), stnRoot
ags.stNetPn       какие рёбра входят в схему: stnpStRel + stpnStNet + порядок stpnNum

Привязка к пунктам ИП:
  ipgPn  ←── ipgStPn ──→  stIpg     (у пункта может быть >1 узла: на noM6 ~155 pn с multi-st)

Привязка схемы к ИП / цепи:
  ipg.ipgStRlSh      → stNet (схема ИПГ этой ИП)
  ipgCh.ipgcStNetIpg → stNet (канон для _2606 / fnStDownAll)

Обход: fnSt / fnStDownAll / fnStUpAll(@stNet, @root|@leaf) по рёбрам схемы.
```

**Устаревшее (не использовать):** `ipgSt` / `ipgStRl` / `ipgStRlSh*` — изолированы с 2021, без FK к `ipgPn`.

### Параллель ИПГ ↔ затраты

| | Структура ИПГ | Структура затрат |
|--|---------------|------------------|
| `stType` | 1 «стр. инвестпрограммы» | 2 «стр. затрат» |
| Узлы | `stIpg` + `stIpgNm` | `stCost` + `stCostNm` |
| Схема на DEV | `stNet` 1, **2** (ИПГ) | `stNet` **3** «Стандартная» |
| Access UI | `stNetIpg`, `stIpg` (+ child/parent/`Nm`/`Pn`) | `stNetCost`, `stCost` (+ child/parent/`Nm`) |

Один и тот же механизм `stRel`+`stNetPn`; меняется тип узлов и набор схем.

### Почему это DAG, а не дерево

- В `stRel` у узла бывает **несколько родителей** (напр. `stKey=45` «ПИР и РД»: в `stNet=2` родители **53** и **54** одновременно).
- Разные `stNet` включают **разные** рёбра (тот же 45 в `stNet=1` висит под **2**, в `stNet=2` — под 53/54).
- Лист предметной области: стройка (код САК) + **схема реализации** (`ipgSh`); путь к корню задаётся через `ipgStPn` и может быть **не единственным** (multi-bind `ipgStPn`).

### Версии схемы (`stNet`)

На noM6 сейчас только:

| stnKey | type | Имя | рёбер |
|--------|------|-----|-------|
| 1 | ИПГ | 2021-05, май… | 49 |
| 2 | ИПГ | 2021-12, декабрь. (Утв. 2022) | 83 |
| 3 | затраты | Стандартная | 79 |

Новая инвестпрограмма может потребовать **новую** `stNet` (или расширение `stNet=2`: новые `st`/`stIpg`, рёбра `stRel`, строки `stNetPn`, имена `stIpgNm`). Это не «побочный» шаг загрузки пунктов.

### Имена (`stIpgNm`)

- `stinIpg` → **`stiKey`** (историческое имя колонки путает с ИП).
- У одного узла может быть **несколько** имён (переименование: у `stiKey=44` — «Стратегия информатизации» и «Стратегия цифровой трансформации»).
- Сопоставление с Excel только по строке — неоднозначно без контекста родителя/схемы.

### Сверка «сырой» Excel (`sql_iii`, основной лист) ↔ DEV (грубо)

После снятия нумерации `1.1.1.`:

| | Кол-во |
|--|--------|
| Точное совпадение с `stIpgNm` | ~40 |
| Нечёткое / спорное | ~6 |
| **Нет в DEV** (кандидаты на новые узлы/имена) | **~7** (напр. «Проекты добычи Восточной программы», «План ПИР», разбиение ИБ/КИИ, …) |

Плюс возможны **новые рёбра** даже при старых узлах. Вывод владельца подтверждается: свежие правки структуры в Excel, скорее всего, нужно **перенести на DEV** до/вместе с загрузкой пунктов — отдельным контуром ведения `stNet`/`stIpg`, не тихим lookup в импорте.

### Следствие для алгоритма загрузки (пересмотр §2.0.1 B)

Распознавание `stiKey` для строки Excel — **не** одношаговый lookup. Рабочий контур ближе к:

1. **Сеть:** `cloneStNet` от базовой → ручной diff рёбер/узлов под Excel (не сборка с нуля).
2. **Узел/имя:** match по всем `stIpgNm` (aliases); иначе UI — map (+новое имя) или create.
3. **Привязка:** staging → `ipgPn` + `ipgStPn`; `ipgpSh` = из предшествующей ИП по `cstAgPn`, иначе 4; дубли cstAgPn в файле → разные схемы / ERROR (notes O1 §5.2).
4. UI шагов 1–2 обязателен; «в один клик» без превью несопоставленных — риск порчи DAG.

Access уже даёт этот UI (bound-формы + вкладки child/parent/`Nm`); FEMSQ должен его закрыть в объёме 1.1/1.4, иначе целевой «сырой Excel» небезопасен.

### 2.0.3 Решения владельца (2026-11-20) — закрытие вопросов §2.0.2

| # | Решение | Следствие для плана |
|---|---------|---------------------|
| 1 | **Эталон с прода:** выгрузить все связанные таблицы (от связи ИП↔`stNet` до пунктов/`stiKey` / `ipgStPn`). **Не вкатывать** в таблицы DEV — хранить как эталон для проверки UI при тестовых внесениях на noM6 | Задача **2.0.4**: пакет выгрузки (readonly продОбмен) + каталог на шаре/в `docs/...`; сценарии сверки «что сделал UI» ↔ эталон. Расширять `stNet=2` vs новая схема — решается **на DEV через UI** по Excel, эталон прода — опора, не источник DDL-копии |
| 2 | Порядок работы с Excel: **сначала вся структура ИПГ** в файле, **затем** листья-стройки | Мастер/этапы UI: Structure → Leaves. Инвариант БД: unique `Ipg_CstAgPn_Sh_Unique` = (`ipgpIpg`,`ipgpCstAgPn`,`ipgpSh`) — одна стройка+схема в одной ИП **один** раз. В `sql_iii` были дубли в разных разделах с **нулевыми** лимитами → исключены; загрузчик FEMSQ должен **детектить** такие дубли (не молча писать) |
| 3 | Детальный объём UI — при разработке; **старт от Access**; скриншоты/уточнения — отдельными вопросами | 2.1 отталкивается от forms-src G4/`stNetIpg`/`stIpg*`; не блокируем старт ожиданием полного ТЗ |
| 4 | Структура **затрат** в Access — отдельные формы с правкой. **Минимум к этапу 1.3** (распознавание узлов `stCost` при UtPl). До этого — по целесообразности | См. предложение ниже |

#### Когда разрабатывать UI структуры затрат (`stNetCost` / `stCost`)

| Вариант | Когда | Плюс | Минус |
|---------|-------|------|-------|
| **A. Отложить до порога 1.3** (рекомендация по умолчанию) | После рабочего контура структуры **ИПГ** + загрузки листьев; перед/в начале блока 4 (P2 1.3) | Не размывает 1.1; к UtPl UI уже нужен | Если в 1.1 всплывёт правка `stCost` — придётся ускорить |
| **B. Тонкий read-only раньше** | Параллельно с ИПГ-DAG: только просмотр `stNet=3` / дерева `stCost` | Дешёвый паритет «видеть как Access»; сверка с эталоном | Не закрывает распознавание при планах |
| **C. Полный CRUD затрат сразу с ИПГ** | Вместе с 2.4–2.5 | Один «движок DAG» на оба `stType` | Дольше до первой загрузки ИП; затраты на DEV редко меняются до UtPl |

**Предложение (историческое, до O2):** **A + опционально B**.  

**Принято 2026-11-27 (старт §4.0):** полный **CRUD** справочника затрат (`stnType=2`) в §4.0 — процесс A; загрузка UtPl (процесс B) пишет только `stcKey`, **без** выбора сетки. Prep: [notes/26-1127-c2-o2-stcost-structure-40.md](./notes/26-1127-c2-o2-stcost-structure-40.md).

### Эталон прода — пакет 2.0.4 (2026-11-20)

| | |
|--|--|
| Документы | `docs/development/notes/sql/26-1120-ipg-st-etalon-prod/` |
| Сессия | `~/Downloads/продОбмен/26-1120_14-45/` |
| отПрод данные | `отПрод/femsq_ipg_st_etalon_20261120.zip` (SHA-256 `2224e7b1…`) — 15× sqlcmd `.tsv` |
| Шара | `/mnt/nb-win-share/femsq/excel/2026-1120/ipg-st-etalon-prod/` |
| Данные в git | нет (лёгкий GitHub); локально/шара `from-prod/tsv/` ignore; в репо — скрипты + `15-04.txt` |
| Сверка vs 00 | 14/15 таблиц = COUNT; `ipgPn` unique keys **13222** (= COUNT); лишние строки файла — переносы в `ipgpTskCms` |
| Формат | sqlcmd: UTF-8 BOM, заголовок + `---`, колонки пробелами (не TAB) |
| На DEV | **не MERGE** — только эталон для сверки UI |

### Access UI — §2.1 (2026-11-20)

Полный текст: [notes/26-1120-c2-access-ui-g1-g4-stipg.md](./notes/26-1120-c2-access-ui-g1-g4-stipg.md).

Кратко: целевой контур = **`stNetIpg`** (Structure, единый CRUD — боль Access сейчас) → полная **`ipg`**+`Pn_*`/`StPn` (Leaves; проверки UtPl **оставить и оптимизировать**; `ipgMin` — лишь временный обход; `ipgMinBranch` игнор) → `ipgCh*`+**`Rl_t`=`ags.ipgChRl`**. Legacy `ipgSt*` не основа. G2/G3/mastering — вне 1.1.

Ответы Q1–Q5: [заметка §6](./notes/26-1120-c2-access-ui-g1-g4-stipg.md#6-ответы-владельца-2026-11-20--q1q5). Скрин структуры: `notes/screenshots-26-1120-access-ui/16-04-stNetIpg.png`.

### VBA / таблицы — §2.2A (2026-11-20)

Полный текст: [notes/26-1120-c2-vba-tables-g1-g4.md](./notes/26-1120-c2-vba-tables-g1-g4.md).

- Structure: CRUD = bound `stIpg*` (нет VBA); хаб только переписывает `ags_fnSt`→`fnSt`; запись = `st`→`stIpg`→`Nm` + `stRel`+`stNetPn`; узлы multi-net.
- Leaves: классы `ipg`/`ipgPn`/`ipgCh` — тонкие Get/Edit; создание — bound; unique `Ipg_CstAgPn_Sh_Unique`.
- Тормоза полной `ipg`: подформы UtPl/Lm* (не код `Form_ipg`) → в FEMSQ lazy, не выкидывать.
- Следующий шаг после 2.2: **2.3 migrate** ✅.

### Migrate — §2.3 (2026-11-20)

Полный текст: [notes/26-1120-c2-migrate-1-1.md](./notes/26-1120-c2-migrate-1-1.md).

**Принцип:** Access задаёт сценарии и семантику БД; классы/формы **не** копировать как архитектуру — оптимизация уместна и обязательна (DoD экрана).

**P:** единый Structure CRUD + `fnSt`; карточка ИП (полная) + пункты/`ipgStPn`; CRUD цепей + `ipgChRl`.  
**U:** один хаб вместо `stIpg*`; UtPl lazy; серверный clone; не портировать VBA-классы.  
**X в 1.1:** `ipgMin` как UX, legacy `ipgSt*`, mastering, LdM, полный UtPl/stCost.  
**Порядок кода:** 2.4.1/2.5.1 Structure → 2.4.2/2.5.2 Leaves → 2.4.3/2.5.3 цепи → 2.6.

---

## 4. Объём вехи (без отдельного «shortcut MVP»)

Полный D1.1 = **O1-foundation → O1 (годовая ИП) → O2 (1.3) → 1.4(min)/2.1.0 → LdM** с циклом §0.1 на каждом крупном блоке.  
Промежуточная ценность: после **2.** — ручной каркас; после **3. (O1)** — оператор ввёл год с Excel под `_2606`; после **4. (O2)** — критерий `_2606`/UtPl@stCost.

Отклонённый shortcut 0.1.0 (сразу LmMn без CRUD ИП) **не используется**, пока владелец не пересмотрит.

---

## 5. Решения В1–В5 (заполняется по ходу)

| # | Вопрос | Статус | Решение |
|---|--------|--------|---------|
| В1 | Какие формы ИП/цепей/планов правят данные | ✅ | [migrate 2.3](./notes/26-1120-c2-migrate-1-1.md): P/U/X; эталон полной `ipg`+`stNetIpg`; Access≠качество |
| В2 | Excel LdM: формат, частота, сравнение сумм | ✅ §6.1–6.9.3 | UI A+B ✅; филиалы alias ✅; хвост facet F/W — backlog |
| В3 | Лимиты/UtPl: вручную или из файла; stCost | ✅ O2 §4 | UI LmMn + G-ip/_2606; Excel LdM → §6; `ipgpSh` из планов → §4.2.x |
| В15 | Аддитив stCost до O2 | ✅ лим; факт→0094 | лим `ipgPn`+RS ✅; `ag_*` ✅; **факт×stCost в RS** → [fn2-plan](./chat-plan-26-1126-fn2-stcost-fact-rs.md) |
| В4 | Справочники: ввод или статичны | ✅ для ИПГ | ИПГ-DAG — **P** в FEMSQ; **stCost** — к O2; эталон прода — сверка |
| В5 | Периоды RA / sender | ✅ §7 | CRUD `ra_period` (y/m/p; дата computed); отправители = distinct `ra_org_sender` (не таблица); `yyyy_ra_period_f` → C3. [g5](./notes/26-1203-c2-g5-ra-period-sender.md) |
| В6 | Годовая ИП: парсер/staging/маппинг (§2.0.1) | ✅ блок 3 (O1) | §3.5.1 **B** ✅; C/D ready; B: 20×`801/901/905` — вне скоупа (§6) |
| В14 | Лог загрузки годовой ИП | ✅ §3.5.4 + UI-smoke §3.5.5 (2026-11-26) | Spans/HTML ≈ «Ход ревизии»; `iilResults`; [контракт](notes/26-1126-c2-ipg-load-log-contract.md); smoke [355](notes/26-1126-c2-o1-ipg-load-log-ui-smoke-355.md). DDL на прод — при выкладке |
| В7 | `ipgpSh` при загрузке | ✅ 2026-11-26 §3.7 | Prev-IP → else **2** (не 4); дубли→схемы/ERR; истина = план O2; O1 также → `ipgPnLim`←Sm* |
| В8 | UX сети | ✅ 2026-11-23 | Сначала **программный clone**, затем ручная модификация |
| В9 | Multi-`stIpgNm` / ловля из Excel | ✅ 2026-11-23 | Сырой пул + нормализация для поиска; map→alias (кнопка) или create; «+» только на закрытых |
| В10 | Корень загрузки / ПТСФ / gate | ✅ 2026-11-24 | `impIpgLoad`+`impIpg`; stNet только `ipg.ipgStRlSh`; OR путей; омонимы→ручной stiKey; несколько load на ipg |
| В11 | Помесячные vs этап 1 | ✅ 2026-11-24 | Сначала ipgPn; затем UtPlGr/UtPl + `impIpgLoadMonf`→UtPl; комбо UtPl по `iuplIpg`; даты `_2606` сразу |
| В12 | Structure UI низ | ✅ 2026-11-24 | Вкладки; сейчас только «не сопоставлено»; смена stNet при данных — warn |
| В13 | Фильтр на Leaves / TreeList | ✅ 2026-11-25 | **B** (паритет с FemsqTable в feQuLib). A/C отклонены. Контракт: [notes/26-1125-…](./notes/26-1125-c2-treelist-filter-parity-b.md). Порядок: **§3.2.9 → §3.2.8.5 → §3.4** |

---

## 6. Вне объёма (жёстко)

- Выкладка JAR/DDL на продуктив FishEye; кандидат рядом с 156.
- C3 факт · C4 скорость · C5 отчёты · C7 параллельный месяц.
- План «Переключение R1» (создавать перед D1.3, не здесь).
- Доработка Access; СУДЗ/M6; полный семантический разбор C1.
- Хвосты R1.0 (hang audits, COMPLETED при ошибке файла) — только если мешают C2.
- **Полный UI периода RA** (`yyyy_ra_period_f` с деревом RA/RC/сумм) — **C3**, не §7 MVP.
- **20 кодов Excel load B (`801-*` / `901-*` / `905-*`):** отдельные разделы инвестпрограммы (финвложения / приобретения / вклады в УК), с которыми в FEMSQ практически не работаем. На прод `cstAgPn` их нет → после sync нет и на DEV → `CSTAGPN_NOT_FOUND` при apply. **Оставить в Excel как есть; в cstAgPn / apply / O2 не чинить**, пока владелец явно не расширит скоуп. Список: [acceptance-34 §4](./notes/26-1125-c2-o1-acceptance-34.md).

---

## 7. Журнал правок плана

| Дата | Версия | Что изменили |
|------|--------|----------------|
| 2026-12-24 | 0.16.204 | **6.10.11.4 ✅** цикл копии без Apply · 2669/7235 прошли · отказ строки 24 · next **6.10.11.5** |
| 2026-12-24 | 0.16.203 | **6.10.11.2–.11.3 ✅** копия закрыта · monf 9 путь `_work_26-1224` · окно **8–37**; next **6.10.11.4** без Apply |
| 2026-12-24 | 0.16.202 | **6.10.11.2** правка `7235` ✅ · строка 8 сошлась · строка 24 δ +2e−8; next доводка августа |
| 2026-12-24 | 0.16.201 | **6.10.11.2** правка `2669` строка 106 ✅ · итог 15 +3; next `7235` |
| 2026-12-24 | 0.16.200 | **6.10.11.1 ✅** копия эталона `_work_26-1224` · SHA256 оригинала прежний; next **6.10.11.2** правка `2669` |
| 2026-12-24 | 0.16.199 | **6.11.9.5 ✅** smoke as-is · **6.11.9.6 ✅** подписи Compare; next **6.10.11** |
| 2026-12-24 | 0.16.198 | **6.11.9.4 ✅** Compare: Σ UtPl vs итоги агента, «Ход» `4.7`; as-is противоречие блока; next **6.11.9.5** |
| 2026-12-24 | 0.16.197 | **6.11.9.4** 🔶 Compare: Σ UtPl vs итоги агента; next **6.11.9.4** |
| 2026-12-24 | 0.16.196 | **6.11.9.3.3 ✅** UI «Итоги агента»: раскладка, строки отказа как в «Ходе», «Сверка» со структурой; next **6.11.9.4** |
| 2026-12-24 | 0.16.195 | Перед Compare: **6.11.9.3.3** UI «Итоги агента» — раскладка, строки отказа как в «Ходе», «Сверка» со структурой; next **6.11.9.3.3** |
| 2026-12-24 | 0.16.194 | **6.11.9.3.1 ✅** подписи сверки · **6.11.9.3.2 ✅** фильтр PART:7 закрытое сложение 051; as-is отказ строки 8 и оборудования δ 3; next **6.11.9.4** |
| 2026-12-24 | 0.16.193 | Перед Compare: **6.11.9.3.1** подписи сверки · **6.11.9.3.2** фильтр 051 закрытое сложение вложенных; эталон не править; next **6.11.9.3.1** |
| 2026-12-24 | 0.16.192 | **6.11.9.3 ✅** Coverage GraphQL + UI «Итоги агента»; эталон as-is отказ строки 8; next **6.11.9.4** |
| 2026-12-24 | 0.16.191 | Порядок теста 051: сначала as-is (**6.11.9.3–.5**), затем копия+правки (**6.10.11**); Excel эталона не править; next **6.11.9.3** |
| 2026-12-24 | 0.16.190 | **6.11.9.2 ✅** Prep сверка блока итогов + «Ход» `2.1.9`; эталон as-is отказ строки 8; next **6.11.9.3** |
| 2026-12-24 | 0.16.189 | **6.11.9.1 ✅** staging «Всего»+месяцы AggRow; окно monf 9 **8–37**; next **6.11.9.2** |
| 2026-12-24 | 0.16.188 | **6.11.9.0 ✅** контракт покрытия итогов агента; WBS **6.11.9** / **6.10.11**; next **6.11.9.1** |
| 2026-12-23 | 0.16.187 | **6.10.9.3 ✅** оператор согласовал чтение «Хода»; хвосты → 6.10.10; next 6.10.9.2 / 6.10.8 |
| 2026-12-23 | 0.16.186 | **6.10.9.3.2.17** «сумма года оставлена как в файле, сумма месяцев другая»; next чтение «Хода» |
| 2026-12-23 | 0.16.185 | **6.10.9.3.2.16** развёрнутые фразы года в «Ходе»; next чтение «Хода» |
| 2026-12-23 | 0.16.184 | **6.10.9.3.2.15** closing `2.1.7` «год не сошёлся» считает отказ года `7235`; next чтение «Хода» |
| 2026-12-23 | 0.16.183 | **6.10.9.3.2.14** читаемое округление копейки в `2.1.7` / `2.2.2`; 7235 без автоfix за квант; next чтение «Хода» |
| 2026-12-23 | 0.16.182 | **6.10.9.5** эталон 051 «Подготовить»: I-block 2669+7235, двоящуры 3, closing не завершена; next чтение «Хода» |
| 2026-12-23 | 0.16.181 | **6.10.9.4** эталон 051 2026-1214: monf9 путь сохранён, «Разобрать» 4628, двоящуры на «Своде»; Prep не запускался |
| 2026-12-23 | 0.16.180 | **6.10.9.3.2.13** имя фильтра в «Ходе» как на «Параметрах»; двоящуры 051 — лист «Свод» уже сведён, не прошлые Prep; next чтение «Хода» |
| 2026-12-23 | 0.16.179 | **6.10.9.3** чеклист Prep vs каталог на monf9; UX-хвосты → 6.10.10; закрытие после чтения «Хода» оператором |
| 2026-12-23 | 0.16.178 | **6.10.9.3.2.12** хвосты L2: 2.1.1 без PART/ROOT, 2.1.2.1 без r9–37 и «ключ», 2.1.7 «прошли проверку»; next аудит 6.10.9.3 |
| 2026-12-23 | 0.16.177 | **6.10.9.3.2.11** рамка L1 `2.2`: лист привязки внутри 2.2.1, closing WARNING, пунктов ИП, к записи 414; next хвосты L2 · аудит 6.10.9.3 |
| 2026-12-23 | 0.16.176 | **6.10.9.3.2.10** рамка L1 «До сопоставления с пунктами ИП», 2.1.5/2.1.6, Проблемы без ложного B1s; next аудит «Хода» `2.2` |
| 2026-12-23 | 0.16.175 | **6.10.9.3.2.9** closing «не завершена», карточки строек, нумерация «Хода»; monf9 2.1.7.1; next аудит «Хода» |
| 2026-12-23 | 0.16.174 | **6.10.9.3.2.8** карточка I-block: 2669 строки 99/106/109, «Всего 3»; 5420 без тревоги; next L0 closing · аудит «Хода» |
| 2026-12-23 | 0.16.173 | **6.10.9.3.2.7** проверка `d7369fe`: каталог, фильтр #6, блоки 415, unit 26/26; next L0 closing · аудит «Хода» |
| 2026-12-22 | 0.16.172 | **6.10.9.3.2.6** имя «Подрядные работы» → 195; фильтр #6; Распознать 28/29; Prep I-block 414/415; next L0 closing · аудит «Хода» |
| 2026-12-22 | 0.16.171 | **6.10.9.3.2e** фильтр #5 объёма ALL для 051; Prep monf9 COST 4175 · I-block 414/415; next L0 closing · аудит «Хода» |
| 2026-12-22 | 0.16.170 | **6.10.9.3.2d** smoke UI/Prep monf9 PART:4; «Ход» говорит «фильтр»; next L0 closing · аудит «Хода» |
| 2026-12-22 | 0.16.169 | **6.10.9.3.2d ✅** UI фильтра: схлопывание сетки, без заготовок/loadAll/ручного родителя; next L0 closing · аудит «Хода» |
| 2026-12-22 | 0.16.168 | **6.10.9.3.2c ✅** код/UI фильтра сложения; smoke monf9 ALL / TRIPLET 237 / PART:4 415; next L0 closing · аудит «Хода» |
| 2026-12-22 | 0.16.167 | **6.10.9.3.2c ✅** контракт фильтра сложения + UI; сверку включает оператор; голый ALL без сверки; next код/UI |
| 2026-12-22 | 0.16.166 | **6.10.9.3.2b ✅** «Ход»: строки вне сверки с ИП; без F и без повтора 3431; next I-block / L0 closing |
| 2026-12-22 | 0.16.165 | **4.0.4 ✅** чистка сирот stCost на noM6; 174 снят; monf9 139 строк → 227; прод — инвентарь FishEye |
| 2026-12-22 | 0.16.164 | **6.10.9.3.2a ✅** «Ход» год/месяцы без H; год при A не менять; PART на статьи; next F / I-block / L0 closing |
| 2026-12-21 | 0.16.163 | **6.10.9.3.1 ✅** привязка пунктов ИП + «Сверка с ИП»; monf9 415/415; next читать «Ход» (H/F/…); 014 после чтения |
| 2026-12-21 | 0.16.162 | **6.11.8 ✅** фильтр оператор+поле · дерево агент→схема; smoke monf9 δ=0 → Газпром инвест; next **6.10.9.2** полный 014 |
| 2026-12-21 | 0.16.161 | **6.10.7 ✅** monf9 1→4: Parse 4590 · Apply 415 · Compare T/Ex 415 · PART 743/744 (7235 2ε_q) · N_excel 415 · склад 415 · L0×4; next **6.11.8** |
| 2026-12-21 | 0.16.160 | **6.10.7** декомпозиция .0–.4; **6.11.8** контракт `columnFilters` `"op\\tvalue"` + bump feQuLib; next **6.10.7** |
| 2026-12-21 | 0.16.159 | **6.11.8** решение: оператор списком у поля; порядок **6.10.7 → 6.11.8 A→B→C → 014**; next **6.10.7** |
| 2026-12-21 | 0.16.158 | **6.10.9.1 ✅** retarget sh без клона Sm; noM6 −32 фантома; склад 051- **415**; coverage 415/415; next **6.10.7** |
| 2026-12-21 | 0.16.157 | **6.10.9.0 ✅** инвентарь clean: FIX 32 фантома (prev ИП32 sh=1 vs LdM АД + clone); B1s 195 ACCEPT; next **6.10.9.1** → **6.10.7** |
| 2026-12-18 | 0.16.156 | **Milestone N_excel 415/415**: впервые 0 «без зачёта» на clean monf9; слои 476→413+2=**415** эталон; факт ipgPn **447**=415+32 фантома (excel-twice clone sh); next **6.10.9.0** → **6.10.7** |
| 2026-12-17 | 0.16.155 | **6.6.9.13.6 ✅**: матч δ=0; unique-bypass закрыт; D clear→корз.2; smoke 7235 accept+Apply → N_excel **415/415**; JAR patch 421 |
| 2026-12-17 | 0.16.154 | **Clean reload ✅**: ipg33/load14/UtPl211/monf9; N_excel 415 sitePass414 + DELTA_OTHER×1 · **PASSPORT=0**; delete 30/32 SQL; эталон №6; next **6.10.7** / **6.10.9.0** |
| 2026-12-17 | 0.16.153 | **Clean reload** 🔶: note [clean-reload](./notes/26-1217-c2-clean-reload-ipg-ldm.md); приоритет — новый ИП+LdM UI → delete 30/32; 6.10.7/.9.0 отложены; JAR 421 |
| 2026-12-17 | 0.16.152 | **§6.11.4.3–.4 ✅** развилка→smoke 014; UI/GQL monf2 N_excel 6/6 · monf3 414; §6.11.4 закрыт; next **6.10.7** / **6.10.9.0** |
| 2026-12-17 | 0.16.151 | **§6.11.4.2 ✅** sync notes + критерии N_excel; UI Покрытие monf3; next **6.11.4.3** развилка |
| 2026-12-17 | 0.16.150 | **§6.11.4.1 ✅** re-verify monf3 N_excel 414/393/18/GIP3 · stubAfterPlan=0; JAR 421; next **6.11.4.2** sync + **.4.3** развилка |
| 2026-12-17 | 0.16.149 | **§6.11.4.1–.4** re-verify N_excel 051 до 6.10.9; приоритет: доказательство покрытия → полировка/хвосты; next **6.11.4.1** |
| 2026-12-17 | 0.16.148 | **§6.10.9** декомпозиция **.0–.3** (инвентарь · DUP/корзина4 · полный 014 · аудит каталога); next **6.10.9.0** |
| 2026-12-16 | 0.16.147 | **§6.10.6.5 ✅** сквозной monf2 1→4: Parse29→Prep AggRow186→Apply6→Compare 6/6; fix truncate iilmarCode>64 (шапка AF); JAR 421; next **6.10.7/.9** |
| 2026-12-16 | 0.16.146 | **§3.8 ✅** smoke sql_iii: ipg32/load13 applied=573 empty=90 zeroSm=0; UI Cursor 573 пунктов; cleanup ipg30 −72 zero; JAR 420; next **6.10.6.4** |
| 2026-12-16 | 0.16.145 | **§3.8.2–.3 ✅** money pre-pass в `DefaultImpIpgPointsApplyService`; unit 14/14; next **3.8.4** smoke sql_iii (осторожно после panic) или LdM |
| 2026-12-16 | 0.16.144 | **§3.8** алгоритм годовой ИП + money pre-pass: note [ipg-excel-to-db](./notes/26-1216-c2-o1-ipg-excel-to-db.md); контракт §5.9; WBS 3.8.0–.5; next **3.8.2** BE (до LdM) |
| 2026-12-16 | 0.16.143 | **N_excel accept + split ipgpNum ✅** create копирует № донора; backfill 2384/2669; smoke excel 414/393 + PASSPORT×18 + GIP×3; next лог 6.10.6.4 |
| 2026-12-16 | 0.16.142 | **§6.6.9.9 ✅** ADR 016: `iilmCodeColumn`/`iilmNameColumn`; Parse+Agg; UI; SQL `26-1216-…-code-name-columns`; 014 → AF/AG |
| 2026-12-16 | 0.16.141 | **PASSPORT UI ✅** failClass `SM_NULL`→`PASSPORT`; GQL `excelPassportCount`; сводка/колонка «passport»; Sm — через accept lim «Паспорта» |
| 2026-12-16 | 0.16.140 | **N_excel + failClass UI ✅** GQL `failClass`/`inExcel`/`excelRowCount`/`excelSitePassCount`; toggle «Контур Excel»; колонка класса; unit Coverage+Taxonomy 7/7 |
| 2026-12-16 | 0.16.139 | **taxonomy вердикты ✅** N_excel=414; MISS_*+GIP+SM_NULL→ACCEPT; EPS ε_q+UPDATE lim; CM purge stale PART (12721); Apply `deleteLmMnOutsideKeepStc` |
| 2026-12-16 | 0.16.138 | **§6.11.7 ✅** Apply monf3 414/414; 2384/2669 Sm≡UtPlLim по схемам · grain sitePass×4 · stubAfterPlan=0 |
| 2026-12-16 | 0.16.137 | **§6.11.7 spike+ProgPrep smoke ✅** Sm ∝ lim · Ensure · matcher `(code,sh)`; unit 11/11; monf3: 2384/2669 → 2 ipgPn (ID/AD Sm=lim) |
| 2026-12-16 | 0.16.136 | **§6.11.6 ✅** GrAgSh: GQL `agShRows` + stub sh=4 / stubAfterPlan; UI «Агент×схема» на «Покрытие»; unit 5/5; UI smoke monf3 |
| 2026-12-16 | 0.16.135 | **ADR 015** + note scheme-split: вкладка «Покрытие» → аналог Access `*RsltGrAgSh` (агент×схема, контроль `sh=4`); WBS **§6.11.6–.11.7**; taxonomy + P-2026-12-16-001 |
| 2026-12-16 | 0.16.134 | **Coverage fail taxonomy MVP**: зерно ipgPn≡cstAgPn+sh (UK); снимок 051- N**476**/P**409**/F**67** (MISS_SIB 32 · MISS_ALONE 31 · GIP 3 · EPS 1) + CM plPn 12721; note `26-1216-…-taxonomy` |
| 2026-12-16 | 0.16.133 | **ALL smoke** monf3: Prep→Apply **55**/56 (blockHard I-block C) · Compare C-m **1**/413 · coverage sitePass **1** (`axisCBlocksPass=true`, «ALL (C в зачёте)»); restore TRIPLET sitePass **409** · C-m **412**/413 (δm=1 хвост) |
| 2026-12-16 | 0.16.132 | **UI smoke** monf3: Verify→Apply→Compare→Покрытие; «Ход» C-m **413**/413 · scoped TRIPLET в Compare; coverage UI зачёт **409**; fix `#femsqApplyKeys` (Hikari leftover, DROP до CREATE) |
| 2026-12-16 | 0.16.131 | **filter-aware C/C-m**: `axisCBlocksPass` только ALL; `scopedAllowSurplus` для TRIPLET|CUSTOM|…; re-Apply 412/414 problems=[]; Compare C-m **413**/413; coverage sitePass **409**/413 (G-ip×3 + ε7235); unit Coverage+MonthGate |
| 2026-12-15 | 0.16.130 | **dual Σ** ROOT/PART + PART skip foreign code; smoke sitePass **410**/413 (+5 от 405); хвост 3 = G-ip/TRIPLET; unit selectors 5/5 |
| 2026-12-15 | 0.16.129 | **Q-fix LmMn C** после bulk: `quantumFixLmMnAxisC` (δ≤ε_q →187); smoke 051 sitePass **405**/413 (+6) · C-m **408**/413 · δm=56; хвост 8 = struct/Sm |
| 2026-12-15 | 0.16.128 | **§6.7.x ✅** gate месяц×PART: `MonfMonthPartAxisGate` + `listLmMnByPlan`; Compare C-m + Apply post-bulk; SQL smoke 051 utPl206 **402**/413 · δm=62 |
| 2026-12-15 | 0.16.127 | **§6.11.5 ✅** покрытие: ΣM@212 · ΣPART · T/C · sitePass (==0); smoke 051- зачёт **399**/413 · full sitePass 399 |
| 2026-12-15 | 0.16.126 | **I-block** сброс sticky `blockHard`; Apply **412**/414; покрытие **051-** 476/413/63/407/6; Compare T413 Ex412 G407 PART977 C408 |
| 2026-12-15 | 0.16.125 | **cost-role fix** demote/`COST_FILTERED`; Apply monf3 55@212 (blockHard 358); покрытие 663/413/250/407/6; Compare T413/Ex55/G407/PART977/C408; WBS **6.11.5** + **6.7.x** gate |
| 2026-12-15 | 0.16.124 | **§6.11.4 🔶** smoke 051 GQL 663/413/250 · ~0.78 с; FemsqTable `columnResize` (fequlib 0.1.25); 014/multi TBD |
| 2026-12-15 | 0.16.123 | **§6.11.1–.3 MVP ✅** покрытие Rslt: индекс · GQL · UI lazy; next .11.4 smoke |
| 2026-12-15 | 0.16.122 | **fix**: `isBlockRoot` PENDING\|ROOT (pre-D); иначе bounds/I-block/G′=0 на сыром Parse |
| 2026-12-15 | 0.16.121 | **6.6.9.13.0.3 ✅** I-block C+T · G′ 2a identified ROOT · порядок blocks→PART→I-block→G′→D |
| 2026-12-15 | 0.16.120 | **6.6.9.13.0.2 ✅** bounds/PART без ipgPn · порядок G′→blocks→PART→D; WBS `.0a→.0.1` |
| 2026-12-15 | 0.16.119 | **I-block gate** note + WBS **.13.0.2/.0.3** · **6.10.6.13** фаза 0 ✅ RU G′ |
| 2026-12-15 | 0.16.118 | **6.10.6.12 ✅** G′ L3 двоящур + fix PENDING eligibility |
| 2026-12-15 | 0.16.117 | **6.10.6.11 ✅** разбор блоков AGG RU (`MonfAggBlocksLog` / recognize closing) |
| 2026-12-14 | 0.16.116 | **6.10.6.10 ✅** «Окна схем» Parse RU (`MonfParseShHodLog`); next Prep на сыром 051 |
| 2026-12-14 | 0.16.115 | **6.10.6.9 ✅** E1/G1 «Ход»; сырой 051 (`2026-1214`) с двоящурами на «Своде» |
| 2026-12-14 | 0.16.114 | **6.10.6.8 ✅** статьи/коды «Ход»: S1 · перенос статей · привязка кодов; канон §4.1 |
| 2026-12-14 | 0.16.113 | **6.10.6.7 ✅** Gate «Ход»: `MonfGateHodLog` · структура затрат · окна агрегации; канон §4.1 |
| 2026-12-14 | 0.16.112 | **6.10.6.6 ✅** «Ход» метки времени A3·B0 (`ImpIpgLoadLogContext`); канон §2.5; note 61066; B1 отложен |
| 2026-12-14 | 0.16.111 | **6.10.6.4 ✅** Compare perf: `sumLmMnByPlanGrouped` · monf3 **~5 с** (было ~183 с); счётчики те же |
| 2026-12-14 | 0.16.110 | ProgPrep **stamps/meta** UPDATE + «Ход» L1 «Сопоставление с Пунктом ИП…»; full-cycle monf3 Prep~10–14с · Apply~31с · Compare T/Ex 413 PART 978/979 |
| 2026-12-14 | 0.16.109 | **§6.6.11 ✅**: bulk `#tmp`+кэш plPn; smoke Apply **30 с** (было 591 с / ~31м); series=1392 errors=0 |
| 2026-12-14 | 0.16.108 | **§6.6.10 ✅**: writeMonthsAtStc + batch LmMn; smoke monf3 Apply **591 с** (было ~31м abort); errors=0 |
| 2026-12-11 | 0.16.107 | **6.6.9.12.5 ✅** / **§6.6.9.12 закрыт**: smoke TRIPLET+ALL monf3; без `D row`; скрин; note 669125; next хвост **.9**/Compare |
| 2026-12-11 | 0.16.106 | **6.6.9.12.4 ✅**: `MonfGhpHodLog` G′/H/блоки/PART RU; H quantum/author в Result; unit 7; next **.12.5** smoke |
| 2026-12-11 | 0.16.105 | **6.6.9.12.3 ✅**: `MonfFHodLog` F PENDING/фильтр/сироты · fSh; unit 1; next **.12.4** |
| 2026-12-11 | 0.16.104 | **6.6.9.12.2 ✅**: `MonfCdHodLog` C/D RU + top кодов; агрегаты в Проблемы; unit 2; next **.12.3** |
| 2026-12-11 | 0.16.103 | **6.6.9.12.1 ✅**: `MonfB2HodLog` L2 перенос ∪ (COST/stc/строек/PENDING); unit 2; next **.12.2** |
| 2026-12-11 | 0.16.102 | **6.6.9.13.5 ✅** / **§6.6.9.13 закрыт**: smoke 2→1 lim≠SmTtl; фикс persist accept; next **6.6.9.12** |
| 2026-12-11 | 0.16.101 | **6.6.9.13.4 ✅**: «Ход» D/F сводки корзин 2/4; F после PART; без `D row` простыни; unit 3; next **.13.5** |
| 2026-12-11 | 0.16.100 | **6.6.9.13.3 ✅**: accept lim + SE оси T + PART; unit 6; next **.13.4** «Ход» |
| 2026-12-11 | 0.16.99 | **6.6.9.13.2 ✅**: rebind + АД/ИД + scheme в GQL/UI; next **.13.3** accept lim |
| 2026-12-11 | 0.16.98 | **6.6.9.13.1 ✅**: GQL корзины 2/4 + FE refresh; unit 4/4; next **.13.2** rebind/polish |
| 2026-12-11 | 0.16.97 | **6.6.9.13.0.1 ✅**: ProgPrep E→G′→D; merger по коду; D/F skip `merged_into`; unit 5/5; next **.13.1**; хвост filter→D |
| 2026-12-11 | 0.16.96 | **6.6.9.14.4 ✅** / **§6.6.9.14 закрыт**: accept раскладки + канон §6.12; next **6.6.9.13.0.1** |
| 2026-12-11 | 0.16.95 | **6.6.9.14.3 ✅** каркас фазы «Паспорта» (гриды 2+4, бейджи, disabled→13.x); next **.14.4** |
| 2026-12-11 | 0.16.94 | **6.6.9.14.2 ✅** липкий тулбар пайплайна на всём «Файл» + подсказки по фазе; next **.14.3** |
| 2026-12-11 | 0.16.93 | **6.6.9.14.1 ✅** фазы Файл в `IpgLoadMonfPanel` (Параметры/Разбор/Статьи/Паспорта/Ход); next **.14.2** липкий тулбар |
| 2026-12-11 | 0.16.92 | **Корректировка плана:** приоритет **14→13.0.1→13→12**; note [ui-phases](./notes/26-1211-c2-ldm-ui-phases.md) **.14.0 ✅**; next **.14.1**; Compare/.9 отложены |
| 2026-12-11 | 0.16.91 | **6.6.9.13** §1.3: D=финал ID; SE после lim; merge кодом на Row; 2-я табл. не нужна |
| 2026-12-11 | 0.16.90 | **6.6.9.13.0.1** multi G′ **до** D/корзины 2 (split lim); as-is G после D недостаточен |
| 2026-12-11 | 0.16.89 | **6.6.9.13** уточнение UI корз.2: ведущий=`ipgPn` без bind; кандидаты=ROOT staging по коду + δ; вид B=staging без пункта |
| 2026-12-11 | 0.16.88 | **6.6.9.13.0 ✅** четыре корзины + UI «Стройки» (очередь 2 + аудит 4) + SE-угол; note `26-1211-…-four-baskets`; next **.12.1** ‖ **.13.1** |
| 2026-12-11 | 0.16.87 | **6.6.9.12.0 ✅** инвентарь полного ProgPrep monf3 TRIPLET (~262с): каркас=§4.1; COST=756/PENDING=185/D≈185; note `26-1211-…-66912-…inventory`; next **6.6.9.12.1** |
| 2026-12-11 | 0.16.86 | WBS **6.6.9**: `5a–5f`→`5.1–5.6`; вложенность `.6.1–.3` / `.7.1–.3` / `.11.0–.1`; **.11.1 ✅** ∪∩filter TRIPLET; новый **6.6.9.12** полный «Подготовить»+«Ход» (`.0`…`.5`); next **6.6.9.12.0**; **.9** 014 и **6.10.6.4** отложены |
| 2026-12-10 | 0.16.85 | **6.6.9.11 ✅** «Ход» разбор блоков AGG (агент/схемы) + L2 ∪; unique ≤1; SQL `26-1210-…-agg-unique`; unit 7∪6→9; next **6.6.9.9** или **6.10.6.4** |
| 2026-12-10 | 0.16.84 | **6.10.6.3 ✅** «Ход» Проверить|Применить: L1 Режим/Отбор @212/К записи|Запись/PART; dry monf3 413/3649; next **6.10.6.4** или **6.6.9.9** |
| 2026-12-10 | 0.16.83 | **6.6.9.8 ✅** smoke 051 UI: recognize 29/29 manual=2 → «Ход»; ProgPrep ~244с reuse AggRow · B0…B2 в логе (MATCH=18 soft=11); next **6.6.9.9** |
| 2026-12-10 | 0.16.82 | **6.6.9.7 ✅** (sibling→бэклог) · **6.6.9.10 ✅** лог «Ход» B0…B2 + краткий recognize→`iilmResults`; unit `MonfAggCostLogStats`; next **6.6.9.8** |
| 2026-12-10 | 0.16.79 | **6.6.9.6 ✅** B1s+B2 + perf `updateBatch`/C-batch/dirty; smoke monf8 ProgPrep **11 с** (дыра 195); next **6.6.9.7** |
| 2026-12-10 | 0.16.80 | **6.6.9.7 🔶** таксономия сетки RU + detail; CK `26-1210-…-grid-status`; reuse AggRow; smoke 051 ALL/TRIPLET HOLE |
| 2026-12-10 | 0.16.81 | **6.6.9.7 override** `stcSource`/`stcAutoKey` + `setImpIpgLoadMonfAggRowStc` + модалка домена; «Подготовить»=accept mapping |
| 2026-12-09 | 0.16.78 | **6.6.9.5f ✅** UI обзор из AggRow (F5); smoke monf3 AGG r9–37 → 29 rows stamped 172/187 WARN 195; fSh≥39; next **6.6.9.6** |
| 2026-12-09 | 0.16.77 | **6.6.9.5e ✅** Excel∈AGG→AggRow (`extractAggCostWindows`/`stampAggRows`); recognize+ProgPrep B1; Row cost clear; 4 unit; next **6.6.9.5f** |
| 2026-12-09 | 0.16.76 | **6.6.9.5d ✅** DAO/GQL `impIpgLoadMonfAggRows` + StagingService AggRow; deleteAgg clears children; next **6.6.9.5e** |
| 2026-12-09 | 0.16.75 | **6.6.9.5c ✅** DDL `ags.impIpgLoadMonfAggRow` noM6 OBJECT_ID=2125224063; SQL `26-1209-imp-ipg-load-monf-agg-row/`; next **6.6.9.5d** |
| 2026-12-09 | 0.16.74 | WBS **6.6.9.5b–.5f** AggRow (staging cost ≠ fSh); **5b design gate ✅**; next **6.6.9.5c** DDL |
| 2026-12-09 | 0.16.73 | **6.6.9.5a UX C ✅** `recognizeImpIpgLoadMonfAggCost` + review-грид AGG; soft WARN ProgPrep; smoke monf3 stamped=2; next **6.6.9.6** |
| 2026-12-09 | 0.16.72 | **6.6.9.5 ✅** B1 `MonfAggCostStamp` ∈ AGG ∩ filter + WARN; 4 unit; smoke monf8; next **6.6.9.6** |
| 2026-12-09 | 0.16.71 | **6.6.9.4 ✅** Gate AGG≥1 + B0; global-B снят; smoke monf8 ERROR/OK; next **6.6.9.5** |
| 2026-12-09 | 0.16.70 | **6.6.9.3 ✅** UI «AGG cost» + Cursor browser smoke 051 r8–37 (`iilmaKey=2`); next **6.6.9.4** |
| 2026-12-09 | 0.16.69 | **6.6.9.2 ✅** GraphQL CRUD AGG (`impIpgLoadMonfAggs` + create/update/delete); next **6.6.9.3** UI |
| 2026-12-09 | 0.16.68 | **6.6.9.1 ✅** DDL `ags.impIpgLoadMonfAgg` noM6; SQL `26-1209-imp-ipg-load-monf-agg/`; next **6.6.9.2** |
| 2026-12-09 | 0.16.67 | WBS **§6.6.9** impl AGG+B (`.0`✅ … `.10`☐); next **6.6.9.1** DDL · параллельно **6.10.6.3** |
| 2026-12-09 | 0.16.66 | Design gate **AGG+B** ✅ [agg-cost-b](./notes/26-1209-c2-ldm-agg-cost-b.md); table-to-db §3.2 B0…B2; каталог §4 |
| 2026-12-09 | 0.16.65 | Канон лога «Ход»: [hod-log-catalog](./notes/26-1209-c2-ldm-hod-log-catalog.md); деревья из 610; черновики Apply/Compare; next **6.10.6.3** |
| 2026-12-09 | 0.16.64 | **6.10.6.2 ✅** Подготовить: L1 Gate/B→D/E/F/G/H/blocks/PART; smoke 014 ipgPn=140 (~6м) · 060 ipgPn=8 (36с); next **6.10.6.3** |
| 2026-12-08 | 0.16.63 | Re-parse 014/051/060 после схем оператора: 645·35с / 4590·3м52с / 46·6с; лог = ipgsNm; dots=0; next **6.10.6.2** |
| 2026-12-08 | 0.16.62 | Окна схем: UI edit; лог по имени `ipgSh`; dots не остаются после Parse; next **6.10.6.2** |
| 2026-12-08 | 0.16.61 | Re-check окон: **060** АД 143–389 (Row=46); **051** ИД 39–128 + АД 130–12639 (Row=4590); лог Parse: окно ⊂ «Окна схем», «Чтение / разбор» ⊂ окно, `.femsq-log-dots`; next **6.10.6.2** |
| 2026-12-08 | 0.16.60 | **1.4 ✅** 014/051/060 Parse на полном объёме (645 / 4619 / 87 Row); next **6.10.6.2** |
| 2026-12-08 | 0.16.59 | **1.4.4 ✅** полный 051/`Свод` · окна 8–12639 · Row=**4619** · t=**4м 1с**; next **1.4.5** |
| 2026-12-08 | 0.16.58 | **1.4.3 ✅** полный 014/`2026` · окно 166–13233 · lim `I полугодии` (BE) · Row=**645** · t=**63с**; next **1.4.4** |
| 2026-12-08 | 0.16.57 | **1.4.1–1.4.2 ✅** batch Row/RowRev · heartbeat+poll · ∈ fSh; next **1.4.3** |
| 2026-12-08 | 0.16.56 | **1.4.0 / §4.6:** accept на 3 файлах · измерения без SLA · heartbeat в «Ход»; next **1.4.1** |
| 2026-12-08 | 0.16.55 | **6.10.6.1.3 ✅** Parse→Row/RowRev · вкладки · unit · ProgPrep без auto-Sh; next **1.4** accept |
| 2026-12-08 | 0.16.54 | **§4.5** отсев Parse + DDL **`impIpgLoadMonfRowRev`** (noM6); next был 1.3 |
| 2026-12-08 | 0.16.53 | **6.10.6.1.2a ✅** рамка «Разобрать» (fSh gate · staging на сервере · вкладка · без auto-Sh); next **6.10.6.1.2b** середина |
| 2026-12-08 | 0.16.52 | **6.10.6.1.2 ✅** целевое дерево Parse (Файл/Параметры/Чтение + L2); next был **6.10.6.1.3** |
| 2026-12-08 | 0.16.51 | **6.10.6.1.1 ✅** инвентарь Parse monf 2 (32/301; gap: нет L1 Параметры / L2); next **6.10.6.1.2** |
| 2026-12-08 | 0.16.50 | **6.10.6.0 ✅** контракт лога (L0×4, L1+, open/collapse, summary/body); next **6.10.6.1.1** |
| 2026-12-08 | 0.16.49 | **6.10.6** переопределён: **вглубь** иерархии лога (4 кнопки; деталь Parse); 051/060 → после; next **6.10.6.0** |
| 2026-12-08 | 0.16.48 | **6.10.5.4** «Проверить/Применить» однострочно + muted warning; next **6.10.6** |
| 2026-12-08 | 0.16.47 | **6.10.5.3** UI Cursor browser: monf **2** · dry «Проверить» → 1–2 stub, 3 свежий, 4 stub; next **6.10.6** |
| 2026-12-08 | 0.16.46 | **§6.10** фаза A ✅; UX «Ход» **6.10.5.1–.3 ✅** (журнал: сохранить 1..N−1 + пометка); next **6.10.6** фаза B · 014 |
| 2026-12-07 | 0.16.45 | **§6.13 ✅** (6.13.6 accept); Лимиты B′/rowEdit; next **§6.10.2** фаза A · 014 |
| 2026-12-04 | 0.16.44 | Structure A: вкладки Дерево\|Сверка + FemsqTable сессий схемы; next **6.13.6** accept |
| 2026-12-04 | 0.16.43 | **§6.13** PART master–detail (шапка / add·remove stCost); next **6.13.6** accept |
| 2026-12-04 | 0.16.42 | **§6.13** решение **A**: под таблицей Планы — подвкладки **Лимиты** \| **Группы**; next **6.13.6** accept |
| 2026-12-04 | 0.16.41 | **§6.13.5 ✅** CRUD `ipgSh` на Общее; next **6.13.6** accept |
| 2026-12-04 | 0.16.40 | **§6.13.4 ✅** Планы+Группы (FemsqTable + FemsqTreeList); next **6.13.5** |
| 2026-12-04 | 0.16.39 | **§6.13.3 ✅** Файл/Покрытие/Настройки + PART (`ipgLdMStcPart`); next **6.13.4** |
| 2026-12-04 | 0.16.38 | **§6.13.2 ✅** Заметка-подвкладка + og-lookup алиасов; next **6.13.3** |
| 2026-12-04 | 0.16.37 | **§6.13.1 ✅** Access-лукап UtPl (`ogaCode`/`agNm` + FE util); next **6.13.2** |
| 2026-12-04 | 0.16.36 | **§6.12.6 ✅** accept с замечаниями; **§6.13** UI polish (лукап UtPl, Планы+Группы, PART, раскладка, ipgSh); next **6.13.1** |
| 2026-12-03 | 0.16.35 | **§6.12** раскладка LdM + «Сессии загрузки»; §6.10 ⏸; next **6.12.1** |
| 2026-12-03 | 0.16.34 | **§6.11** контракт покрытия Rslt (A/lazy/зерно); **6.10.1** ✅; next **6.10.2** (фаза A · 014) |
| 2026-12-03 | 0.16.33 | **ipgpNum:** фикс парсера (формулы A) + renumber ipg30 1…663; note formula-cache; next **6.10.1** |
| 2026-12-03 | 0.16.32 | **§6.10** повтор: откат noM6 (207/4); метод = оператор в browser; next **6.10.1** |
| 2026-12-03 | 0.16.31 | §6.10 агентский прогон (снят) — откат 0.16.32 |
| 2026-12-03 | 0.16.30 | **§6.10** WBS операторский accept UI LdM (014/051/060); next **6.10.1** |
| 2026-12-03 | 0.16.29 | **§7 ✅** (7.6: business-processes 2.1.0 MVP DEV); next был §8 → сдвинут за 6.10 |
| 2026-12-03 | 0.16.28 | **§7.5 ✅** unit+smoke PASS; fix computed `rap_datePeriod`; next **7.6** |
| 2026-12-03 | 0.16.27 | **§7.4 ✅** отправители периода (GQL+UI split); next **7.5** smoke |
| 2026-12-03 | 0.16.26 | **§7.3 ✅** UI Периоды RA (Ревизии→меню); next **7.4** отправители |
| 2026-12-03 | 0.16.25 | **§7.2 ✅** GraphQL CRUD ra_period + enriched lookup; next **7.3** UI |
| 2026-12-03 | 0.16.24 | **§7.0–7.1 ✅** контракт В5 + Access migrate (sender=distinct); next **7.2** GraphQL |
| 2026-12-03 | 0.16.23 | **§7** WBS 7.0–7.6 (G5 MVP периоды+отправители); note g5; В5 🔶; next **7.0** |
| 2026-12-03 | 0.16.22 | §6.9.2 ✅ UI-smoke A+B; §6.9.3 ✅; money display; next §7 |
| 2026-12-03 | 0.16.20 | LdM: **6.9.3** филиалы — branchColumn + ipgLdMOgAlias UNIQUE(ag,alias); next реализация |
| 2026-12-02 | 0.16.19 | LdM: **6.9.2** UI-smoke A (LdM) + B (грид Планы) в Cursor browser; note 692; next **6.9.2.1** |
| 2026-12-02 | 0.16.18 | LdM: **6.9.1 ✅** compare PART/C + smoke 014/051/ALL; next §6.9 хвост / §7 |
| 2026-12-02 | 0.16.17 | LdM: **6.9.1** stCost PART+фильтр (1.1–1.7+UI); next **6.9.1.8/.10** smoke |
| 2026-12-02 | 0.16.16 | LdM: **6.8 ✅** HTML-лог spans + UI ProgPrep/Compare/«Ход»; next **6.9**/§7 |
| 2026-12-02 | 0.16.15 | LdM: **6.7 ✅** compare/G-ip (`compareImpIpgLoadMonf`); next **6.8** UI |
| 2026-12-02 | 0.16.14 | LdM: **6.6.8 ✅** smoke 014 (16/16) + 051 slice (7/7); fix NPE List.of; next **6.7** |
| 2026-12-02 | 0.16.13 | LdM: **6.6.7 ✅** MERGE staging→UtPlP/LmMn@212 (dual→max lim); next **6.6.8** smoke |
| 2026-12-02 | 0.16.12 | LdM: **6.6.6 ✅** H ось T (`MonfStagingMoneyNormalizer` + `AggAxis`); next **6.6.7** MERGE |
| 2026-12-02 | 0.16.11 | LdM: **6.6.5 ✅** E+G двоящуры (`MonfDualBranchMerger` 3/3); next **6.6.6** H |
| 2026-12-02 | 0.16.10 | LdM: **6.6.4 ✅** ProgPrep A–F + smoke 014 (ipgPn 32); next **6.6.5** G |
| 2026-12-02 | 0.16.9 | LdM: **6.6.3 ✅** DDL Sh/Row noM6 + тонкий GraphQL; next **6.6.4** ProgPrep A–F |
| 2026-12-02 | 0.16.8 | LdM: **6.6.2 ✅** design gate; WBS **6.6.3–6.6.8** (DDL→A–F→G→H→MERGE→smoke); next **6.6.3**; 6.9 PART backlog |
| 2026-12-02 | 0.16.7 | LdM: **6.6a→6.6.1**, **6.6.2** алгоритм [table-to-db](./notes/26-1202-c2-ldm-table-to-db.md) |
| 2026-12-02 | 0.16.6 | LdM: **схема блоков ✅** (граф+〔W〕политика); был next §6.7 |
| 2026-12-02 | 0.16.5 | LdM: идеал боковика (stubEl/мульти-DAG) → ADR 014 + [ideal-note](./notes/26-1202-c2-stub-multidag-ideal.md); as-is |
| 2026-11-27 | 0.16.4 | §6.6 ✅: apply Monf→UtPlP/LmMn@212 (32/32 @utPl205); next §6.7 |
| 2026-11-27 | 0.16.3 | §6.5 ✅: parse Monf 014 (hits=301/loaded=32); next §6.6 apply |
| 2026-11-27 | 0.16.2 | §6.1–6.4 ✅: DDL/GraphQL/UI `impIpgLoadMonf`; next §6.5 parse |
| 2026-11-27 | 0.16.1 | §5 ✅: триаж 1.4 — блокеров O1/O2 нет; residuals→backlog; next §6 LdM |
| 2026-11-27 | 0.16.0 | §4.3 ✅ / **O2 закрыт**: G-ip 3/3 + `_2606`@507×212 ag_Pl≠0; next §5/§6 |
| 2026-11-27 | 0.15.9 | §4.2 ✅: GraphQL+UI LmMn/UtPlP + AggAxis/G-agg; smoke PASS; next §4.3 |
| 2026-11-27 | 0.15.8 | §4.1 ✅: Access G3 inventory+VBA+migrate; next §4.2 GraphQL+UI LmMn |
| 2026-11-27 | 0.15.7 | §4.0 UI-browser accept ✅ (nav/канон/CRUD create+delete); next §4.1 |
| 2026-11-27 | 0.15.6 | §4.0.3 ✅ / **§4.0 закрыт**: smoke fnSt(3,214)+CRUD; next §4.1 |
| 2026-11-27 | 0.15.5 | §4.0.2 ✅: UI «Структура затрат» + канон 212=Σ(присутствующих частей); next §4.0.3 |
| 2026-11-27 | 0.15.4 | §4.0.1 ✅: GraphQL/DAO `stCost*` (stnType=2, stCostNm); next §4.0.2 UI |
| 2026-11-27 | 0.15.3 | O2 §4.0.1+ **разблок**: 0096 ✅; next §4.0.1 CRUD stCost |
| 2026-11-27 | 0.15.2 | O2 §4.0.1+ ⏸: спин-офф **0096** cost-net correctness; P-2026-11-27-002 |
| 2026-11-27 | 0.15.1 | §4.0.0 ✅: процесс A CRUD stCost; планы=пункты; инвентарь net=3; WBS 4.0.1–3 |
| 2026-11-27 | 0.15.0 | §4.00.5 ✅ канон-зерно S×C×T×M → контракт O2 §1; §4.00 ✅; next §4.0 |
| 2026-11-27 | 0.14.9 | §4.00.4 ✅ копейки: DoD A/B/G-agg + G-ip (ADR 012); ось T δ→M12; контракт O2 |
| 2026-11-27 | 0.14.8 | Филиал multi вне O2: Решение 013 + обход «к большему филиалу»; glossary 1.15; P-2026-11-27-001 |
| 2026-11-27 | 0.14.7 | §4.00.4a Access LdM: якоря Код/лимит, схемы из fSh, M/Q→iuplpM*; C@stCost и филиал не грузятся |
| 2026-11-27 | 0.14.6 | §4.00.2–3 ✅ T/C; минимум схем+12M+тройках; open филиал/копейки |
| 2026-11-27 | 0.14.5 | 52 виды vs 53 цели; Стройки=**56**; **51**=OutLim; Excel=53; glossary 1.14 |
| 2026-11-27 | 0.14.4 | DBHub: 45 потомок 2; 51 без рёбер stRel |
| 2026-11-27 | 0.14.3 | «Стройки» = sti **51** (не 2); glossary |
| 2026-11-27 | 0.14.2 | §4.00.1: Стройки/ПИР = разделы stIpg; пакет Excel = Стройки; ПИР-файл позже |
| 2026-11-27 | 0.14.1 | §4.00 изучение шаблона+примеров; Scope агент/АД\|ИД; note template-study |
| 2026-11-27 | 0.14.0 | §3.6.5 ✅ B–D @508–510; §3.6 закрыт; §3.7.6 → O2 §4.2.x; старт O2 + note UtPl/Lim |
| 2026-11-26 | 0.13.2 | §3.5.6 UX load-points: один «Ход загрузки»; toolbar A; лог на всю высоту |
| 2026-11-26 | 0.13.1 | §3.5.5 ✅ UI-smoke C: JAR412 · ipg31/load12 Parse→Reconcile→Apply · cleanup; 9–11 целы |
| 2026-11-26 | 0.13.0 | §3.5.5 UI-smoke C лог: новая `SMOKE_LOG_*` ИП + cleanup; без load 9–11 |
| 2026-11-26 | 0.12.9 | Хвост факт×stCost RS → план [fn2-stcost-fact-rs](./chat-plan-26-1126-fn2-stcost-fact-rs.md) (0094); C2 next = O2 |
| 2026-11-26 | 0.12.8 | §3.7 ✅: sh remap+`ipgPnLim`←Sm*; ag_* NN; лим RS δ≈0; default sh=2; факт-аддитив stCost RS 🔶 |
| 2026-11-26 | 0.12.7 | §3.7: шаг 2 ipgpSh (FROM_PREV \| else **2**, без хвоста 4) → оживить ag_* / §3.6.4 |
| 2026-11-26 | 0.12.6 | §3.6 🔶: ревизии 15–17 ✅; smoke stCost EXIT=0; лим-аддитив ✅; факт RS пуст на 507 |
| 2026-11-26 | 0.12.5 | §3.6 перед O2: UI ревизии 3/5/6 (dir 15) + smoke stCost + **аддитив 195+172+187=212** (лим/факт; план≈0) |
| 2026-11-26 | 0.12.4 | §3.5.1 ✅; 20×`801/901/905` → §6 вне объёма (оставить в Excel); next O2 |
| 2026-11-26 | 0.12.3 | §3.5.1.prep ✅: пакет B (00a/03/04/05/02/06 + RUNBOOK); исполнение ☐ |
| 2026-11-26 | 0.12.2 | §3.5.1: выбран вариант **B** (remap 7 + UPDATE + insert 72 + verify + re-apply); без исполнения |
| 2026-11-26 | 0.12.1 | §3.5 ✅: даты `_2606`+smoke A; лог iilResults; full-diff пакет (import ⏸ отПрод) → O2 |
| 2026-11-26 | 0.12.0 | §3.5 prep перед O2: full-diff cstAgPn · даты `_2606` · smoke · лог загрузки |
| 2026-11-25 | 0.11.31 | §3.4: UI Leaves smoke 411 + цепи 507–510 (A–D); остался отПрод 73 |
| 2026-11-25 | 0.11.30 | §3.4 🔶: apply C/D + recheck A/B; note acceptance-34; блокер отПрод 73 кодов |
| 2026-11-25 | 0.11.29 | §3.2.9 ✅ feQuLib 0.1.21 L6 + Leaves consume; §3.2.8.5 ✅; next §3.4 |
| 2026-11-25 | 0.11.28 | Порядок UX: §3.2.9 → §3.2.8.5 → §3.4 (3.4 ждёт фильтра+колонок) |
| 2026-11-25 | 0.11.27 | В13=B: §3.2.8.5 колонки; §3.2.9 filter TreeList≈Table; note 26-1125 |
| 2026-11-25 | 0.11.26 | Контекст пункта ≈ Access ipgMin: код/стройка/агент раздельно + SmOth/AgFee/CostAdjust/Reserv; JAR 409 |
| 2026-11-25 | 0.11.25 | §3.2.8.4 ✅ FemsqTreeList на Пункты; §3.2.8 UX закрыт; next §3.4 |
| 2026-11-25 | 0.11.24 | §3.2.8.3 ✅ apply → Leaves «Загрузка пунктов»; Structure=ПТСФ; next 3.2.8.4 |
| 2026-11-25 | 0.11.23 | §3.2.8.2 ✅ Leaves: FemsqCardStrip ИП + вкладки Общее/Пункты/Загрузка…; next 3.2.8.3 |
| 2026-11-25 | 0.11.22 | §3.2.8.A–D→.1–.4; §3.2.8.1 ✅ тема CardStrip (токены + feQuLib 0.1.20); next 3.2.8.2 |
| 2026-11-25 | 0.11.21 | §3.2.8 UX: Structure=ПТСФ; Leaves=вкладки+Загрузка пунктов+TreeList (§2.5.2a→.4); решения владельца; next 3.2.8.1 |
| 2026-11-25 | 0.11.20 | §3.2.7.3–.4 ✅ UI один клик+лог; smoke A skipped=398; B 576/45 CSTAGPN; §3.2 закрыт; next 3.4 |
| 2026-11-25 | 0.11.19 | §3.2.7.1–.2 ✅ partial+idempotent apply: createPnWithSt, skippedAlreadyCount, unit; next 3.2.7.3 UI лог |
| 2026-11-25 | 0.11.18 | Целевой UX apply: partial + идемпотентный повтор + лог (§3.2.7, контракт §5.8); G5-BCD не блокер первого клика; next 3.2.7 |
| 2026-11-25 | 0.11.17 | §3.2.5–.6 ✅ UI + smoke A; G5-BCD пакет 73 кодов `26-1125_11-32`; next был §3.4 |
| 2026-11-25 | 0.11.16 | §3.2.4 ✅ bulk apply: ImpIpgPointsApplyService + applyImpIpgPoints; load8→ipg27 398/398; next 3.2.5 |
| 2026-11-25 | 0.11.15b | G5 ✅: отПрод TSV → noM6 import (+3 cst, +24 cstAg, +92 cstAgPn); load8 398/398; next §3.2.4 |
| 2026-11-25 | 0.11.15a | G5 prep: продОбмен `26-1125_09-50` AES `…_CSTAGPN_MISSING.zip` (92 кода load8); ждём отПрод |
| 2026-11-25 | 0.11.15 | §3.2.3 ✅ ipgpSh: ImpIpgShResolveService + query impIpgShResolve; load8 398×4 / vs17 202+196; next 3.2.4 |
| 2026-11-25 | 0.11.14 | §3.2.2 ✅ sti L←S: ImpIpgStiInheritService + query impIpgStiInherit; load8 398/0; next 3.2.3 |
| 2026-11-24 | 0.11.9 | Баг #6 parser fixed (JAR 395); UI Cursor smoke §3.1.7.1–.2 open=0; next 3.1.7.3 R+C |
| 2026-11-24 | 0.11.13 | §3.2.1 ✅ Gate: ImpIpgPointsGateService + GraphQL; JAR 397; load8 ready; next 3.2.2 |
| 2026-11-24 | 0.11.12 | §3.2.0 ✅ Prep пунктов (notes …-points-prep-320); gap cstAgPn 92/398; next 3.2.1 Gate |
| 2026-11-24 | 0.11.11 | §3.2 → дети 3.2.0–.6 (gate/sti/ipgpSh/bulk/UI/smoke A); B–D→§3.4; next 3.2.0 |
| 2026-11-24 | 0.11.10 | §3.1.7 пилот ✅: R=6, ipg C/D=29/30, ПТСФ×4 open=0, edge≡etalon U/R; next §3.2 |
| 2026-11-24 | 0.11.8 | §3.1.7.2 ✅ B=ipg28 · load9 · sql_i open=0 (50); JAR 394 MANUAL=inPool; next 3.1.7.3 R+C |
| 2026-11-24 | 0.11.7 | §3.1.7.1 ✅ U=stNet5 · A=ipg27 · load8 · sql_0 open=0; JAR 393; next 3.1.7.2 B/sql_i |
| 2026-11-24 | 0.11.6 | §3.1.7.0 ✅ Prep: JAR 389 thin+FE; app :8080; шара sql_*; noM6+stNet2; next 3.1.7.1 U+A |
| 2026-11-24 | 0.11.5 | §3.1.7 пилот Structure UI ×4 ИП 2026 (оператор в Cursor browser); notes pilot; §3.2/3.4 сдвинуты после пилота; next 3.1.7.0 |
| 2026-11-24 | 0.11.4 | §3.1.6.3 ✅ сверка: ImpIpgReconcileService + GraphQL; Structure UI parse/сверить/«не сопоставлено»/+/map/alias; smoke sql_0→stNet2; next §3.2 |
| 2026-11-24 | 0.11.3 | §3.1.6.2 ✅ парсер основного листа → impIpg (S/L, path в iiCtx); mutation parseImpIpgLoad; smoke sql_0=39S/398L, sql_iii; next 3.1.6.3 UI |
| 2026-11-24 | 0.11.2 | §3.1.6.1 ✅ DDL noM6 + GraphQL/DAO/service каркас; SQL `26-1124-imp-ipg-load`; next 3.1.6.2 парсер |
| 2026-11-24 | 0.11.1 | §3.1.6 → дети 3.1.6.1 каркас / 3.1.6.2 парсер / 3.1.6.3 сверка UI; next 3.1.6.1 |
| 2026-11-24 | 0.11.0 | Вердикт O1→контракт notes/26-1124; §3.1.5✅ / next 3.1.6 реализация; В10–В12; дерево 3.2/4/6 уточнены; §2.0.1 B |
| 2026-11-23 | 0.10.4 | Structure UI: feQuLib `FemsqCardStrip` 0.1.19 + `FemsqTreeList` вместо sidebar/FemsqTree; next 3.1.5 |
| 2026-11-23 | 0.10.3 | UI-smoke Structure на JAR 387: alias/createChild/move/detach/attach; фикс createChild под INSTEAD OF `stIpg_insert`; next 3.1.5 |
| 2026-11-23 | 0.10.2 | §3.1.1–3.1.4: ipgSh=4; GraphQL+UI alias/attach/move; clone уже был; next 3.1.5 парсер/map |
| 2026-11-23 | 0.10.1 | В7–В9 ✅: ipgpSh prev-IP/4/unique; clone затем edit; multi-Nm+UI map; notes §5.2/§8 |
| 2026-11-23 | 0.10.0 | §3.0 ✅ дельта прод/Excel→требования O1 (сети 4/5, sti 255–263, ИП 30–34); В7–В8; next §3.1 |
| 2026-11-23 | 0.9.9 | Ось оператора O1→O2; дерево: O1 годовая ИП перед планами; LdM отделён от §2.0.1; §0.1/§4/В2–В6; next = блок 3 |
| 2026-11-23 | 0.9.8 | §2.6 ✅ приёмка 1.1 noM6; COUNTS vs эталон; JAR 382; блок 2.* закрыт |
| 2026-11-23 | 0.9.7 | §2.5.3 ✅ UI цепей: create/rename/delete + add/remove ipgChRl |
| 2026-11-23 | 0.9.6 | Хвост §2.5.2a FemsqTreeList; §2.4.3 ✅ цепи CRUD (ipgCh name only — stNet/late/yyyy computed) |
| 2026-11-23 | 0.9.5 | §2.5.2 ✅ Leaves UI: InvestmentProgramsView + FemsqTree (ipgPn roots; Планы/Лимиты stub) |
| 2026-11-23 | 0.9.4 | §4 leaves-tree-ui: ответы 1–4 без скринов (Lim/UtPl/Lm/stCostNm) |
| 2026-11-23 | 0.9.3 | Черновик Leaves UI: `ipgPn`=корень дерева, оси Structure/Планы/stCost lazy |
| 2026-11-23 | 0.9.2 | Скрины Leaves: `2026-1123_sql.zip` → `notes/…/2026-1123-ipg-forms/` (ipg/ipgMin); Q2 ✅ |
| 2026-11-23 | 0.9.1 | Нумерация дерева: `2.0a`→`2.0.1` … `2.5c`→`2.5.3`; дети вложены под 2.0/2.4/2.5 |
| 2026-11-23 | 0.9.0 | §2.4.2 ✅ Leaves GraphQL: ipg/ipgPn/ipgStPn + unique + setStructure |
| 2026-11-23 | 0.8.0 | §2.4.1/2.5.1 ✅ Structure: GraphQL+DAO+UI FemsqTree; nav «Инвестиции» |
| 2026-11-20 | 0.7.0 | §2.3 ✅ migrate 1.1; Access≠эталон качества; порядок 2.4.1→2.4.3 |
| 2026-11-20 | 0.6.0 | §2.2A ✅ VBA/таблицы Structure+Leaves; кандидаты GraphQL mutations |
| 2026-11-20 | 0.5.3 | Эталон карточки ИП = полная `ipg` (не Min); проверки оптимизировать |
| 2026-11-20 | 0.5.2 | Q5: ИП→цепь через форму Access (иногда руками в таблицах из‑за глюков) |
| 2026-11-20 | 0.5.1 | Ответы Q1–Q5: ipgMin; скрин stNetIpg; Rl_t=ipgChRl; боль CRUD вне хаба |
| 2026-11-20 | 0.5.0 | §2.1 ✅ Access UI G1+G4 stIpg; заметка notes/…-access-ui-g1-g4-stipg.md; Q1–Q5 |
| 2026-11-20 | 0.4.4 | §2.0.4 ✅: отПрод `femsq_ipg_st_etalon_20261120.zip` → шара + from-prod/tsv |
| 2026-11-20 | 0.4.3 | Выгрузка эталона через SSMS SQLCMD (`01c`); догрузка AES `15-31_…_SQLCMD.zip` |
| 2026-11-20 | 0.4.2 | Пакет продОбмен 26-1120_14-45_в_Прод_IPG_ST_ETALON.zip (эталон st/ipg) |
| 2026-11-20 | 0.4.1 | §2.0.3: эталон прод без вката; Structure→Leaves; дубли sql_iii; stCost UI → к 1.3 (A±B) |
| 2026-11-20 | 0.4.0 | §2.0.2: DAG st/stRel/stNet; параллель stCost; multi-parent; Excel↔DEV gap; UI структуры |
| 2026-11-20 | 0.3.1 | Цель: сырой Excel→staging(stiKey via stIpgNm)→ipgPn+ipgStPn; суррогат вне объёма |
| 2026-11-20 | 0.3.0 | §2.0.1: процесс SSMS→impIpg→3×INSERT; ipgSh=4 «Не определена»; ручной CRUD ipg/ipgPn |
| 2026-11-20 | 0.2.1 | Образцы ИП 2026 на шаре `excel/2026-1120/ipg-sql-load/`; этап 2.0 |
| 2026-11-20 | 0.2.0 | Метод: старт с 1.1 + описание Access с UI; отказ от shortcut MVP=G3; дерево §3 |
| 2026-11-20 | 0.1.0 | Старт: дерево, G1–G5, MVP vs полный D1.1, вопросы владельцу |
