# ags.impIpgLoadMonfRowRev — хвост «на проверку» после Parse (C2 §6.10)

**Дата:** 2026-12-08  
**Задача:** 0081  
**Стенд:** `FishEye_prod_noM6`  
**Note:** `docs/development/notes/chats/chat-plan/notes/26-1203-c2-ldm-610-operator-ui-accept.md` §4.5  
**План:** §6.10.6.1.2b

## Роль

Отдельная промежуточная таблица аудита после кнопки **«Разобрать»**.

| Таблица | Содержимое |
|--------|------------|
| `ags.impIpgLoadMonfRow` | основная: MASK или пустой код при **lim≠0** (без OBJ; без отсева costIts) |
| `ags.impIpgLoadMonfRowRev` | хвост ∈ fSh: **lim≠0**, код **не** `NNN-NNNNNNN` и **не** пустой (итоги, `T8…`, прочий текст) |

**Не пишем** ни в Row, ни в RowRev: объекты `NNN-NNNNNNN.*`, строки с lim 0/∅, пустые подписи без lim.  
RowRev **не** участвует в «Подготовить» / MERGE — только просмотр оператором.

## Скрипты

| Файл | Контур |
|------|--------|
| `open/01_CREATE_impIpgLoadMonfRowRev.sql` | DEV |
| `MSSQL2012/01_CREATE_impIpgLoadMonfRowRev.sql` | Prod-совместимый |

## Применение

| Стенд | Дата | Результат |
|-------|------|-----------|
| `FishEye_prod_noM6` | 2026-12-08 | ✅ OBJECT_ID=`1485221783` |

**Код (позже, §6.10.6.1.3):** DAO + GraphQL + вкладка UI «На проверку».
