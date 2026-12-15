# C2 §6.6.2 — алгоритм: таблица Monf → структура данных БД

**Дата:** 2026-12-02 · **Задача:** 0081 · **План:** §6.6.2  
**Статус:** ✅ design gate (§6.6.2) · **§6.6.3–6.8 ✅** — A–H + MERGE + smoke + compare + HTML/UI; next **§6.9**/§7  
**Опоры (три слоя LdM):**

| Слой | Документ | Роль |
|------|----------|------|
| Перенос Excel → сервер | [o6-ldm-monf](./26-1127-c2-o6-ldm-monf.md) | сессия `impIpgLoadMonf`, parse staging, каркас apply |
| Структура блоков | [ldm-decomp-graph](./26-1130-c2-ldm-decomp-graph.md) · [`.mmd`](./26-1130-c2-ldm-decomp-graph.mmd) | stubs шаблона/агентов, оси C/F/O/W, S/D |
| **Алгоритм загрузки** | **этот файл** | от общего к частному: подготовка → распознанный лист → записи домена |
| Журнал «Ход» (UI) | [hod-log-catalog](./26-1209-c2-ldm-hod-log-catalog.md) | контракт L0×4 · деревья по кнопкам · маппинг на фазы §3 |
| AGG + шаг B | [agg-cost-b](./26-1209-c2-ldm-agg-cost-b.md) | design gate: окна AGG · filter ∩ AGG · B0…B2 |

**Зерно / деньги:** [O2 contract](./26-1127-c2-o2-utpl-lim-contract.md) · ADR 012  
**Порядок оператора (этап 2):** [excel-load §4](./26-1124-c2-o1-excel-load-contract.md#4-порядок-оператора)  
**Идеал stubEl (не R1):** [ideal-note](./26-1202-c2-stub-multidag-ideal.md) · ADR 014

---

## 1. Назначение

Описать **pipeline** загрузки помесячного плана: от подготовки исходных данных оператором до записей в канон БД (`ipgUtPl*` / lim / календарь филиала / отчёт), опираясь на схему блоков.

**Не** дублировать: CRUD-детали экранов, паспорта stubs, CRUD `stCost`, деревья HTML-лога «Ход» (→ [каталог](./26-1209-c2-ldm-hod-log-catalog.md)).  
**От общего к частному:** фазы на схемах; детали правил — по мере обсуждения.

---

## 1.1 Журнал «Ход» (наблюдение пайплайна)

Оператор видит ход загрузки в панели «Ход» (пять кнопок / четыре L0).  
**Канон деревьев и контракт** — [26-1209-c2-ldm-hod-log-catalog](./26-1209-c2-ldm-hod-log-catalog.md).  
Связь фаз этого note с кнопками: каталог §2.2 (Разобрать→Parse/fSh · Подготовить→§3.2 · Проверить|Применить→Write · Сравнить→§6.7).

---

## 2. Входы и выходы (черновик)

| | |
|--|--|
| **Старт алгоритма** | Оператор готов готовить данные под выбранной `ipg` (годовая ИП / пункты уже на месте — этап 1) |
| **После Prep** | `ipgUtPl` ∈ группе `ipgUtPlGr` (и группа учтена для цепи/`_2606`); `impIpgLoad` + `impIpgLoadMonf` (+ целевые диапазоны схем); можно жать «Загрузить» / «Разобрать» |
| **После ProgPrep** | Persist-таблица импорта: строки диапазонов fSh + проставленные id (`cstAgPn` / `stcKey` / `ipgpKey` / опц. `og`); лог сирот |
| **Выход** | Set-based запись плана/лимита (цель; не построчный Access); отчёт; §6.7 |
| **MVP сегодня (§6.6)** | In-memory parse + построчный apply **@212**; без persist staging / без fSh |

---

## 3. Общая схема алгоритма

После кнопки «Загрузить»: **ProgPrep** (программная подготовка таблицы) → затем set-based запись в домен (фаза к обсуждению) → контроль.

```mermaid
flowchart TB
  Start([Start]) --> Prep["Подготовка исходных данных\nдля помесячного плана"]
  Prep --> ProgPrep["Программная подготовка\nтаблицы импорта"]
  ProgPrep --> Write["Запись помесячного плана в БД\n(set-based, цель)"]
  Write --> End([End])
```

Детализация: Prep — §3.1 · ProgPrep — §3.2 (черновик).

---

## 3.1. Подпроцесс: подготовка исходных данных

Операторский контур **до** кнопки загрузки.  
`ipgUtPlGr` **включаем обязательно** в Prep: apply файла формально может идти на `Monf↔ipgUtPl`, но без группы (и привязки к цепи) легко «забыть» предусловие для последующего `_2606`.

```mermaid
flowchart TB
  S([Start Prep]) --> U["ensure ipgUtPl\nпод ipg"]
  U --> G{"ipgUtPlGr\nесть?"}
  G -->|нет| G1["создать ipgUtPlGr"]
  G -->|да| Bind
  G1 --> Bind["привязать ipgUtPl → группа\n(ipgUtPlGrP)"]
  Bind --> Chain["учесть группу на цепи\n(ipgChRl*UtPlGr)\nдля _2606"]
  Chain --> L{"impIpgLoad\nпод ipg есть?"}
  L -->|нет| L1["создать impIpgLoad\n«группа файлов Excel»"]
  L -->|да| M
  L1 --> M["ensure impIpgLoadMonf:\nпуть, лист, якоря,\nсвязь iilmUtPl"]
  M --> F["ensure диапазоны схем\n(fSh*: АД/ИД/…,\nstart–end строк)"]
  F --> E([End Prep:\nготово к «Загрузить»])
```

| Шаг | Сущность | Заметки |
|-----|----------|---------|
| План | `ipgUtPl` | `iuplIpg` = текущая ИП; комбо только эта ИП |
| Группа планов | `ipgUtPlGr` + `ipgUtPlGrP` | ensure; смена одного плана агента → часто **новая** группа + старые UtPl + новый ([контракт §4](./26-1124-c2-o1-excel-load-contract.md#4-порядок-оператора)) |
| Цепь / `_2606` | `ipgChRl` / `_2606` → `UtPlGr` | **не** вешать Gr на Monf; без этого шага mastering потом «пустой» по плану |
| Группа файлов | `impIpgLoad` | часто уже есть после O1; не плодить без нужды |
| Файл плана | `impIpgLoadMonf` | путь, `iilmSheet`, `limColumn` / `quarter` / `sumFirst`, `iilmUtPl` → [Monf §4](./26-1127-c2-o6-ldm-monf.md) |
| Диапазоны схем | Access `ipgLdm_fSh`; цель — дети Monf | **целевой** шаг; MVP DEV parse/apply 014 — **без** persist `fSh` |
| UI «Загрузить» | FEMSQ: «Разобрать» → «Проверить»/«Применить» | конец Prep = данные готовы к этому контуру |

---

## 3.2. Подпроцесс: программная подготовка таблицы импорта 🔶

**После** «Загрузить» / «Разобрать». В отличие от Access (сразу Find маски + построчная запись) — сначала **материализация + пакетная идентификация** на сервере; построчный обход домена **не** цель.

**Предусловия:** (1) диапазоны **fSh** (стройки/схемы) — Parse; (2) **AGG-окна** cost (≥1) + опц. `iilmStcFilter` — [design gate AGG+B](./26-1209-c2-ldm-agg-cost-b.md).

```mermaid
flowchart TB
  S([Start ProgPrep]) --> Mat["A. Staging уже с «Разобрать»\n(строки ∈ fSh)"]
  Mat --> B0["B0. Gate AGG ≥1\n+ filter"]
  B0 --> B1["B1. Stamp stcKey\n∈ AGG ∩ filter"]
  B1 --> B1s["B1s. Структура AGG\n↔ DAG stCost"]
  B1s --> B2["B2. Перенос whitelist\nна блоки ROOT"]
  B2 --> Cst["C. Коды → cstAgPn"]
  Cst --> Ipg["D. ipgPn ROOT"]
  Ipg --> Br["E. Филиал → og"]
  Br --> Log["F. Сироты / нераспознанное"]
  Log --> Dual["G. Двоящуры"]
  Dual --> Kop["H. Копейки / оси"]
  Kop --> E([End ProgPrep])
```

*As-is до impl AGG:* один шаг B = global exact-match по всему staging (устаревает). Цель — B0…B2.

### Порядок шагов

| Шаг | Что | Зачем такой порядок |
|-----|-----|---------------------|
| **A** | Staging ∈ fSh уже с Parse (Excel на «Подготовить» не читать) | Материализация отделена от ProgPrep |
| **B0–B2** | AGG обязателен; stamp только ∈ AGG ∩ `iilmStcFilter`; структура; перенос whitelist | [agg-cost-b](./26-1209-c2-ldm-agg-cost-b.md) · **не** global `ipgCostItsNmAll` |
| **C** | Distinct коды `???-???????` → `cstAgPn`; dotted — вне scope | Как Access-маска |
| **E** | Филиал → `og` | Нужен **до G′** |
| **I-block** | classify + bounds + PART; оси **C+T** ([iblock](./26-1215-c2-ldm-iblock-identity-gate.md)) · **.13.0.3 ✅** | До G′ |
| **G′** | **Двоящуры 2a**: только **identified ROOT**, код + ≥2 `og` → Σ на носитель | Иначе split lim не матчит SmTtl |
| **D** | I-passport: без `stcKey` + с `cstAgPn` → `ipgpKey`; skip `merged_into`; без матча → **корзина 2** | [корзины](./26-1211-c2-ldm-progprep-four-baskets.md) |
| **F** | Сироты / нераспознанное | ROOT без ipgPn и без `merged_into` |
| **H / SE** | Excel-δ закрывает **I-block**; post-D SE — к авторитету `ipgPn` | Не путать слои |

Пункты владельца **1 / 1.1 / 2 / 3** ↔ **C / D / B / E**. Листы 051 `двоящуры` / `копейки` — **не** вход парсера.

### B. AGG + cost (design gate 2026-12-09)

Канон: [26-1209-c2-ldm-agg-cost-b](./26-1209-c2-ldm-agg-cost-b.md).

Кратко: оператор задаёт AGG; фильтр файла приоритетен; вне AGG/filter — нераспознанное; filter∖AGG — WARN; шаблон 000 требует cost на уровне агента/схемы → AGG ≥1 обязателен.

### G. Двоящуры (multi → один филиал-носитель)

Опора: [ADR 013](../../../../project/decisions/013-utpl-branch-multi-defer.md) · [iblock](./26-1215-c2-ldm-iblock-identity-gate.md) · glossary multi · примеры 051 (`051-2001182` и др.).

| Правило | Содержание |
|---------|------------|
| Когда (as-is) | код + ≥2 `og`, lim≠0; PENDING/ROOT-кандидаты (.13.0.1) |
| Когда (цель) | **после I-block = +**; сначала только ROOT (2a); COST — только с общим `stcKey` (2b) |
| Ключ | **не** имя Excel; не «пересечение» по тексту |
| Действие | Σ мер → на филиал с **большей** суммой-носителем (lim года; tie-break — меньший excelRow + лог) |
| Остальные | доли обнулить / пометить `merged_into`; **не** писать отдельный UtPlP |
| Календарь | `cstAgPnBranch` — только носитель (как §10 графа) |
| Лист `двоящуры` | не читать; может остаться шпаргалкой оператора |
| Не делать в G | параллельный сплит в БД / ось branch на LmMn (отложено ADR 013); group-by name |

### H. Копейки / агрегация осей

Опора: [ADR 012](../../../../project/decisions/012-money-agg-axes.md) · [iblock](./26-1215-c2-ldm-iblock-identity-gate.md) · O2 DoD A/B · util `FemsqMoney` / `AggAxis`.

| Правило | Содержание |
|---------|------------|
| Цель | Арифметика **Excel-блока** (оси C+T, в т.ч. месяцы) — в **I-block** до G′; не откладывать «только год» |
| As-is | После G/D, на ROOT с `ipgpKey` (MVP без полной PART C) |
| Pipeline | `roundMln` → ось **C** (дерево stCost→ROOT на *checkable* рёбрах; filter N/A / «в т.ч.») → ось **T** |
| Классы δ | **Q/A** — autofix + лог; **A-hard** — блок не identified / не MERGE; **S** — не выдумывать разбивку |
| Post-D SE | к авторитету `ipgPn` (accept-lim), не повтор Excel-H |
| Лист `копейки` | **не** парсить (контракт O2) |
| Запись | set-based write читает **уже** нормализованные поля staging |

### Открытые вопросы (остаток)

1. ~~**DDL staging**~~ — ✅ §6.6.3.  
2. Dual АД+ИД одного кода — ✅ interim: MERGE max limYear на `ipgpKey` (014/051 smoke); G только при разных `og`.  
3. ~~Tie-break G~~ — ✅ меньший excelRow + лог.  
4. H на MVP только @212 wide vs сразу с PART.  
5. Access-блок `[Start,End]` (§3.3) — хранить ли на staging для будущего PART.

---

## 3.3. Access LdM: детект корня стройки и границ блока 📚

Источник: `Form_ipg_gt_LdM_t.cls` (`LoadWorkbook` / `LoadCst` / `testCst`) · `FindCstAP` · view `ags.ipgCostItsNmAll` (= `stCostNm`).  
Алгоритм **не идеален**, но годы работал вместе с правками файла и пределов `fSh` оператором — изучать обязательно.

### Фазы внутри одного `fSh` (АД/ИД)

```mermaid
flowchart TB
  A["1. Find/FindNext в колонке кода\nмаска ???-???????\nтолько строки ∈ fSh"] --> B["2. LoadCst на каждый hit"]
  B --> C{"lim года\n≠ 0 и numeric?"}
  C -->|нет| Skip["лог: нет лимита\nне кандидат"]
  C -->|да| D{"Offset+1 имя\n∈ ipgCostItsNmAll\n(= stCostNm)?"}
  D -->|да| Cost["лог: затраты + iciKey\nНЕ корень стройки\n(подрядчик — TODO в VBA)"]
  D -->|нет| Root["AddNew → ipgLdm_fShCst\nкод, scheme, Start=row,\nlim + M/Q с корня"]
  Root --> Dup{"unique index\nErr 3022?"}
  Dup -->|да| Warn["лог: попытка повторно\nдобавить стройку"]
  Dup -->|нет| Ok["лог: стройка"]
  Ok --> E["3. После всех Find:\nEnd = next.Start−1\nили fSh.End"]
  E --> F["4. FindCstAP(код)\n→ ldmfscCstAgPn"]
  F --> G["5. SQL: ipgPn по\nipg+cstAgPn+SmTtl\nCount=1 → write UtPlP"]
```

### Что Access считает «корнем стройки»

| Условие | Да / нет |
|---------|----------|
| Ячейка кода = `???-???????` (`xlWhole`) в колонке якоря «Код…» | обязательно |
| Строка ∈ `[ldmfsStart, ldmfsEnd]` текущего fSh | обязательно |
| Ячейка lim (смещение `ddOffset`) numeric и **≠ 0** | обязательно |
| Имя справа (`Offset(0,1)`) **точное** равенство в `ipgCostItsNmAll` | → **не** стройка («затраты») |
| Иначе | → **кандидат корня** → запись в `ipgLdm_fShCst` |

Следствие: **всё**, что с маской+lim и **не** имя из cost-пула, трактуется как имя/корень стройки (в т.ч. facet/HDR, если у строки случайно код маски и lim). Построчного обхода «всех строк листа» нет — только `Find` по маске.

### «Корень стройки + stCost»

Access **не** выделяет отдельный тип «стройка+статья» для загрузки UtPl:

- hit с именем ∈ cost-пула → только лог «затраты», **без** строки в `fShCst` и без сумм PART в UtPl;
- hit без cost-имени → один корень; суммы **только с этой строки** (212-семантика wide M/Q/Lim);
- внутренность блока **не** сканируется на статьи C.

`ldmfscEnd` задаёт **интервал блока** (от корня до строки перед следующим корнем / концом fSh). В write-path суммы из интервала **не** читаются — End в основном метаданные/запрос сверки. Для FEMSQ ProgPrep интервал ценен, если позже грузить PART/facets **внутри** `[Start, End]`.

### «Попытка повторно добавить стройку»

При `AddNew`/`Update` в `ipgLdm_fShCst`: DAO **3022** (дубликат индекса) → HTML-предупреждение, без MsgBox. Типичный смысл: тот же код (или ключ уникальности таблицы) уже добавлен в этом прогоне — часто два hit’а с одним кодом в одном fSh (или конфликт уникального ключа на код). Оператор чинит Excel или границы схемы.

В начале сессии: `DELETE * FROM ipgLdm_fShCst` — staging на прогон.

### После корней: `cstAgPn` и `ipgPn`

1. `FindCstAP`: `cstAgPn` where `cstapIpgPnN = код` → `ldmfscCstAgPn` (если нет — ключ пуст, дальше матч ipgPn падает).  
2. JOIN `ipgPn`: `ipgpIpg` ∧ `ipgpCstAgPn` ∧ `ipgpSmTtl = lim`; **Count=1** → `ipgpKey` и запись/сверка `ipgUtPlP`; Count=0 / >1 — в лог `testCst` (без тихого выбора при >1).  
3. При Update: опц. `ipgpSh ← ldmfscScheme` из fSh.

### Уроки для FEMSQ (не копировать слепо)

| Access | FEMSQ (направление ProgPrep) |
|--------|------------------------------|
| Find маски → фильтр cost-имя | Пакет: сначала stamp cost, потом корни (раздевание) — та же семантика «не cost ⇒ кандидат стройки», но set-based |
| Блок = Start..End между корнями | Имеет смысл **сохранить** для будущих PART/F внутри блока |
| Пишет только корень @212 | MVP тот же; PART — сверх Access |
| Оператор + Excel/fSh | Лог сирот / повторный Load; не ломать привычные рычаги |
| `ipgCostItsNmAll` = `stCostNm` | Тот же пул имён |

---

## 4. Фазы ↔ план C2 §6

| План | Фаза | Статус | Заметки |
|------|------|--------|---------|
| — | Start | ✅ | выбранная `ipg` (этап 1) |
| (Prep в note) | Prep — исходные данные оператора | 🔶 схема §3.1 | UtPlGr + цепь `_2606` |
| **6.6.2** | Алгоритм (этот note) | ✅ design gate | 2026-12-02 |
| **6.6.3** | DDL staging | ✅ 2026-12-02 | Sh/Row noM6 + GraphQL CRUD |
| **6.6.4** | ProgPrep A–F | ✅ 2026-12-02 | persist + stamps; smoke 014 32/32 |
| **6.6.5** | ProgPrep G двоящуры | ✅ 2026-12-02 | E og + G merge; unit 3/3 |
| **6.6.6** | ProgPrep H копейки/оси | ✅ 2026-12-02 | ось T; AggAxis 11 + H 3; без PART C |
| **6.6.7** | Set-based MERGE @212 | ✅ 2026-12-02 | selector + applyTotalMonths212; dual→max lim |
| **6.6.8** | Smoke 014→051 | ✅ 2026-12-02 | 014:16/16; 051 slice:7/7; G multi вне среза |
| **6.7** | Sum compare / G-ip | ✅ 2026-12-02 | compare mutation; T/Ex gate; G-ip diag |
| **6.8** | HTML-лог / polish | ☐ ← next | |
| **6.9** | PART C / F write / … | ☐ | backlog |
| — | End | ✅ граница | |

Skeleton apply §6.6 — узкий путь; цель заменить write на **6.6.7**.

---

## 5. MVP vs полный объём

| | MVP (§6.5–6.6) | Полный (цель note) |
|--|----------------|-------------------|
| Prep: UtPl + Monf | вручную / smoke | тот же ensure-контур |
| Prep: UtPlGr + цепь | легко пропустить | **обязателен в алгоритме** (§3.1) |
| Prep: fSh | нет | диапазоны схем под Monf (**нужны** для ProgPrep A) |
| ProgPrep | нет (in-memory parse) | persist + B→…→E · **G/H** |
| Двоящуры | ручной Excel (ADR 013) | шаг **G** на staging |
| Копейки | ручной Excel; AggAxis при UI-save | шаг **H** на staging до MERGE |
| Write | построчный Java @212 | **set-based** MERGE после G+H |
| Facets F/W | не пишем | S детект; D/write по спросу |
| Филиал | по §10 графа / ADR 013 | calendar `cstAgPnBranch` |
| Контроль | — | §6.7 compare / G-ip |

---

## 6. История

| Дата | Что |
|------|-----|
| 2026-12-02 | Каркас note + Mermaid Start→End; план §6.6.2 |
| 2026-12-02 | Prep: общая схема + подпроцесс; **UtPlGr**/цепь для `_2606`; fSh как цель |
| 2026-12-02 | ProgPrep §3.2 черновик: fSh→persist, раздевание B→C→D, set-based write; открытые вопросы |
| 2026-12-02 | §3.3 Access: Find маски → cost-фильтр → fShCst → End блока → ipgPn; «повторно добавить стройку» |
| 2026-12-02 | ProgPrep **G** двоящуры (ADR 013) + **H** копейки/оси (ADR 012) до set-based write |
| 2026-12-02 | Design gate ✅; фазы ↔ план **6.6.3–6.6.8**; next DDL staging |
| 2026-12-02 | **6.6.3 ✅** DDL `impIpgLoadMonfSh`/`Row` на noM6; тонкий DAO/GraphQL; next **6.6.4** |
| 2026-12-02 | **6.6.4 ✅** ProgPrep A–F + `progPrepImpIpgLoadMonf`; smoke 014 ipgPn 32; next **6.6.5** |
| 2026-12-02 | **6.6.5 ✅** E Филиал→og + G `MonfDualBranchMerger`; tie-break excelRow; next **6.6.6** |
| 2026-12-02 | **6.6.6 ✅** H `MonfStagingMoneyNormalizer` + ось T в AggAxis; wired в progPrep; next **6.6.7** |
| 2026-12-02 | **6.6.7 ✅** MERGE из staging; dual same ipgPn → max limYear; unit selector 3/3; next **6.6.8** |
| 2026-12-02 | **6.6.8 ✅** smoke 014 limMatch 16/16; 051 slice 7/7 (fSh+alias); NPE List.of; next **6.7** |
| 2026-12-02 | **6.7 ✅** `compareImpIpgLoadMonf` (Sm−UtPl / axisT / G-ip); 014 T=16 G=0; next **6.8** |
| 2026-12-09 | Ссылка на канон лога «Ход»: [hod-log-catalog](./26-1209-c2-ldm-hod-log-catalog.md) · §1.1 |
| 2026-12-09 | §3.2: шаг B → B0…B2 (AGG ∩ filter); design gate [agg-cost-b](./26-1209-c2-ldm-agg-cost-b.md) |
