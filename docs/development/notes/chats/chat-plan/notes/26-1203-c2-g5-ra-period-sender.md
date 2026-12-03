# C2 §7 — P2 2.1.0 / G5: периоды RA и отправители

**Дата:** 2026-12-03 · **Задача:** 0081 · **План:** [chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md) §7  
**Опора:** C1 registry G5 · Access `yyyy>ra_period*`, `…>sender`, `yyyy_ra_period_f*` · `ags.ra_period` · вопрос **В5**  
**Принцип migrate:** как [§2.3](./26-1120-c2-migrate-1-1.md) / [G3 §4.1](./26-1127-c2-o2-g3-utpl-access-41.md) — Access = сценарии/семантика, не UX-шаблон

**Статус:** ✅ **7.0–7.6** (2026-12-03) — MVP G5 / P2 2.1.0 закрыт; хвост `yyyy_ra_period_f` → C3

---

## 1. Цель

Подготовка к факту RA (тип 5 / C3): оператор ведёт в FEMSQ **периоды отчётности** и видит **отправителей периода**, не уходя в Access.

Сейчас в FEMSQ — только read-lookup (`RaPeriodLookup` key+p) для reconcile/карточки RA. CRUD периодов и список отправителей — нет.

---

## 2. Решения (MVP) — В5 ✅

| Вопрос | Решение |
|--------|---------|
| Объём D1.1 | **MVP справочников** 2.1.0; полный UI `yyyy_ra_period_f` (дерево RA/RC/сумм) → **C3** |
| Период | CRUD `ags.ra_period`: `y` (FK `yyyy.yKey`), `m` (FK `mmmm.mKey`), `p`; **`rap_datePeriod` = computed** `ags.fnRaPeriodDate(key)` (1-я → 15-е, иначе EOM) — в write не передаём |
| Подпись lookup | как Access `ra_period_choice`: `yyyy.yyyy & ", " & mmmm.mCs & ", " & p` (+ поля порознь) |
| UNIQUE (y,m,p) | в БД **нет** (только PK `key`); при create/update — **мягкая проверка** дубля → warn/block (выбор в 7.2: default **block** дубля) |
| Delete | отказ, если есть строки `ags.ra` с этим `ra_period` (FK `FK_ra_ra_period`); то же при ссылках из `ra_change`, если есть |
| **Отправители** | **не** отдельная таблица. Access `ra_period_sender` = `DISTINCT (ra_period, ra_org_sender)` из `ra ∪ ra_change`. FEMSQ: query «отправители периода» → `ogKey` + имя; фильтр списка RA по отправителю — **C3** (как FilterOn в Access) |
| Выбор og при создании RA | уже частично на карточке cst/ra; расширение UX отправителей в §7.4 = список + переход/подсказка, **не** CRUD «завести отправителя» без RA |
| GraphQL | единственный транспорт |
| Стенд | `FishEye_prod_noM6` |
| Non-goals | загрузка/сверка ОА типа 5; Au/`ra_change_au`; FilterOn-навигация RA/RC; выкладка на прод |

---

## 3. Access inventory (§7.1)

### 3.1 UI (иерархия)

```text
yyyy / yyyyM (контекст года)
 └─ yyyy>ra_period          список периодов (bound ags_ra_period); Current → filter карточки
     └─ yyyy_ra_period_f    карточка периода + вложенные RA/RC/суммы  ← C3, не MVP
          ├─ yyyy>ra_period>sender     список отправителей периода (query)
          ├─ yyyy>ra_period_f>ra_f / rac_t / summ_*   карточки отчётов
          └─ yyyy>ra_period>ra+rac_lt_rslt            фильтр по sender+period
```

VBA модулей мало: почти везде **bound + `Form_Current` FilterOn**. Переносить семантику таблиц/запросов, не Filter-цепочки.

### 3.2 Запросы

| Query | Суть |
|-------|------|
| `ra_period_choice` | lookup: `key`, `yyyy & ", " & mCs & ", " & p` |
| `ra_period_sender` | `SELECT ra_period, ra_org_sender FROM ra UNION … FROM ra_change` |

### 3.3 VBA (экспорт)

| Форма | Поведение |
|-------|-----------|
| `Form_yyyy>ra_period` | Current → filter `yyyy_ra_period_f` по `key` |
| `Form_yyyy>ra_period>sender` | Current → filter списков RA/RC по `ra_org_sender` (+ period) |
| `Form_yyyy_ra_period_f` | Current → filter rslt по sender+period с sibling sender |

### 3.4 Канон хранения (noM6)

| Объект | Поля / FK | Роль |
|--------|-----------|------|
| `ags.ra_period` | `key`, `y`→`yyyy`, `m`→`mmmm`, `p`; `rap_datePeriod` computed | период отчётности |
| `ags.ra` | `ra_period`, `ra_org_sender`→`og` | факт; порождает «отправителя» |
| `ags.ra_change` | `ra_period`, `ra_org_sender` | то же для изменений |

Образец данных: ключи 224–233 · `y=28` (год из `yyyy`) · `m=8…12` · `p` ∈ {`1-я половина`,`2-я половина`} · `rap_datePeriod` 15/конец месяца.

### 3.5 Матрица migrate

| Возможность Access | Решение | FEMSQ (§7.2–7.4) |
|--------------------|---------|------------------|
| Список/CRUD периодов | **P** | GraphQL + UI список/форма |
| Подпись choice | **P** | enriched lookup |
| Список sender периода | **U** | read-query distinct og; без FilterOn sibling |
| Карточка периода + RA/RC/summ | **X** → C3 | не D1.1 |
| Filter Current на RA lists | **X** → C3 | навигация факта |
| Отдельный справочник sender | **X** | не существует в БД |

---

## 4. Схема `ags.ra_period`

| Колонка | Тип | Смысл |
|---------|-----|--------|
| `key` | int PK | ссылка `ra.ra_period` |
| `y` | int FK→`yyyy` | год (суррогат `yKey`, не календарный int) |
| `m` | int FK→`mmmm` | месяц (`mKey`) |
| `p` | nvarchar | подпись («1-я половина» …) |
| `rap_datePeriod` | date **computed** | `ags.fnRaPeriodDate([key])` — read-only |

Индексы: только `PK_ra_period`. FK входящий: `ra.ra_period` → `ra_period.key`.

---

## 5. WBS

| Шаг | Содержание | Статус |
|-----|------------|--------|
| **7.0** | Контракт / DoD / non-goals + закрытие **В5** | ✅ 2026-12-03 |
| **7.1** | Access inventory+VBA+migrate | ✅ 2026-12-03 (экспорт C1; live-скрин не обязателен) |
| **7.2** | GraphQL + service CRUD `ra_period` (+ enriched lookup) | ✅ 2026-12-03 |
| **7.3** | UI список/форма периодов | ✅ 2026-12-03 |
| **7.4** | Query/UI отправителей периода (distinct og; без CRUD таблицы) | ✅ 2026-12-03 |
| **7.5** | Unit + smoke noM6 | ✅ 2026-12-03 |
| **7.6** | Фиксация note + журнал + `business-processes` 2.1.0 | ✅ 2026-12-03 |

---

## 5.1 GraphQL API (§7.2)

| Операция | Имя |
|----------|-----|
| list / get | `raPeriods`, `raPeriod(id)` |
| lookup (enriched) | `raPeriodLookups` — поля `label`, `yyyy`, `mCs`, … |
| years / months | `raPeriodYearLookups`, `raPeriodMonthLookups` |
| CRUD | `createRaPeriod` / `updateRaPeriod` / `deleteRaPeriod` |

Правила: пустой `p` → отказ; дубль `(y,m,p)` → отказ; delete при `ra`/`ra_change` → отказ с счётчиками; **write только y/m/p** (дата computed). FE: `src/api/ra-period-api.ts`.

### UI (§7.3)

- Экран **Ревизии → Периоды RA** (`activeView: ra-periods`)
- `RaPeriodsView` + store `ra-periods`: FemsqTable + диалог y/m/p (дата в таблице read-only)
- Навигация: меню «Ревизии» (Ход / Периоды RA)

### Отправители (§7.4)

- GraphQL `raPeriodSenders(periodKey)` → `RaPeriodSender` (`ogKey`, `ogNm`, `raCount`, `rcCount`)
- DAO: `UNION ALL` `ags.ra` ∪ `ags.ra_change` → `GROUP BY ra_org_sender` + `LEFT JOIN og`
- UI: правая панель на `RaPeriodsView` (клик по строке периода); read-only, без CRUD «отправителя»
- FE: `listRaPeriodSenders` · store `selectPeriod` / `senders`

### Unit + smoke (§7.5)

- Unit: `DefaultRaPeriodServiceTest` (requireP / duplicate / delete-block / senders / update-missing)
- Smoke: `RaPeriodSmokeMain` на noM6 — **PASS**  
  - list+label · senders(125)=22 · delete-block key=230 (ra=32,rc=1) · create/update/dup-block/cleanup `SMOKE-7.5`
- Находка smoke: `rap_datePeriod` computed → DAO/GQL/UI write без даты; восстановлены ключи 231–233 после ошибочного delete в черновом smoke

---

## 6. DoD (§7 целиком)

1. ✅ На noM6 создан/изменён период → enriched lookup (smoke §7.5).  
2. ✅ Для периода виден список отправителей (distinct `ra_org_sender` / `og`).  
3. ✅ Delete с FK на `ra` — безопасный отказ.  
4. ✅ **В5**; полный экран периода с RA — хвост C3.  
5. ✅ `business-processes.md` P2 2.1.0 = MVP DEV (v0.1.2).

---

## 7. Связанное

- План §7 ✅ · roadmap R1 C2 next **§8** (закрытие D1.1)  
- `docs/project/business-processes.md` P2 2.1.0 ✅  
- C3 / 0082 — потребление периодов + UI RA/RC (`yyyy_ra_period_f`)  

