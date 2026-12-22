# MSSQL2012 — чистка сирот `stCost`

Единственный набор для продуктива FishEye (SQL Server 2012 SP4).

1. Бэкап БД.
2. `00_VERIFY_before.sql` — инвентарь сирот **на целевой базе**. Если `orphan_with_amounts_cnt` > 0 — стоп.
3. `01_DELETE_stcost_orphans.sql`
4. `04_VERIFY_after.sql` — сирот 0, `stCost_cnt` = `fnSt_node_cnt`, имя «оборудование поставки подрядчика» на одном ключе.
5. Access: форма `stNetCost`, дерево сети затрат на месте.

Откат: `05_ROLLBACK.sql`. Снимки `ags._bak_stcost_orphan_*` не удалять до приёмки.
