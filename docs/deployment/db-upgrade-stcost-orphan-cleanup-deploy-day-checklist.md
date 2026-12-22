# Чеклист дня: чистка сирот `stCost`

**Пакет:** `docs/development/notes/sql/26-1222-stcost-orphan-cleanup/MSSQL2012/`  
**Полный порядок:** [`db-upgrade-stcost-orphan-cleanup.md`](db-upgrade-stcost-orphan-cleanup.md)  
**Правило:** [`sql-server-deployment-rules.md`](sql-server-deployment-rules.md) §6

Прод сейчас на Access + JAR 156. Пакет на FishEye — только в согласованном окне, не вместе со стендовой приёмкой noM6.

## До окна

- [ ] Бэкап FishEye
- [ ] `00_VERIFY_before.sql` на **FishEye** (не подставлять список ключей с noM6)
- [ ] `orphan_with_amounts_cnt` = 0; иначе стоп и ручной разбор
- [ ] Зафиксировать `orphan_cnt` и коллизии имён

## Применение

- [ ] `01_DELETE_stcost_orphans.sql`
- [ ] `04_VERIFY_after.sql`: сирот 0; `stCost_cnt` = `fnSt_node_cnt`; неоднозначных имён 0
- [ ] Access `stNetCost`: дерево сети затрат открывается
- [ ] Снимки `ags._bak_stcost_orphan_*` на месте

## Откат

- [ ] `05_ROLLBACK.sql` из снимка, если дерево или запись сумм нарушены
