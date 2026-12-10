# Unique AGG-окон Monf: ≤1 «в целом» + ≤1 на схему

**Дата:** 2026-12-10 · **C2 §6.6.9.11** · таблица `ags.impIpgLoadMonfAgg`

| Индекс | Смысл |
|--------|--------|
| `UX_impIpgLoadMonfAgg_monf_agent` | один блок `iilmaScheme IS NULL` на Monf |
| `UX_impIpgLoadMonfAgg_monf_scheme` | один блок на пару (Monf, ipgSh) |

Сервис `createAgg`/`updateAgg` дублирует проверку с понятным ERROR до нарушения индекса.

| Скрипт | Платформа |
|--------|-----------|
| `open/01_UX_impIpgLoadMonfAgg_unique.sql` | DEV |
| `MSSQL2012/01_UX_impIpgLoadMonfAgg_unique.sql` | Prod 2012 |
