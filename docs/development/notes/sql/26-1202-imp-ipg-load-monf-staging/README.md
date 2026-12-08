# ags.impIpgLoadMonfSh / MonfRow — staging LdM (C2 §6.6.3)

**Дата:** 2026-12-02  
**Задача:** 0081  
**Стенд:** `FishEye_prod_noM6`  
**Note:** `docs/development/notes/chats/chat-plan/notes/26-1202-c2-ldm-table-to-db.md` §DDL  
**План:** §6.6.3

## Таблицы

| Таблица | Роль |
|--------|------|
| `ags.impIpgLoadMonfSh` | диапазон схемы (АД/ИД/…): monf + `ipgSh` + start/end row |
| `ags.impIpgLoadMonfRow` | строка импорта ∈ fSh; stamps ProgPrep A–H; суммы @212 MVP |
| `ags.impIpgLoadMonfRowRev` | хвост Parse «на проверку» (отдельный пакет `26-1208-imp-ipg-load-monf-row-rev`) |

## Скрипты

| Файл | Контур |
|------|--------|
| `open/01_CREATE_impIpgLoadMonfSh.sql` | DEV |
| `open/02_CREATE_impIpgLoadMonfRow.sql` | DEV |
| `MSSQL2012/01_CREATE_impIpgLoadMonfSh.sql` | Prod-совместимый |
| `MSSQL2012/02_CREATE_impIpgLoadMonfRow.sql` | Prod-совместимый |

Идемпотентно. На прод — только `MSSQL2012/` при выкладке.

## Применение

| Стенд | Дата | Результат |
|-------|------|-----------|
| `FishEye_prod_noM6` | 2026-12-02 | ✅ `impIpgLoadMonfSh` OBJECT_ID=`525218363`; `impIpgLoadMonfRow`=`637218762`; smoke insert/delete OK |

**Код:** `JdbcImpIpgLoadMonfShDao` / `JdbcImpIpgLoadMonfRowDao` · `ImpIpgLoadMonfStagingService` · `ImpIpgLoadMonfStagingGraphqlController`.
