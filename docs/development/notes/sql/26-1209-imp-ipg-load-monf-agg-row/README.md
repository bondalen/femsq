# ags.impIpgLoadMonfAggRow — staging строк cost ∈ AGG (C2 §6.6.9.5c)

**Дата:** 2026-12-09  
**Задача:** 0081  
**Стенд:** `FishEye_prod_noM6`  
**Note:** `docs/development/notes/chats/chat-plan/notes/26-1209-c2-ldm-agg-cost-b.md` §8  
**План:** §6.6.9.5c

## Роль

Промежуточные **строки** Excel из окон `impIpgLoadMonfAgg` (декомпозиция лимита по `stCost`).  
Независимо от `impIpgLoadMonfSh` / `impIpgLoadMonfRow` (стройки ∈ fSh).

| Правило | |
|---------|--|
| Пишет | «Распознать cost» / ProgPrep B1 (Excel ∈ AGG) |
| Читает | UI обзор · B1 / B1s / whitelist |
| FK | `iilmarAgg` → окно; `iilmarMonf` → Monf |
| UNIQUE | `(iilmarMonf, iilmarExcelRow)` |

## Скрипты

| Файл | Контур |
|------|--------|
| `open/01_CREATE_impIpgLoadMonfAggRow.sql` | DEV |
| `MSSQL2012/01_CREATE_impIpgLoadMonfAggRow.sql` | Prod-совместимый (2012) |

## Применение

| Стенд | Дата | Результат |
|-------|------|-----------|
| `FishEye_prod_noM6` | 2026-12-09 | ✅ OBJECT_ID=`2125224063` |

**Код:** DAO/GraphQL — §6.6.9.5d; extract Excel — §6.6.9.5e.
