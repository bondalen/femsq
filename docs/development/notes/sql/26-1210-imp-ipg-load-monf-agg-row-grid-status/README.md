# AggRow gridStatus — таксономия B1s (C2 §6.6.9.7 / UI)

**Дата:** 2026-12-10  
**Цель:** расширить `CK_impIpgLoadMonfAggRow_gridStatus` под статусы сетки:

`OK` · `MATCH` · `PENDING` · `MISSING` · `HOLE` · `SHALLOWER` · `DEEPER` · `SIDE` · `DUP`

`OK`/`MISSING` оставлены для совместимости со старыми строками; новые записи пишут `MATCH`/`HOLE`/…

| Скрипт | |
|--------|--|
| `open/01_ALTER_…sql` | DEV |
| `MSSQL2012/01_ALTER_…sql` | прод 2012 |

Применение на noM6: выполнить `MSSQL2012` (или open — тот же ALTER).
