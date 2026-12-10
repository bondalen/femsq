# C2 §6.10.6 — каталог лога «Ход» (Monf / LdM)

**Дата:** 2026-12-09 · **Задача:** 0081 · **План:** [chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md) §6.10.6  
**Статус:** 🔶 канон лога · Parse ✅ · Подготовить 🔶 (разбор блоков+∪ ✅ 6.6.9.11) · Проверить|Применить ✅ 6.10.6.3 · Сравнить ☐

**Роль документа:** единый **канон** иерархии HTML-лога панели «Ход» для пяти кнопок пайплайна Monf.  
**Не** дублировать: WBS/журнал accept ([610](./26-1203-c2-ldm-610-operator-ui-accept.md)), алгоритм Excel→БД ([table-to-db](./26-1202-c2-ldm-table-to-db.md)), сессию/API ([o6-ldm-monf](./26-1127-c2-o6-ldm-monf.md)).

**Опора реализации:** `ImpIpgMonfStageLog` (L0×4) · `ImpIpgLoadLogContext` (`<details>`/`<summary>`, `lvl-*`, open-by-default) · CSS `audit-log.css` · поле `iilmResults`.

---

## 0. Карта документов

| Документ | Что хранит |
|----------|------------|
| **Этот каталог** | Контракт ([§2](#contract)) · Parse ([§3](#parse)) · Подготовить ([§4](#progprep)) · Apply ([§5](#apply)) · Compare ([§6](#compare)) |
| [table-to-db](./26-1202-c2-ldm-table-to-db.md) | Pipeline Prep → ProgPrep → Write · ссылка сюда (§1.1) |
| [610 accept](./26-1203-c2-ldm-610-operator-ui-accept.md) | WBS 6.10 · DoD · рамка/отсев Parse · журнал UX · снимки |
| [o6-ldm-monf](./26-1127-c2-o6-ldm-monf.md) | Сессия Monf · GraphQL · overview §6.8 |
| [ipg-load-log-contract](./26-1126-c2-ipg-load-log-contract.md) | Эталон spans годовой ИП (не копировать 1:1; Monf = replace L0) |

---

## 1. Назначение и non-goals

### 1.1 Назначение

1. Зафиксировать, **как** оператор читает «Ход»: 4 сегмента L0 ↔ 5 кнопок тулбара.  
2. Дать **целевое дерево** L1…Ln для каждой кнопки до реализации (инвентарь → to-be → impl).  
3. Связать spans с фазами [table-to-db](./26-1202-c2-ldm-table-to-db.md) §3.x.

### 1.2 Non-goals (весь 6.10.6)

- Менять семантику **6.10.5.3** (preserve / annotate / skip предшествующих L0).  
- Новый UI-виджет лога (только HTML spans + текущий CSS).  
- Полный dump Excel / все skipped без top-N.  
- Sample-grid / полная таблица строк **внутри** HTML «Ход» (таблицы — вкладки «Промежуточная» / «На проверку»).  
- Автопоиск окон АД/ИД/ПИР по бланку (окна задаёт оператор).  
- SSE/WebSocket live-stream.  
- Отдельный persist на каждый L1 финального дерева (кроме heartbeat progress на Parse).

---

<a id="contract"></a>
## 2. Контракт иерархии (6.10.6.0)

Зафиксировано 2026-12-08 · перенесено из 610 §4.1.

### 2.1 Решения

| # | Решение | Деталь |
|---|---------|--------|
| 1 | **L0 = ровно 4 сегмента** | `1. Разбор` · `2. Подготовка` · `3. Проверка` / `3. Запись` · `4. Сверка`. Replace — **6.10.5.3**. |
| 2 | **L1+ = пункты алгоритма** | Внутри активного L0 — дерево span-ов: шаг = summary, факты = leaf. Глубина обычно **L1–L2**; L3+ — только если иначе нечитаемо. |
| 3 | **Summary vs body** | Summary: краткий заголовок (+ счётчик в одну строку). Body: параметры, пути, списки, «не обновлялся». Не дублировать body в summary. |
| 4 | **Open / collapse** | L0 активного и предшествующих (с пометкой) — раскрыт; заглушки — раскрыты с подсказкой. **L1+ свёрнуты**; WARN/ERROR внутри → span открыт (`containsWarningOrError`). |
| 5 | **Кнопка 3 = один L0** | «Проверить» и «Применить» → сегмент **3**; dry → title «Проверка», write → «Запись». Различие dry/write — в L1 body, не второй L0. |
| 6 | **Итог этапа** | Closing L0 (`*_END`) — одна фраза + ключевые числа. Детали — в L1+. |
| 7 | **Эталон** | monf **2** (014); 051/060 — регрессия **6.10.7–.8**. |
| 8 | **Транспорт** | GraphQL; HTML в `iilmResults` через log context (не новый renderer). |

### 2.2 Пять кнопок ↔ четыре L0

| UI (тулбар) | L0 | Stage / mutation | Алгоритм (table-to-db) |
|-------------|-----|------------------|-------------------------|
| **Разобрать** | `1. Разбор` | PARSE · `parseImpIpgLoadMonf` | Prep → чтение Excel ∈ fSh → staging Row/RowRev |
| **Подготовить** | `2. Подготовка` | PROGPREP · `progPrepImpIpgLoadMonf` | §3.2 ProgPrep A–H + PART |
| **Проверить** | `3. Проверка` | APPLY dry · `applyImpIpgLoadMonf(dryRun=true)` | §3.2 Write (отбор без persist домена) |
| **Применить** | `3. Запись` | APPLY write · `applyImpIpgLoadMonf(dryRun=false)` | set-based MERGE @212 + PART |
| **Сравнить** | `4. Сверка` | COMPARE · `compareImpIpgLoadMonf` | §6.7 compare / G-ip |

### 2.3 Роли уровней (оператор)

| Уровень | Вопрос | Пример |
|---------|--------|--------|
| L0 | Какой этап? Чем кончился? | `1. Разбор · ГИнф · разобрано 636` |
| L1 | Какой шаг алгоритма? | `Окна схем` · `Штампы B→D` · `Отбор @212` |
| L2 | Сводка внутри шага | `B stcKey` · окно АД · axis T |
| leaf | Факт | path, hits=, top-N problems |

<a id="heartbeat"></a>
### 2.4 Heartbeat / dots

| Правило | Деталь |
|---------|--------|
| Где | Parse (обязательно на полном объёме); другие кнопки — по мере нужды (ProgPrep ~минуты — кандидат). |
| Как | `upsertProgress` / `PARSE_PROGRESS` → leaf «идёт · …» + CSS `.femsq-log-dots` **только** в progress-leaf; strip на финальном persist. |
| UI | Пока mutation в полёте — poll `iilmResults` / `logHtml`. |
| Не | SSE; dots в summary L1/L0; оставление dots после завершения. |

---

<a id="parse"></a>
## 3. Кнопка «Разобрать» (L0=1) ✅

**WBS:** 6.10.6.1 · **Сервис:** `ImpIpgLoadMonfParseService`  
**Рамка / отсев / accept измерений:** [610](./26-1203-c2-ldm-610-operator-ui-accept.md) §4.4–4.6 · сводка 1.4.6.

### 3.1 Целевое дерево

```
L0 open     1. Разбор · {iilmNm}                          scope LOAD / MONF_START
  L1 closed  Файл                                         scope FILE
    leaf       путь <code>…</code>
    leaf       найден · size/mtime (опц.)
    closing    Файл найден | Файл недоступен
  L1 closed  Параметры Monf                               PARSE (params)
    leaf       sheet · limColumn · quarter|12m · SumFirst · branchColumn
  L1 closed  Окна схем                                    (gate; открыт на время разбора)
    leaf       N окон · ipgsNm/start–end (кратко)
    — или ERROR: окон нет → выход без staging
    L2 closed  Окно №n · {ipgsNm} · start–end             имя из поля Схема (ipgsNm)
      L3 closed  Чтение / разбор
        leaf       идёт · … + `.femsq-log-dots`            только leaf; strip на persist
        closing    Чтение OK · main/rev/obj/zeroLim
      closing    Окно … · Row= · RowRev=
    L2 closed  Запись staging
      leaf       ход + dots (на время записи)
      leaf       Staging: Row= · RowRev= · t=
    leaf       лист «…» · код/lim col · итог ∈ fSh
    closing    Окна схем OK
  closing    Разбор завершён · staging R · проверка V · t=  MONF_END
```

### 3.2 Правила лога

| # | Правило |
|---|---------|
| 1 | Summary L1 «Файл» = **«Файл»**; path только в body. |
| 2 | «Параметры Monf» — до чтения листа. |
| 3 | «Окна схем» — gate; 0 окон → ERROR, staging не трогать. |
| 4 | Каждое fSh — L2; «Чтение / разбор» — L3 внутри окна. |
| 5 | Нет sample-table в HTML; гриды — вкладки. |
| 6 | Один closing этапа — на L0. |
| 7 | Коды `FILE_*` / `PARSE_*` / `MONF_*`; прогресс — upsert + dots. |

### 3.3 Граница с «Подготовить»

Штампы ipgPn / dual / оси T / PART / costIts — **не** в «Разобрать». Persist ∈ fSh → Parse; ProgPrep сужается к staging.

---

<a id="progprep"></a>
## 4. Кнопка «Подготовить» (L0=2) 🔶

**WBS:** 6.10.6.2 каркас L1 ✅ · эволюция **B** → [agg-cost-b](./26-1209-c2-ldm-agg-cost-b.md) · **6.6.9.4–.10** Gate+B0…B2 + лог ✅  
**Сервис:** `ImpIpgLoadMonfProgPrepService` · **Алгоритм:** [table-to-db §3.2](./26-1202-c2-ldm-table-to-db.md#32-подпроцесс-программная-подготовка-таблицы-импорта-)

### 4.1 Целевое дерево

```
L0 open     2. Подготовка · {iilmNm}
  L1 closed  Gate / исходные
    leaf       fSh диапазонов: N                     (ERROR, если N=0)
    leaf       AGG окон: M                           (ERROR, если M=0 — **6.6.9.4 ✅**)
    leaf       filter= ALL|TRIPLET|CUSTOM            (iilmStcFilter)
    leaf       Cost-пул: … имён · … ключей           ← справочник; не штамп
    leaf       A: staging с «Разобрать» · rows=…
    closing    Gate OK · rows= · fSh= · AGG=
  L1 closed  Разбор блоков строк агрегации по агенту и по схемам
    leaf       фильтр · блоков=M · (reuse|чтение Excel)
    L2 closed  Разбор блока … в целом по агенту      iilmaScheme NULL; rA–B; пункты; сетка RU
    L2 closed  Разбор блока … по схеме «АД»          ipgsNm; Δ к агенту (нет N / только здесь M)
    L2 closed  Итог объединения блоков               ∪ пунктов для разбора строк; только агент/пересечение/только схемы
    closing    Разбор блоков · ∪= · замечаний=
  L1 closed  Штампы B→D
    L2 closed  Перенос на стройки (whitelist ∪)      Row COST= · nameMap
    L2 closed  C cstAgPn по коду
    L2 closed  D ipgPn (ROOT)
  L1 closed  E Филиал → og
  L1 closed  F Orphans / нераспознанное              в т.ч. вне AGG∩filter
  L1 closed  G Двоящуры
  L1 closed  H Ось T
  L1 closed  Блоки ROOT
  L1 closed  PART / stcFilter
  L1 closed  Проблемы · N                            (только если N>0; WARN → open)
  closing    Подготовка завершена · строек · ipgPn · сумм±
```

**Краткий L0=2 после «Распознать cost»** (без C…H; тот же L1 разбора блоков + ∪; без переноса/C–H):

```
L0 open     2. Подготовка · {iilmNm}
  L1 closed  Разбор блоков строк агрегации …
    L2 … по агенту / по схемам
    L2 Итог объединения · ∪=
  L1 closed  Проблемы · N                            (если есть)
  closing    Распознавание · ∪= · полный ProgPrep — «Подготовить»
```

**Правила блоков AGG (unique):** на Monf ≤1 окно «в целом» (`scheme IS NULL`) и ≤1 окно на каждый `ipgSh`.

**∪ пунктов:** уникальные stamped `stcKey` по всем блокам → вход переноса на стройки. Пункты «нет в схеме из агента» остаются в ∪.

**As-is:** дерево разбора блоков + ∪ + unique окон — **6.6.9.11** (2026-12-10). Канон: [agg-cost-b](./26-1209-c2-ldm-agg-cost-b.md).

**Gate vs B:** Cost-пул на Gate = словарь. Идентификация строк → только ∈ AGG ∩ filter.

### 4.2 Правила

| # | Правило |
|---|---------|
| 1 | Excel **не** читать; только staging после «Разобрать». |
| 2 | fSh и **AGG** обязательны (≥1); auto-окна запрещены; **≤1** блок на схему / на «в целом». |
| 3 | `iilmStcFilter` приоритетнее содержимого AGG; вне AGG∩filter — нераспознанное. |
| 4 | L1 разбор блоков (агент/схемы + ∪) · затем Штампы (перенос/C/D); E…H / PART. |
| 5 | L1+ свёрнуты; WARN/ERROR открывает span; summary без простыни ключей (top-N имён). |
| 6 | Пилот структуры — **051**; эталон monf **2** для прочего каркаса. |

### 4.3 Статус / хвост

Каркас L1/L2 ✅ · разбор блоков+∪ ✅ **6.6.9.11** · Apply L0=3 ✅ **6.10.6.3** (2026-12-10).  
Хвосты: суффиксы 014 (**6.6.9.9**) · Compare (§6) · регрессии 6.10.7–.8.

---

<a id="apply"></a>
## 5. Кнопка «Проверить | Применить» (L0=3) ✅

**WBS:** 6.10.6.3 ✅ 2026-12-10 · **Сервис:** `ImpIpgLoadMonfApplyService` · scopes `MERGE` · коды `MERGE_*` / `MONF_END`

### 5.1 As-is → to-be

До: один плоский L1 «Отбор/Запись строк».  
С **6.10.6.3**: L1 Режим · Отбор @212 · К записи|Запись @212 · PART · Проблемы; dry персистит этап 3; L0 1–2 с «не обновлялся».

### 5.2 Целевое дерево

```
L0 open     3. Проверка · {iilmNm}     |  3. Запись · {iilmNm}
  L1 closed  Режим
    leaf       dryRun=true|false · utPl= · staging N
  L1 closed  Отбор @212                         MonfStagingWriteSelector
    leaf       кандидаты · к записи · блок · dualSkip · mergedSkip
    L2 closed  Блок / пропуск · top-N            (если есть)
  L1 closed  Запись @212                        (dry: «к записи»; write: applyTotalMonths212)
    leaf       applied · errors
    L2 closed  Ошибки строк · top-N              MERGE_ROW_ERR (если есть)
  L1 closed  PART
    leaf       select: candidates/writers/blocked/dup
    leaf       PART applied=
    L2 closed  Ошибки PART · top-N               (если есть)
  L1 closed  Проблемы · N                       (агрегат; только N>0; WARN → open)
  closing    Проверка: к записи A из C  |  Записано A из C · ошибок E
```

### 5.3 Правила (черновик)

| # | Правило |
|---|---------|
| 1 | Один L0 для обеих кнопок; dry/write — title + L1 «Режим» + формулировки closing. |
| 2 | L1 «Отбор» / «Запись @212» / «PART» — шаги алгоритма Write; не плоский dump selector. |
| 3 | Полные таблицы строк — **не** в «Ход»; top-N + счётчики. |
| 4 | Dry **персистит** журнал этапа 3 (как сейчас после 6.10.5.3); домен UtPlP не пишет. |
| 5 | Предшествующие L0 1–2 сохраняются с «не обновлялся»; L0 4 — заглушка до «Сравнить». |
| 6 | Heartbeat — опционально при долгом write; не обязателен в 6.10.6.3, если wall мал. |

### 5.4 DoD 6.10.6.3 (ориентир)

1. Дерево ≈ §5.2 после «Проверить» и после «Применить» на monf 2.  
2. Числа L0 согласованы с GraphQL result (applied / candidates / PART).  
3. L0 1–2 не стёрты.  
4. Unit/smoke без смены селектора MERGE.

---

<a id="compare"></a>
## 6. Кнопка «Сравнить» (L0=4) ☐

**WBS:** 6.10.6.4 · **Сервис:** `ImpIpgLoadMonfCompareService` · scopes `COMPARE` · коды `COMPARE_*`

### 6.1 As-is (инвентарь краткий)

Один L1 «Сверка сумм с годовым планом»; leaf со счётчиками T/Ex/G-ip; HTML-таблица всех строк сравнения в body (шум при раскрытии).

### 6.2 Целевое дерево (черновик to-be)

```
L0 open     4. Сверка · {iilmNm}
  L1 closed  Контур
    leaf       utPl · staging/writers N · фильтр PART (если есть)
  L1 closed  Ось T
    leaf       OK= · δ= · (кратко)
    L2 closed  Расхождения T · top-N             (если δ>0)
  L1 closed  Excel ↔ UtPl (Ex)
    leaf       OK= · δ=
    L2 closed  Расхождения Ex · top-N
  L1 closed  G-ip
    leaf       OK= · δ= · смысл (ΣM≟Sm)
    L2 closed  Расхождения G-ip · top-N
  L1 closed  PART / ось C                        (если профиль PART активен)
    leaf       сводка PART/C
  closing    Сверка · T a/b · Ex c/d · G-ip e/f
```

### 6.3 Правила (черновик)

| # | Правило |
|---|---------|
| 1 | **Нет** полной HTML-таблицы всех строк в «Ход»; top-N + счётчики; детальный грид — позже/вкладка при нужде. |
| 2 | L1 = ось/проверка (T, Ex, G-ip, PART), не один плоский span. |
| 3 | WARN на L1 с δ>0 → span открыт. |
| 4 | L0 1–3 сохраняются с пометкой при повторном Compare. |

### 6.4 DoD 6.10.6.4 (ориентир)

1. Дерево ≈ §6.2 на monf 2 после полного 1→3.  
2. Счётчики = результат compare mutation.  
3. Body без «простыни» на сотни строк.

---

## 7. Сквозной прогон и аудит

| Шаг | Содержание | Статус |
|-----|------------|--------|
| 6.10.6.5 | Сквозной 1→4 на monf 2 + фиксация канона | ☐ |
| 6.10.7 | Регрессия 051 + «Ход» | ☐ |
| 6.10.8 | Регрессия 060 + «Ход» | ☐ |
| 6.10.9 | Аудит «Ход» + хвосты (вширь при нужде) | ☐ |

Порядок доработки кнопки: **инвентарь as-is → правка to-be в этом каталоге → impl spans → accept monf 2**.

---

## 8. История

| Дата | Что |
|------|-----|
| 2026-12-10 | §5: **6.10.6.3 ✅** L1 Режим/Отбор/К записи|Запись/PART; dry monf3 |
| 2026-12-10 | §4: as-is B0…B2 + краткий recognize в «Ход» (**6.6.9.10**); дерево recognize |
| 2026-12-09 | §4: B → B0…B2 (AGG ∩ filter); ссылка [agg-cost-b](./26-1209-c2-ldm-agg-cost-b.md); Подготовить 🔶 |
| 2026-12-09 | §4.1 Gate: leaf fSh / Cost-пул / A; Cost-пул = справочник, штамп = B |
| 2026-12-09 | Каталог создан: контракт + Parse ✅ + Подготовить + черновики Apply/Compare |
| 2026-12-08 | Источник: контракт 6.10.6.0 · деревья Parse 1.2–1.4 · (в 610) |
| 2026-12-09 | Источник: дерево Подготовки 6.10.6.2 · (в 610 §4.7) |
