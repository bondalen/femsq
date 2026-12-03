# C2 §6.9.3 — филиалы LdM: колонка Excel + алиасы в зоне агента

**Дата:** 2026-12-03 · **Задача:** 0081 · **План:** [chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md) §6.9.3  
**Опора:** [decomp §7](./26-1130-c2-ldm-decomp-graph.md#7-паспорт-стройка-по-схеме-по-филиалу-агента-) · [ADR 013](../../../../project/decisions/013-utpl-branch-multi-defer.md) · Monf `iilmLimColumn`

**Статус:** ✅ **6.9.3 закрыт** (2026-12-03) — DDL + GraphQL + ProgPrep E + UI + unit + smoke 051 slice

---

## 1. Цель

Снять с оператора правку Excel / засорение `ogNmF` короткими метками Свода (051 «Северо-Запад» и т.п.):

1. Явно указать на сессии Monf **имя колонки** филиала (или оставить пусто = филиалы не читаем).  
2. Резолв метки → `og.ogKey` через **отдельный** справочник алиасов **в зоне агента** плана (`iuplAg` / `ogAg.ogaKey`), UNIQUE `(agKey, alias)`.

---

## 2. Решения

| Вопрос | Решение |
|--------|---------|
| Поле колонки | `impIpgLoadMonf.iilmBranchColumn` nvarchar; NULL/blank → E skip |
| Справочник | `ags.ipgLdMOgAlias` (не `ogNmF`) |
| Зона агента | `ildaAg` = `ogAg.ogaKey` (= `ipgUtPl.iuplAg` сессии) |
| Алиас | `ildaAlias` после **trim**; UNIQUE (`ildaAg`, `ildaAlias`) |
| Цель | `ildaOg` → `og.ogKey` (филиал) |
| Lookup ProgPrep E | **только** этот справочник; fallback в `ogNmF` — **нет** (MVP) |
| Коллизия «Юг» межагентная | не проблема (разные `ildaAg`) |
| Коллизия внутри агента | UNIQUE запрещает; агент различает имена в своём файле |
| Multi lim | вне scope (ADR 013); G dual как сейчас |
| Write `cstAgPnBranch` | не в MVP 6.9.3 (хвост decomp §7); сейчас stamp `iilmrOgKey` |

---

## 3. WBS

| Шаг | Содержание | Статус |
|-----|------------|--------|
| **6.9.3.0** | Контракт (этот note) | ✅ 2026-12-03 |
| **6.9.3.1** | DDL `iilmBranchColumn` | ✅ noM6 |
| **6.9.3.2** | DDL `ipgLdMOgAlias` + UNIQUE | ✅ noM6 |
| **6.9.3.3** | GraphQL Monf field + CRUD алиасов | ✅ |
| **6.9.3.4** | ProgPrep E + parser по `branchColumn` | ✅ только LdM aliases |
| **6.9.3.5** | UI поле колонки на Monf | ✅ |
| **6.9.3.6** | UI справочник алиасов | ✅ |
| **6.9.3.7** | Unit trim / skip | ✅ 3 tests |
| **6.9.3.8** | Smoke 051 slice без правки Excel | ✅ monf=3 · branchColumn=Филиал |

---

## 4. DoD

1. Без `branchColumn` — филиалы не читаются; лимиты без регресса.  
2. С колонкой + алиасами агента — краткие метки резолвятся без Excel/`ogNmF`.  
3. UNIQUE в зоне агента; UI CRUD.  
4. Unit + smoke 051 slice: метки → `iilmrOgKey`.

---

## 5. SQL

- `docs/development/notes/sql/26-1203-imp-ipg-load-monf-branch-column/`  
- `docs/development/notes/sql/26-1203-ipg-ldm-og-alias/`

---

## 6. Smoke 051 (2026-12-03)

| | |
|--|--|
| monf | 3 · utPl=206 · ag=1 · sheet Свод · `branchColumn=Филиал` |
| aliases | 10 строк `smoke-693` (Северо-Запад→496, …) |
| ProgPrep | persisted=253 · **ogStamped=253** · ogUnresolved=0 · problems=[] |
| Excel | без правок |

---

## 7. Changelog

| Дата | |
|------|--|
| 2026-12-03 | Контракт + реализация 6.9.3.1–.8 ✅ |
