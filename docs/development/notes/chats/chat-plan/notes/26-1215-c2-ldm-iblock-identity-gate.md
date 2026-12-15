# C2 — I-block: идентификация блока стройки до групповых операций

**Дата:** 2026-12-15  
**План:** [chat-plan-26-1120-c2-d11-ipg-plans](../chat-plan-26-1120-c2-d11-ipg-plans.md)  
**Связь:** [four-baskets §1.3](./26-1211-c2-ldm-progprep-four-baskets.md) · [table-to-db](./26-1202-c2-ldm-table-to-db.md) · [ADR 012](../../../../project/decisions/012-money-agg-axes.md) · [ADR 013](../../../../project/decisions/013-utpl-branch-multi-defer.md) · Hod [catalog](./26-1209-c2-ldm-hod-log-catalog.md)  
**Статус:** design gate · **.13.0.2/.0.3 ✅** (smoke Prep 051 — next)

## 1. Зачем

1. **Имя Excel ≠ идентичность.** Группировки / «пересечения» / Σ по `normalize(name)` до `stcKey`/ROOT запрещены.  
2. As-is **D = «финал идентификации»** смешивает **паспорт** (`ipgPn`) и **блок стройки** (сетка stCost).  
3. Ранний **G′** (Σ lim≠0 по коду+og до classify) — групповая операция над ещё не подтверждённой структурой.  
4. Сверка **только по году** недостаточна: при «identified» по δ_year месяцы остаются хаотичными — «копейки» пришлось бы возвращать позже.

## 2. Два слоя идентификации

| Слой | Код / WBS | Смысл | Без него |
|------|-----------|--------|----------|
| **I-block** | `6.6.9.13.0.2` → `6.6.9.13.0.3` | Блок ROOT готов к group-ops | Нельзя G′ по стройкам / Σ статей |
| **I-passport** | D / корзины 1↔2 | ROOT ↔ `ipgPn` | Нельзя accept-lim / Apply паспорта |

**D закрывает только I-passport.** I-block должен быть **+** раньше (целевой порядок ниже).

## 3. Последовательность I-block (канон)

```
1. Classify
   · строкам ∈ filter|ALL → stcKey (справочник / AGG / синонимы — не имя как ключ)
   · корень стройки ROOT + границы [Start, End]
   · ∉ filter → COST_FILTERED / корзина 4; в инварианты блока не входят

2. Агрегация внутри блока («копейки» один раз)
   · ось C (НАГ / дерево stCost → ROOT) на *проверяемых* рёбрах
   · ось T (год ≟ Σ M01…M12) на *проверяемых* узлах
   · Q/A → fix + лог; A-hard → блок не identified; S → не выдумывать части

3. I-block = +  ⇒  групповые операции (G′ и др.)  ⇒  затем D / ipgPn
```

После шага 2 к арифметике **Excel-блока** не возвращаемся.  
SE/accept-lim после D — только подтяжка к авторитету **`ipgPn`**, не повторный разбор δ Excel.

## 4. Проверяемые рёбра (filter и «в том числе»)

Фильтр часто даёт **неполное** разбиение родителя.

| Статус ребра / узла | Когда | Следствие для I-block |
|---------------------|--------|------------------------|
| **checkable** | в filter\|ALL ∩ блок есть **полный комплект** детей-разбиения по канону stCost | обязателен parent ≟ Σ(дети); δ → Q/A/A-hard |
| **N/A (skip-filter)** | комплект детей неполный из‑за фильтра | **не** ошибка; «Ход»: пропуск; не A-hard |
| **inclusive («в т.ч.»)** | узел не partition родителя | не требовать parent = Σ(видимых) |

**Σ к ROOT:**

- mode **ALL** (или filter закрывает partition ROOT) → δ(ROOT, Σ частей) обязателен;  
- **редкий CUSTOM** → не требовать ROOT ≟ Σ(filter); проверять только **замкнутые** поддеревья; ROOT↔filter — warning/инфо, не gate.

Канон «какие дети обязательны» — в **справочнике stCost**, не в тексте Excel. Нет признака inclusive → лучше лишний N/A, чем ложный A-hard. Эвристики по имени **запрещены**.

## 5. G′ после I-block

| Вариант | Ключ | Когда |
|---------|------|--------|
| **2a (первый)** | ROOT: `code` + ≥2 `og` | только identified ROOT |
| **2b (позже)** | `(code, stcKey)` + ≥2 `og` | только identified + общий stcKey |

Доноры в «Ходе» = **excel-строки с lim≠0, не носитель** (`merged_into`) — не «статьи» и не пересечение имён.  
Пересечение «общие» — только по **`stcKey`**, и только после фазы метрик (пост-I-block).

Повторный Prep на уже слитом staging: groups=0 при `mergedInto>0` — ожидаемо («уже слито»); полный прогон G′ — после **Разобрать**.

## 6. Целевой vs as-is конвейер

| | As-is (.13.0.1) | После .13.0.3 |
|--|----------------|----------------|
| Порядок | E→G′→D→H→blocks→PART | E→**blocks→PART→I-block(C+T)→G′(2a)**→D→propagate→H |
| filter/bounds | binder ждал ipgPn | **без** ipgPn; filter-mark до I-block/G′ |
| G′ | любой non-COST lim≠0 | только **identified** корень (`PENDING`\|`ROOT`) |
| H | ось T на ROOT@ipgPn | Excel-δ в I-block; H после D — добивка / idempotent |
| Роль до D | — | Parse→B/E: стройка = **PENDING**; `ROOT` ставит только D. `isBlockRoot` = PENDING\|ROOT |

## 7. WBS (план C2)

| Узел | Содержание | Статус |
|------|------------|--------|
| **6.6.9.13.0.2** | Design+impl: classify/bounds/filter mark без ipgPn; контракт checkable/N/A/inclusive | ✅ 2026-12-15 |
| **6.6.9.13.0.3** | I-block gate C+T; G′ eligibility 2a (затем опц. 2b); util блока | ✅ 2026-12-15 |
| **6.10.6.13** | «Ход» G′: семантика слитых строк; «уже слито»; без name-Venn | 🔶 фаза 0 |
| Метрики ∩ по stc | L3 Ф1/Ф2/общие/∪ только `stcKey` | ☐ после .0.3 |
| Docs sync | table-to-db · four-baskets · ADR 012 LdM · catalog · 013 | 🔶 с этим note |

## 8. История

| Дата | Что |
|------|-----|
| 2026-12-15 | **fix smoke**: `isBlockRoot` = PENDING\|ROOT (до D роль ещё PENDING → иначе bounds/I-block/G′=0) |
| 2026-12-15 | **.13.0.3 ✅**: `MonfBlockIdentityGate` C+T; G′ 2a; порядок blocks→PART→I-block→G′→D |
| 2026-12-15 | **.13.0.2 ✅**: `MonfBlockClassify` / AggEdge; bounds+PART до D; propagate ipg; WBS `.0a→.0.1` |
| 2026-12-15 | Gate: I-block vs I-passport; 1→2(C+T)→3; checkable/N/A/inclusive; G′ post-identity; фаза 0 L3 |
