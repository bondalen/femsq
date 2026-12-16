# C2 LdM — design gate: AGG-окна + идентификация cost (шаг B)

**Дата:** 2026-12-09 · **Задача:** 0081 · **План:** [chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md) §6.6.2 / §6.10.6  
**Статус:** ✅ **design gate** (2026-12-09) · impl 🔶 **.0–.14/.12 ✅** · хвост **.9** / Compare  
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
| **6.6.9.5.1** | UX C: «Распознать cost» + review (бывш. 5a) | ✅ 2026-12-09 |
| **6.6.9.5.2** | Design gate **AggRow** — staging cost ≠ fSh (бывш. 5b) | ✅ 2026-12-09 |
| **6.6.9.5.3** | DDL `ags.impIpgLoadMonfAggRow` (бывш. 5c) | ✅ 2026-12-09 · noM6 `2125224063` |
| **6.6.9.5.4** | DAO / GraphQL AggRow + обзор (бывш. 5d) | ✅ 2026-12-09 |
| **6.6.9.5.5** | Extract Excel ∈ AGG → AggRow; B1 (бывш. 5e) | ✅ 2026-12-09 |
| **6.6.9.5.6** | UI обзор из AggRow; smoke 051 r9–37 (бывш. 5f) | ✅ 2026-12-09 |
| **6.6.9.6** | B1s + B2 + perf | ✅ 2026-12-10 |
| **6.6.9.6.1** | B1s AGG ↔ DAG stCost | ✅ 2026-12-10 |
| **6.6.9.6.2** | B2 перенос whitelist ∪ → ROOT | ✅ 2026-12-10 |
| **6.6.9.6.3** | ProgPrep `updateBatch` / dirty G–PART | ✅ 2026-12-10 |
| **6.6.9.7** | Таксономия сетки + ручной stcKey | ✅ 2026-12-10 |
| **6.6.9.7.1** | MATCH…DUP · RU UI · detail | ✅ 2026-12-10 |
| **6.6.9.7.2** | Override AUTO/MANUAL + модалка | ✅ 2026-12-10 |
| **6.6.9.7.3** | «Подготовить»=принятие; sibling → бэклог | ✅ |
| **6.6.9.8** | Smoke 051 UI recognize+Hod + ProgPrep reuse | ✅ 2026-12-10 · ALL · 29/29 |
| **6.6.9.9** | Явные code/name колонки (014 AF/AG; не суффикс) | ✅ 2026-12-16 · [ADR 016](../../../../project/decisions/016-ldm-monf-explicit-code-name-columns.md) |
| **6.6.9.10** | Лог «Ход» B0…B2 + краткий recognize | ✅ 2026-12-10 |
| **6.6.9.11** | Разбор блоков (агент/схемы) + ∪ + unique ≤1 | ✅ 2026-12-10 |
| **6.6.9.11.0** | L1 агент/схемы · Итог ∪ · DDL ≤1 | ✅ 2026-12-10 |
| **6.6.9.11.1** | ∪∩filter · «вне профиля» · problems; TRIPLET smoke | ✅ 2026-12-11 |
| **6.6.9.12** | Полный «Подготовить»: шаги C…PART + «Ход» | 🔶 |
| **6.6.9.12.0** | Инвентарь «Ход» monf3 vs каталог §4.1 | ✅ 2026-12-11 · [note](./26-1211-c2-ldm-66912-progprep-hod-inventory.md) |
| **6.6.9.12.1** | B2: stCost на стройках + L2 лог | ✅ 2026-12-11 · `MonfB2HodLog` |
| **6.6.9.12.2** | C/D читаемый лог под «Штампы B→D» | ✅ 2026-12-11 · `MonfCdHodLog` |
| **6.6.9.12.3** | F сироты / вне профиля на fSh | ✅ 2026-12-11 · `MonfFHodLog` |
| **6.6.9.12.4** | G / H / блоки ROOT / PART — лог оператора | ☐ |
| **6.6.9.12.5** | Smoke полный «Подготовить» 051 TRIPLET+ALL | ✅ 2026-12-11 |

**6.10.6.4** Compare — после закрытия **6.6.9.12** (не блокер друг друга по коду, приоритет — полный ProgPrep).

---

## 7. UX C — итерация B без дробления тулбара (✅ 2026-12-09)

Тулбар L0×4 / 5 кнопок **не** дробим (варианты A/B/D — бэклог при появлении ещё циклов).

| Место | Действие |
|-------|----------|
| Вкладка **AGG cost** | кнопка **«Распознать cost»** = Gate AGG + B0+B1; идемпотентно; review-грид (имя / сетка-каркас) |
| Тулбар **«Подготовить»** | полный ProgPrep; soft WARN при 0 штампов ∈AGG (не hard-stop) |
| «Ход» | полный лог у «Подготовить» (разбор блоков + ∪ + штампы); краткий L0=2 после «Распознать» — **6.6.9.11 ✅** |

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

### 8.3 Колонки (черновик DDL → 6.6.9.5.3)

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
| 2026-12-11 | **6.6.9.13.0 ✅** четыре корзины + UI «Стройки»; note `26-1211-…-four-baskets` |
| 2026-12-11 | **6.6.9.12.0 ✅** инвентарь ProgPrep monf3; next **.12.1** B2 лог |
| 2026-12-11 | WBS: `5a–5f`→`5.1–5.6`; **.11.1 ✅** ∪∩filter; **6.6.9.12** полный «Подготовить»+«Ход»; next **.12.0** |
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
| 2026-12-10 | **6.6.9.6 ✅** + perf: `updateBatch` / C `findKeysByCodesExact` / dirty G–PART; smoke monf**8** ProgPrep **11 с** (B1s дыра 195); monf2 AGG truncation → **6.6.9.9** |
| 2026-12-10 | **6.6.9.7 🔶** таксономия сетки + RU UI + detail; SQL CK grid-status; reuse AggRow; **override stcKey** (§12) |
| 2026-12-10 | **6.6.9.7 override** DDL `iilmarStcSource`/`StcAutoKey` · mutation `setImpIpgLoadMonfAggRowStc` · модалка дерева с именами · «Подготовить» = принятие сопоставления |

---

## 10. ProgPrep perf (закрыто 2026-12-10)

**Симптом (2026-12-09):** full ProgPrep monf3 (4590 Row) ~15 мин / ~12k JDBC — не AGG.

| Фикс | Содержание |
|------|------------|
| `updateBatch` | один JDBC + `addBatch`/`executeBatch` chunk 500; `update` без `findByKey` |
| C | `CstAgPnDao.findKeysByCodesExact` (IN ≤500) вместо N×`findByCodeExact` |
| Dirty | B2+C+D / G / H / blocks / PART — только изменённые; G→H in-memory |
| Smoke | monf **8** (060, 46 Row) · AGG 145–160 · **11 с** · B1s дыра 195 · stc=2 |

**Остаток:** полный 051 по WireGuard всё ещё тяжёл для многократного UPDATE. Truncation `iilmarName` на широком AGG 014 → **6.6.9.9**.

**2026-12-10 доп.:** ProgPrep не перечитывает Excel, если AggRow уже со штампами (после «Распознать»); сравнение dirty по `BigDecimal.compareTo`. Полный connection/UoW (perf B) — ещё открыт.

---

## 11. Таксономия сетки (UI RU) · 2026-12-10

| Код | Подпись UI | Смысл |
|-----|------------|--------|
| MATCH | ✓ путь соответствует | родители в AGG / лист filter |
| SHALLOWER | ↑ ближе (нет родителя в AGG) | плоский список / нет родителя |
| DEEPER | ↓ дальше по ветви | предок есть, промежуточный уровень нет |
| SIDE | ↔ вне ветви опознанных | ключ вне DAG |
| HOLE | ○ нет в файле (дыра) | ожидали ∈ scope (TRIPLET/CUSTOM) |
| DUP | ⧉ дубль stcKey | несколько Excel → один ключ |
| PENDING | · сетка не считалась (имя) | нет stcKey |

Панель под обзором: путь домена, глубина, недостающий родитель, `actionHint` (RU).

SHALLOWER/DEEPER/DUP — **мягкие**: hint предлагает сменить узел или принять и «Подготовить», а не «обязательно добавить родителя».

---

## 12. Ручной выбор «Имя → домен» (§6.6.9.7) · 2026-12-10

**Проблема:** exact-name без пути (r9/r10→182 DUP; плоский бланк под «Всего») — оператор не чинит домен, а **привязку строки**.

**Решение**

| Элемент | Содержание |
|---------|------------|
| DDL | `iilmarStcSource` `AUTO\|MANUAL`, `iilmarStcAutoKey`; SQL `26-1210-imp-ipg-load-monf-agg-row-stc-override/` (на noM6 применено) |
| Mutation | `setImpIpgLoadMonfAggRowStc(id, stcKey, resetToAuto)` → пересчёт B1s, clear+insert |
| Recognize | MANUAL по `excelRow` **сохраняется** при повторном «Распознать cost» |
| UI | Обзор: колонка «Источник»; деталь «Выбрать в домене…» / «Сбросить к авто»; модалка `FemsqTreeList` + все имена (`monfLoadableStCosts.names`) |
| Завершение | **«Подготовить»** = оператор **принимает** текущее AggRow-сопоставление как вход ProgPrep (диалог-сводка: штамп / ручных / soft-сетка). Отдельный флаг «принято» не вводим — ответственность оператора. Структура правится в «Структура затрат», затем снова «Распознать» / ручной выбор |

Цикл: AGG → Распознать → (правка домена вне Monf) → ручной выбор узлов → **Подготовить**.

**Хвост UI:** отдельная sibling-вкладка «имена / синонимы» в Monf — **бэклог** (CRUD имён остаётся в «Структура затрат»).

---

## 13. Лог «Ход» B0…B2 · 6.6.9.10 ✅ 2026-12-10

| Место | Содержание |
|-------|------------|
| ProgPrep L2 | B0 окна r…; B1 AggRow/stamped/**manual**/сетка + reuse\|Excel; B1s сетка; B2 whitelist keys |
| «Распознать cost» | краткий L0=2 → `iilmResults` (`logHtml` в mutation); closing «полный ProgPrep — Подготовить» |
| Util | `MonfAggCostLogStats` · unit 1/1 |
| Каталог | [hod-log-catalog §4](./26-1209-c2-ldm-hod-log-catalog.md#progprep) |

---

## 14. Разбор блоков + ∪ · 6.6.9.11 ✅ 2026-12-10

| Место | Содержание |
|-------|------------|
| L1 | «Разбор блоков строк агрегации по агенту и по схемам» |
| L2 | блок «в целом» / по схеме `ipgsNm` · RU сетка · Δ к агенту |
| L2 итог | **∪** stamped → вход переноса; только агент / пересечение / только схемы |
| Unique | ≤1 `scheme IS NULL` + ≤1 на `ipgSh` · service + UI + filtered UNIQUE |
| Util | `MonfAggBlocksLog` · unit 7∪6→9 |
| SQL | `docs/development/notes/sql/26-1210-imp-ipg-load-monf-agg-unique/` |
| **.11.1** | ∪∩filter · «вне профиля» · problems без B1s-OK; TRIPLET monf3 stamped=3 ✅ 2026-12-11 |

---

## 15. Полный «Подготовить» + «Ход» · 6.6.9.12 🔶

После закрытия головы B (recognize / блоки / ∪) — проверка **остальных** шагов §3.2 под кнопкой «Подготовить» и доведение «Ход» до каталога §4.1.

| Шаг | Содержание | Статус |
|-----|------------|--------|
| **.12.0** | Инвентарь полного ProgPrep «Ход» monf3 vs §4.1 | ✅ 2026-12-11 · [inventory](./26-1211-c2-ldm-66912-progprep-hod-inventory.md) |
| **.12.1** | B2: stCost на стройках + L2 лог | ☐ ← next |
| **.12.2** | C/D читаемый лог под «Штампы» | ☐ |
| **.12.3** | F сироты / вне профиля на fSh | ☐ |
| **.12.4** | G / H / блоки ROOT / PART — лог | ☐ |
| **.12.5** | Smoke 051 TRIPLET+ALL + скрин | ✅ 2026-12-11 |

**6.6.9.9** (014) и **6.10.6.4** (Compare) — после **.12**.
