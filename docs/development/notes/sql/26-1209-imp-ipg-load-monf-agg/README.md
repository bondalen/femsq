# ags.impIpgLoadMonfAgg — AGG-окна cost под Monf (C2 §6.6.9)

**Дата:** 2026-12-09  
**Задача:** 0081  
**Стенд:** `FishEye_prod_noM6`  
**Note:** `docs/development/notes/chats/chat-plan/notes/26-1209-c2-ldm-agg-cost-b.md`  
**План:** §6.6.9.1

## Роль

Операторские диапазоны строк Excel с **агрегированной** декомпозицией лимита по `stCost` (уровень агента / схемы).  
**Не** путать с `impIpgLoadMonfSh` (fSh — стройки для Parse).

| Правило | |
|---------|--|
| Обязательность | ≥1 окно на Monf перед «Подготовить» (gate в §6.6.9.4) |
| `iilmaScheme` | NULL = общий блок; NOT NULL = привязка к `ipgSh` |
| Строки | `iilmaEnd >= iilmaStart`; минимум одна строка в окне |

## Скрипты

| Файл | Контур |
|------|--------|
| `open/01_CREATE_impIpgLoadMonfAgg.sql` | DEV |
| `MSSQL2012/01_CREATE_impIpgLoadMonfAgg.sql` | Prod-совместимый (2012) |

## Применение

| Стенд | Дата | Результат |
|-------|------|-----------|
| `FishEye_prod_noM6` | 2026-12-09 | ✅ OBJECT_ID=`1805222923` |

**Код:** DAO/GraphQL ✅ §6.6.9.2; UI — §6.6.9.3; gate ProgPrep — §6.6.9.4.
