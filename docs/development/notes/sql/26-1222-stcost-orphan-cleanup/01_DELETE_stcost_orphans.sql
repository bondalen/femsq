-- =============================================================================
-- 01_DELETE_stcost_orphans.sql — удалить сирот stCost без сумм
-- Снимок: ags._bak_stcost_orphan_st / _cost / _nm
-- Триггер stCost_delete снимает строку ags.st.
-- Если у сироты есть суммы — STOP, ничего не удалять.
-- =============================================================================
SET NOCOUNT ON;
SET XACT_ABORT ON;
PRINT '=== 01_DELETE_stcost_orphans ===';

IF OBJECT_ID(N'ags._bak_stcost_orphan_cost', N'U') IS NOT NULL
   AND NOT EXISTS (
        SELECT 1
        FROM ags.stCost c
        WHERE NOT EXISTS (
                SELECT 1 FROM ags.stRel r
                WHERE r.strParent = c.stcKey OR r.strChild = c.stcKey
              )
          AND NOT EXISTS (
                SELECT 1 FROM ags.stNet n
                WHERE n.stnType = 2 AND n.stnRoot = c.stcKey
              )
   )
BEGIN
    PRINT 'OK: сирот нет, снимок уже сохранён — повторный прогон не нужен';
    RETURN;
END

IF OBJECT_ID(N'ags._bak_stcost_orphan_cost', N'U') IS NOT NULL
BEGIN
    RAISERROR(N'Снимок чистки уже есть, но сироты снова найдены — разбор вручную, 01 остановлен', 16, 1);
    RETURN;
END

IF OBJECT_ID(N'tempdb..#orphan') IS NOT NULL DROP TABLE #orphan;
IF OBJECT_ID(N'tempdb..#blocked') IS NOT NULL DROP TABLE #blocked;

SELECT c.stcKey
INTO #orphan
FROM ags.stCost c
WHERE NOT EXISTS (
        SELECT 1 FROM ags.stRel r
        WHERE r.strParent = c.stcKey OR r.strChild = c.stcKey
      )
  AND NOT EXISTS (
        SELECT 1 FROM ags.stNet n
        WHERE n.stnType = 2 AND n.stnRoot = c.stcKey
      );

SELECT o.stcKey
INTO #blocked
FROM #orphan o
WHERE EXISTS (SELECT 1 FROM ags.ipgPnLim x WHERE x.ipgplStCost = o.stcKey)
   OR EXISTS (SELECT 1 FROM ags.ipgUtPlPnLmYe x WHERE x.iuplpyStCost = o.stcKey)
   OR EXISTS (SELECT 1 FROM ags.ipgUtPlPnLmQu x WHERE x.iuplpqStCost = o.stcKey)
   OR EXISTS (SELECT 1 FROM ags.ipgUtPlPnLmMn x WHERE x.iuplpmStCost = o.stcKey)
   OR EXISTS (SELECT 1 FROM ags.ipgUtPlPnCostIts x WHERE x.iuplpcCostIts = o.stcKey)
   OR EXISTS (SELECT 1 FROM ags.factDocCost x WHERE x.fdcoStCost = o.stcKey)
   OR EXISTS (SELECT 1 FROM ags.ra_summCt x WHERE x.rscStCost = o.stcKey)
   OR EXISTS (SELECT 1 FROM ags.ra_change_summCt x WHERE x.rcscStCost = o.stcKey)
   OR EXISTS (SELECT 1 FROM ags.impIpgLoadMonfRow x WHERE x.iilmrStcKey = o.stcKey)
   OR EXISTS (SELECT 1 FROM ags.impIpgLoadMonfAggRow x WHERE x.iilmarStcKey = o.stcKey);

IF EXISTS (SELECT 1 FROM #blocked)
BEGIN
    SELECT b.stcKey, c.stcNote
    FROM #blocked b
    INNER JOIN ags.stCost c ON c.stcKey = b.stcKey
    ORDER BY b.stcKey;
    RAISERROR(N'У сироты stCost есть суммы или штамп — чистка остановлена', 16, 1);
    RETURN;
END

IF NOT EXISTS (SELECT 1 FROM #orphan)
BEGIN
    PRINT 'OK: сирот stCost нет — удалять нечего';
    RETURN;
END

BEGIN TRAN;

SELECT s.*
INTO ags._bak_stcost_orphan_st
FROM ags.st s
INNER JOIN #orphan o ON o.stcKey = s.stKey;

SELECT c.*
INTO ags._bak_stcost_orphan_cost
FROM ags.stCost c
INNER JOIN #orphan o ON o.stcKey = c.stcKey;

SELECT n.*
INTO ags._bak_stcost_orphan_nm
FROM ags.stCostNm n
INNER JOIN #orphan o ON o.stcKey = n.stcnCost;

DELETE n
FROM ags.stCostNm n
INNER JOIN #orphan o ON o.stcKey = n.stcnCost;

DELETE c
FROM ags.stCost c
INNER JOIN #orphan o ON o.stcKey = c.stcKey;

IF EXISTS (
    SELECT 1
    FROM ags.st s
    INNER JOIN #orphan o ON o.stcKey = s.stKey
)
BEGIN
    ROLLBACK TRAN;
    RAISERROR(N'После DELETE stCost остались строки ags.st — откат транзакции', 16, 1);
    RETURN;
END

COMMIT TRAN;

SELECT COUNT(*) AS deleted_cost_cnt FROM ags._bak_stcost_orphan_cost;
SELECT stcKey, stcNote FROM ags._bak_stcost_orphan_cost ORDER BY stcKey;
PRINT 'OK: сироты удалены, снимок сохранён';
