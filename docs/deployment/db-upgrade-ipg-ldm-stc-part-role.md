# DB upgrade: роли фильтра сложения `ipgLdMStcPart` (C2 §6.10.9.3.2c)

**Дата:** 2026-12-22  
**Пакет:** `docs/development/notes/sql/26-1222-ipg-ldm-stc-part-role/` (+ `MSSQL2012/`)  
**Задача:** 0081 · стенд C2 `FishEye_prod_noM6`  
**Прод:** применять `MSSQL2012/` после бэкапа. Совместимо с действующим экземпляром: колонки nullable / default 0, старый код читает прежние поля.

## Зачем

Сессия хранит `ALL | TRIPLET | PART:<id>`. Дерево ролей «слагаемое / кроме того» живёт в профиле, не в `iilmStcFilter nvarchar(512)`.

## Порядок на стенде / prod

1. Бэкап (на prod обязателен).
2. `MSSQL2012/00_VERIFY_before.sql`.
3. `MSSQL2012/01_ALTER_ipgLdMStcPart_role.sql`.
4. `MSSQL2012/02_VERIFY_after.sql`.
5. Выкладка JAR с чтением новых колонок.

На prod — только `MSSQL2012/`.

## Откат

`MSSQL2012/03_ROLLBACK.sql` — только вместе с откатом JAR, который читает роли.
