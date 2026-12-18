# `ags.ra_sign_map` — справочник Excel «Признак» → домен type=5

**Дата:** 2026-12-18  
**Контур:** af_type=5 (свод ОА) · задача **0098** / внешний маппинг признаков  
**Платформы:** dev (корень/`open/`) · прод **MSSQL2012/**

## Назначение

Строки колонки Excel **«Признак»** мапятся в доменный `ags.ra.ra_type` и роль ветки (`RA` / `RC`) **без пересборки JAR**.

| Excel (`rsm_excel`) | Domain (`rsm_domain`) | Kind |
|---------------------|------------------------|------|
| ОА | ОА | RA |
| ОА прочие | ОА, прочие | RA |
| ОА изм | NULL | RC |

При новом написании в своде: добавить строку сюда **и** значение в `ags.ra_sheet_conf.rsc_sign_whitelist` (Stage1).

## Пакет

| Файл | Содержание |
|------|------------|
| `MSSQL2012/01_CREATE_ra_sign_map.sql` | CREATE TABLE (идемпотентно через `OBJECT_ID`) |
| `MSSQL2012/02_SEED_ra_sign_map.sql` | MERGE seed трёх канонических признаков |
| `open/01_CREATE_ra_sign_map.sql` | то же для dev (SQL Server 2016+) |

Liquibase (dev Boot): `code/femsq-backend/femsq-web/src/main/resources/db/changelog/changes/2026-12-18-ra-sign-map.sql`.

## Совместимость с JAR 156

Таблица может появиться на FishEye **до** деплоя FEMSQ с lookup: действующий 156 её не читает. После выкладки кода seed обязателен.
