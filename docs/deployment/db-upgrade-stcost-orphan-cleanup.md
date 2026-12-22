# DB upgrade: чистка сирот `stCost` вне дерева затрат

**Дата:** 2026-12-22  
**Пакет:** `docs/development/notes/sql/26-1222-stcost-orphan-cleanup/` (+ `MSSQL2012/`)  
**Задача:** 0081 · стенд C2 `FishEye_prod_noM6`  
**Прод:** не применять, пока не выполнен инвентарь на **FishEye**. Список ключей со стенда не переносить.

**Краткий чеклист дня:** [`db-upgrade-stcost-orphan-cleanup-deploy-day-checklist.md`](db-upgrade-stcost-orphan-cleanup-deploy-day-checklist.md)

## Зачем

Узлы `stCost`, которых нет в `stRel` и которые не являются корнем cost-сети, остаются в `stCostNm` и в представлении `ipgCostItsNmAll`. Загрузчик Monf сопоставляет имена Excel со всем этим пулом. Сирота с тем же нормализованным именем, что у узла дерева, даёт неоднозначность и запрет записи.

На стенде noM6 2026-12-22: 11 сирот 2022-04-08, сумм нет. Коллизия: **174** «оборудование поставки подрядчика» ↔ алиас **227** «Оборудование поставки Подрядчика». После чистки имя указывает только на **227**.

Старый словарь `ipgCostIts` в этот пакет не входит.

## Гейт удаления

Удалять ключ, только если одновременно:

1. нет ребра `stRel` и ключ не `stnRoot` сети `stnType=2`;
2. нет строк в `ipgPnLim`, `ipgUtPlPnLmYe` / `LmQu` / `LmMn` / `PnCostIts`;
3. нет строк в `factDocCost`, `ra_summCt`, `ra_change_summCt`;
4. нет штампа в `impIpgLoadMonfRow` / `impIpgLoadMonfAggRow`.

Если хотя бы у одного сироты есть суммы или штамп — пакет останавливается, удаление не выполняется.

## Порядок на стенде / prod

1. Бэкап (на prod обязателен).
2. `MSSQL2012/00_VERIFY_before.sql` — инвентарь **этой** базы.
3. `MSSQL2012/01_DELETE_stcost_orphans.sql` — снимок `ags._bak_stcost_orphan_*`, затем удаление `stCostNm` и `stCost` (триггер снимает `ags.st`).
4. `MSSQL2012/04_VERIFY_after.sql`.
5. Access: `stNetCost`, дерево сети затрат. FEMSQ: справочник затрат / `fnSt`.

На prod — только `MSSQL2012/`. Корень пакета совпадает с ним по синтаксису 2012.

## Откат

`MSSQL2012/05_ROLLBACK.sql` — восстановление исходных ключей из снимка. `INSERT` в `stCost` на время отката идёт с отключённым `stCost_insert`, иначе триггер выдаст новые ключи.

## Статус стенда

На `FishEye_prod_noM6` 2026-12-22 применено: 11 сирот удалены, `stCost` 78 = `fnSt(3,214)`, monf9 ambiguous 0. Note: `docs/development/notes/chats/chat-plan/notes/26-1222-c2-stcost-orphan-cleanup.md`. На прод FishEye пакет **не** применялся.
