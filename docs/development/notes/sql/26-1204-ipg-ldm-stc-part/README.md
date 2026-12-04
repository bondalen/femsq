# SQL: `ipgLdMStcPart` / `ipgLdMStcPartP` — справочник PART (§6.13.3)

**Дата:** 2026-12-04 · **План:** C2 §6.13.3  
**БД:** `ags` · noM6 / prod (MSSQL2012)

| Таблица | Роль |
|--------|------|
| `ipgLdMStcPart` | Именованный профиль фильтра PART (выше файла Monf) |
| `ipgLdMStcPartP` | Состав `stcKey` профиля |

На Monf по-прежнему `iilmStcFilter` (`ALL`/`TRIPLET`/`CUSTOM:…`); выбор профиля в UI сериализует ключи в `CUSTOM:`.
