# C2 LdM — design gate: AGG-окна + идентификация cost (шаг B)

**Дата:** 2026-12-09 · **Задача:** 0081 · **План:** [chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md) §6.6.2 / §6.10.6  
**Статус:** ✅ **design gate** (2026-12-09) · impl 🔶 **6.6.9.1–.5f ✅** · **6.6.9.6** code/unit/recognize · ProgPrep full 051 ⛔ N+1 (§10)  
**Опоры:** [table-to-db §3.2](./26-1202-c2-ldm-table-to-db.md) · [decomp §8 / §8b](./26-1130-c2-ldm-decomp-graph.md) · [stcFilter §6.9.1](./26-1202-c2-ldm-69-stcost-part.md) · [каталог «Ход» §4](./26-1209-c2-ldm-hod-log-catalog.md#progprep) · шаблон `000` / агенты 014·051·060

---

## 1. Проблема

As-is шаг **B** («Подготовить»): exact-match имени строки staging ↔ весь `ipgCostItsNmAll` (~150 имён / 89 ключей) **по всему** staging (тысячи строк).

Слабости:

- имена в Excel модифицированы / составные / суффикс в коде (`014-…_СМР`);
- нет контекста «это декомпозиция лимита, а не шапка»;
- нет сверки **структуры** дерева cost с DAG `stCost`;
- полный пул на весь лист размывает ответственность оператора.

---

## 2. Решения (зафиксировано)

### 2.1 AGG-окна оператора

| # | Решение |
|---|---------|
| 1 | Границы **агрегированных** блоков cost задаёт **только оператор** (как fSh для строек). Система не угадывает. |
| 2 | **Обязательно ≥1** AGG-окно; в нём **≥1** строка. Типично — общий блок агента. |
| 3 | Дополнительно — окна по схемам; **не обязательно** по всем схемам. |
| 4 | 0 окон AGG → **стоп** «Подготовить» (ERROR), не residual global-B. |
| 5 | AGG ≠ fSh: fSh — нарезка строек/схем для Parse; AGG — контуры декомпозиции лимита по `stCost` (агент / схема). |

Обоснование шаблона **000** ([decomp](./26-1130-c2-ldm-decomp-graph.md)): cost под **всего агент** (C9–11) и под **схема** (C14–16 / C91–93) — требование бланка (**T**). Минимум реальных планов: «Всего = СМР\|Подрядные + Оборудование + Прочие». Пустой AGG в продукте с шаблоном не согласуется.

### 2.2 Приоритет `iilmStcFilter` и география AGG

| Слой | Роль |
|------|------|
| **`iilmStcFilter`** | **Приоритет по ключам.** `TRIPLET` / `CUSTOM` → разрешённые `stcKey`. `ALL` / null → ограничения по ключам нет. |
| **AGG-окна** | География строк и источник whitelist имён при `ALL`. |

Правила штампа `stcKey` / роли COST:

1. Строка ∈ **union(AGG)**. Вне AGG cost **не** идентифицируем.  
2. Имя → кандидат `stcKey` (пул, нормализация `:` / синонимы, позже суффикс 014).  
3. Если фильтр задан → штамп **только если** `stcKey ∈ filter`.  
4. Если `ALL`/null → штамп опознанных в AGG; опознанные ключи/имена = whitelist для переноса на блоки строек.  
5. Ключ из фильтра **не найден** в AGG → **WARN**, не стоп.  
6. Вне правил → **не** COST → учёт в **нераспознанном** (таблица по образцу RowRev; UI — позже).

**Запрещено:** «общая» идентификация по всему листу против всего `ipgCostItsNmAll`.

### 2.3 Фазы B (вместо одного global-B)

| Фаза | Что |
|------|-----|
| **B0** | Gate AGG ≥1; чтение строк ∈ AGG; лог N окон / filter |
| **B1** | Stamp ∈ AGG ∩ filter (см. §2.2) |
| **B1s** | Сверка дерева имён AGG с DAG `stCost` (в пределах whitelist) → совместимо / дыры / лишнее / нужна правка домена |
| **B2** | Перенос whitelist на блоки ROOT (тот же каркас); residual **не** открывает полный пул |
| **B3** | (позже) persist нераспознанного в отдельную таблицу + вкладка |

Порядок ProgPrep: Gate (fSh + staging + filter + **AGG**) → **B0…B2** → C → D → E…H → PART (фильтр на write уже согласован с whitelist).

### 2.4 Non-goals (этот gate)

- Автопоиск границ AGG по бланку.  
- Обязательные AGG по **всем** схемам.  
- UI таблицы нераспознанного в том же PR, что DDL AGG (можно развести).  
- Ломать текущий MVP-штамп на 014 до пилота 051.  
- Хардкод «только тройка» в загрузчике (тройка — через `TRIPLET`).

---

## 3. Контур данных

| Вопрос | Решение |
|--------|---------|
| Хранение | **`ags.impIpgLoadMonfAgg`** (отдельно от fSh) — SQL `26-1209-imp-ipg-load-monf-agg/` · **6.6.9.1 ✅** |
| Колонки | `iilmaKey` · `iilmaMonf` · `iilmaScheme` NULL=общий · `iilmaNum` · `iilmaStart`/`End` · `iilmaNote` · `iilmaCreated` |
| UI | «Общая»: вкладка «AGG cost» (≥1) — **6.6.9.3 ✅** |
| Gate | «Подготовить»: нет AGG → ERROR — **6.6.9.4 ✅** |
| Нераспознанное | sibling RowRev — **6.6.9.7** |

---

## 4. Пилот (критерии accept, без impl сейчас)

| Файл | AGG оператора | Фильтр | Ожидание |
|------|---------------|--------|----------|
| **051** | общий **r9–37** (зафиксировано UI/DEV) | TRIPLET vs ALL | лучший пилот структуры; ALL глубже тройки; staging fSh сейчас с r39 — для B1 в 9–37 нужно окно схем / re-parse |
| **060** | ≥1 из r9–14 / r77–81 | TRIPLET | короткий AGG; ПИР-имена вне filter → нераспознанное / WARN |
| **014** | общий итог/шапка | TRIPLET | суффикс `_СМР` — **хвост** пилота, не блокер gate |

Эталон структурной сверки B1s — **051**.

---

## 5. Связь с «Ход»

Целевое дерево L2 под «Штампы»: **B0 AGG** · **B1 stamp** · **B1s структура** · (B2 в summary) — [каталог §4](./26-1209-c2-ldm-hod-log-catalog.md#progprep).  
As-is до impl: один L2 «B stcKey по имени» (global) — помечать устаревающим.

---

## 6. Next после gate → WBS плана

Мероприятия в плане чата: **§6.6.9** ([chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md)).

| Шаг | Содержание | Статус |
|-----|------------|--------|
| **6.6.9.0** | Design gate (этот note) | ✅ 2026-12-09 |
| **6.6.9.1** | DDL AGG-окон Monf (DEV + MSSQL2012) | ✅ 2026-12-09 · noM6 |
| **6.6.9.2** | GraphQL CRUD AGG | ✅ 2026-12-09 |
| **6.6.9.3** | UI «Общая»: агрегированные окна (≥1) | ✅ 2026-12-09 · smoke 051 |
| **6.6.9.4** | Gate AGG в ProgPrep; снять global-B | ✅ 2026-12-09 |
| **6.6.9.5** | B1 ∈ AGG ∩ filter; WARN filter∖AGG; unit | ✅ 2026-12-09 |
| **6.6.9.5a** | UX C: «Распознать cost» на AGG + review имя/сетка; soft gate ProgPrep | ✅ 2026-12-09 |
| **6.6.9.5b** | Design gate **AggRow** — staging cost независимо от fSh (§9) | ✅ 2026-12-09 |
| **6.6.9.5c** | DDL `ags.impIpgLoadMonfAggRow` (DEV + MSSQL2012) | ✅ 2026-12-09 · noM6 `2125224063` |
| **6.6.9.5d** | DAO / GraphQL AggRow + query обзора | ✅ 2026-12-09 |
| **6.6.9.5e** | Extract Excel ∈ AGG → AggRow; retarget recognize + ProgPrep B1 | ✅ 2026-12-09 |
| **6.6.9.5f** | UI обзор из AggRow; smoke 051 r9–37 | ✅ 2026-12-09 |
| **6.6.9.6** | B1s структура + B2 перенос whitelist | 🔶 code+unit+recognize; ProgPrep full 051 — **стоп** (§10) |
| **6.6.9.7** | Нераспознанное (статусы AggRow / sibling; вкладка) | ☐ |
| **6.6.9.8** | Smoke 051 (+ 060/014 каркас) | ☐ |
| **6.6.9.9** | Хвост 014: суффикс / шапка колонок | ☐ |
| **6.6.9.10** | Лог «Ход» B0…B2 + фиксация | ☐ |

Параллельно допустим **6.10.6.3** (Проверить|Применить) — не блокер друг друга.

---

## 7. UX C — итерация B без дробления тулбара (✅ 2026-12-09)

Тулбар L0×4 / 5 кнопок **не** дробим (варианты A/B/D — бэклог при появлении ещё циклов).

| Место | Действие |
|-------|----------|
| Вкладка **AGG cost** | кнопка **«Распознать cost»** = Gate AGG + B0+B1; идемпотентно; review-грид (имя / сетка-каркас) |
| Тулбар **«Подготовить»** | полный ProgPrep; soft WARN при 0 штампов ∈AGG (не hard-stop) |
| «Ход» | полный лог по-прежнему у «Подготовить»; краткий лог recognize — позже с **6.6.9.10** |

Цикл: AGG ≥1 → «Распознать cost» → правка синонимов / окна / filter → повтор → «Подготовить».

**Контракт:** mutation `recognizeImpIpgLoadMonfAggCost` · DTO review `nameStatus`/`gridStatus` · FE `IpgLoadMonfPanel` вкладка AGG.

**UI (2026-12-09):** toolbar (кнопка + chips + help tooltip) · внутр. вкладки **Окна** / **Обзор** (после «Распознать» → Обзор) · без двух `fill`-таблиц в одной колонке.

---

## 8. Design gate: AggRow — staging cost независимо от fSh (✅ 2026-12-09)

### 8.1 Проблема

`impIpgLoadMonfAgg` задаёт **окна**, но B1 / «Распознать cost» читают только `impIpgLoadMonfRow` (= Parse ∈ **fSh**).  
Пилот 051: AGG **r9–37**, fSh с **r39** → пересечение пусто. Расширять fSh нельзя: оператор сужает окна схем, чтобы отсечь мусор.

### 8.2 Решение (зафиксировано)

| # | Решение |
|---|---------|
| 1 | Новая таблица **`ags.impIpgLoadMonfAggRow`** — промежуточные **строки** cost ∈ union(AGG). |
| 2 | **Не** расширять fSh ради cost-шапки; fSh / Row — только стройки. |
| 3 | Пишет **«Распознать cost»** (и тот же путь в ProgPrep B0+B1): Excel ∈ AGG → clear+insert AggRow → штамп filter. |
| 4 | ProgPrep **B1 / B1s / whitelist** читают **AggRow**, не Row строек. |
| 5 | Overlap AGG∩fSh: источник правды по cost — **AggRow**; в Row строек cost не штампуем (вне AGG — clear, как сейчас). |
| 6 | «Нераспознанное» (6.6.9.7) — статусы на AggRow (`nameStatus` / позже sibling); не путать с RowRev (хвост Parse ∈ fSh). |

**Отвергнуто:** писать AGG∖fSh в Row (FK на Sh + мусор в «Промежуточной»); только live-read без persist (ломает F5 / «Подготовить не читает Excel» для B); пихать в RowRev.

### 8.3 Колонки (черновик DDL → 6.6.9.5c)

| Колонка | Тип | Смысл |
|---------|-----|--------|
| `iilmarKey` | int IDENTITY PK | |
| `iilmarMonf` | int NOT NULL FK→Monf | сессия |
| `iilmarAgg` | int NOT NULL FK→Agg | окно-источник |
| `iilmarExcelRow` | int NOT NULL | строка Excel |
| `iilmarName` | nvarchar(512) NULL | имя |
| `iilmarCode` | nvarchar(64) NULL | код (если есть) |
| `iilmarLimYear` | decimal(23,8) NULL | lim год (млн); опц. для UI/B1s |
| `iilmarStcKey` | int NULL | штамп после B1 |
| `iilmarNameStatus` | nvarchar(16) NOT NULL | `OK\|NONE\|AMBIGUOUS\|FILTERED\|WARN_FILTER` |
| `iilmarGridStatus` | nvarchar(16) NOT NULL | `OK\|PENDING\|MISSING` (B1s углубит) |
| `iilmarCreated` | datetime | |

UNIQUE `(iilmarMonf, iilmarExcelRow)`. Индекс по `iilmarMonf`, `iilmarAgg`.  
Меры Q/M — **не** в MVP (только limYear при наличии в Excel); при необходимости — позже.

### 8.4 Потоки

```
Окна AGG (≥1)
 → «Распознать cost»
 → Excel ∈ union(AGG)  [не fSh]
 → AggRow (persist) + stamp filter
 → UI «Обзор» читает AggRow
 → «Подготовить»: B1 из AggRow → whitelist → B2 на ROOT в Row
```

Parse / Row / RowRev **без изменений** контракта ∈ fSh.

### 8.5 Accept (после 5c–5f)

| Критерий | |
|----------|--|
| 051 AGG r9–37, fSh с 39 | «Распознать» заполняет AggRow >0; fSh не расширен |
| TRIPLET | штампы 172/187 (и WARN 195 если нет в блоке) |
| F5 | обзор из БД без повторного Excel до следующего recognize |
| «Промежуточная» | без строк 9–37 |

### 8.6 Non-goals

- Автопоиск границ AGG.  
- MERGE UtPl из AggRow (write по-прежнему через ROOT/PART на Row).  
- Полный B1s DAG в том же PR, что DDL (→ 6.6.9.6).

---

## 9. История

| Дата | Что |
|------|-----|
| 2026-12-09 | Design gate ✅: AGG обязателен; filter приоритет; B0–B2; пилот 051; без кода |
| 2026-12-09 | WBS плана **§6.6.9.0–.10**; next **6.6.9.1** DDL |
| 2026-12-09 | **6.6.9.1 ✅** `ags.impIpgLoadMonfAgg` на noM6; SQL `26-1209-imp-ipg-load-monf-agg/`; next **6.6.9.2** |
| 2026-12-09 | **6.6.9.2 ✅** GraphQL CRUD `impIpgLoadMonfAgg(s)` + create/update/delete; DAO/service; next **6.6.9.3** UI |
| 2026-12-09 | **6.6.9.3 ✅** вкладка «AGG cost» в `IpgLoadMonfPanel`; API CRUD; browser smoke monf=3 / `iilmaKey=2` start=8 end=37; next **6.6.9.4** |
| 2026-12-09 | **6.6.9.4 ✅** `ensureAggWindows` + L2 B0; global-B снят; smoke monf=8 ERROR без AGG / OK с AGG (`stcStamped=0`); next **6.6.9.5** |
| 2026-12-09 | **6.6.9.5 ✅** `MonfAggCostStamp` B1; WARN filter∖AGG; 4 unit; smoke monf=8 AGG 145–160 → stc=2 + WARN 195; next **6.6.9.5a** |
| 2026-12-09 | **6.6.9.5a UX C ✅** «Распознать cost» + review-грид; soft gate ProgPrep; smoke GraphQL+browser monf=3; next было 6.6.9.6 |
| 2026-12-09 | **6.6.9.5b ✅** design gate AggRow (§8): staging cost ≠ fSh; next **6.6.9.5c** DDL |
| 2026-12-09 | **6.6.9.5c ✅** DDL `ags.impIpgLoadMonfAggRow` noM6 OBJECT_ID=`2125224063`; SQL `26-1209-imp-ipg-load-monf-agg-row/`; next **6.6.9.5d** |
| 2026-12-09 | **6.6.9.5d ✅** DAO/GQL `impIpgLoadMonfAggRows` + StagingService AggRow; deleteAgg→clear children; next **6.6.9.5e** |
| 2026-12-09 | **6.6.9.5e ✅** `extractAggCostWindows` → AggRow + `stampAggRows`; recognize/ProgPrep B1 без fSh; Row cost clear; 4 unit; next **6.6.9.5f** |
| 2026-12-09 | **6.6.9.5f ✅** UI обзор из `impIpgLoadMonfAggRows` (F5); smoke monf3 AGG r9–37 → AggRow=29 stamped=2 (172/187) WARN 195; fSh≥39; next **6.6.9.6** |
| 2026-12-09 | **6.6.9.6 🔶** B1s+B2 code/unit; recognize monf3 OK (дыра 195); full ProgPrep 051 **остановлен** — N+1 `updateRow` (§10) |

---

## 10. ProgPrep perf · abort 2026-12-09

**Стоп:** curl + restart Boot (~15 мин). Не AGG тормозил.

| Что | Факт |
|-----|------|
| Компакт AGG | recognize monf3: AggRow=29 · stamped 172/187 · B1s дыра **195** · ~8 с ✅ |
| Полный ProgPrep | monf3 Row=**4590** (полный «Свод» 051), не срез AGG |
| JDBC | ~**12 000** `Opening JDBC` на одном `exec-4` за ~15 мин; ~13 conn/с |
| Корень | `JdbcImpIpgLoadMonfRowDao.update`: **новый** connection на UPDATE + ещё `findByKey` (= **2 conn/строка**); без pool; без `updateBatch` |
| Петли | ProgPrep B2/D/E/G/H/PART — `stagingService.updateRow` построчно; `unchanged()` — линейный поиск → O(n²) |
| Прецедент | Parse уже чинили batch (`6.10.6.1.4.1`); **update-путь ProgPrep — нет** |
| Состояние БД | после abort: частичные штампы (COST≈744) — staging monf3 «грязный» |

**Вывод:** smoke B1s = recognize; полный ProgPrep на 051 до `updateBatch` (+ без лишнего findByKey) — блокер. Кандидат WBS: perf-фикс рядом с **6.6.9.6/.8** или хвост 6.10.
