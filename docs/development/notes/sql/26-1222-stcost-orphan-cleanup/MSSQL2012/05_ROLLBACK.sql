-- =============================================================================
-- 05_ROLLBACK.sql — вернуть сирот stCost из снимка 01
-- INSERT в stCost идёт через INSTEAD OF триггер и выдал бы новые ключи,
-- поэтому на время отката триггер stCost_insert отключается.
-- =============================================================================
SET NOCOUNT ON;
SET XACT_ABORT ON;
PRINT '=== 05_ROLLBACK stCost orphan cleanup ===';

IF OBJECT_ID(N'ags._bak_stcost_orphan_cost', N'U') IS NULL
   OR OBJECT_ID(N'ags._bak_stcost_orphan_st', N'U') IS NULL
   OR OBJECT_ID(N'ags._bak_stcost_orphan_nm', N'U') IS NULL
BEGIN
    RAISERROR(N'Нет снимка _bak_stcost_orphan_* — откат невозможен', 16, 1);
    RETURN;
END

BEGIN TRAN;

SET IDENTITY_INSERT ags.st ON;
INSERT INTO ags.st (stKey, stType, stNote, stTimeOfEntry)
SELECT b.stKey, b.stType, b.stNote, b.stTimeOfEntry
FROM ags._bak_stcost_orphan_st b
WHERE NOT EXISTS (SELECT 1 FROM ags.st s WHERE s.stKey = b.stKey);
SET IDENTITY_INSERT ags.st OFF;

DISABLE TRIGGER ags.stCost_insert ON ags.stCost;
INSERT INTO ags.stCost (stcKey, stcType, stcNote, stcTimeOfEntry)
SELECT b.stcKey, b.stcType, b.stcNote, b.stcTimeOfEntry
FROM ags._bak_stcost_orphan_cost b
WHERE NOT EXISTS (SELECT 1 FROM ags.stCost c WHERE c.stcKey = b.stcKey);
ENABLE TRIGGER ags.stCost_insert ON ags.stCost;

SET IDENTITY_INSERT ags.stCostNm ON;
INSERT INTO ags.stCostNm (stcnKey, stcnCost, stcnNm, stcnNote, stcnTimeOfEntry)
SELECT b.stcnKey, b.stcnCost, b.stcnNm, b.stcnNote, b.stcnTimeOfEntry
FROM ags._bak_stcost_orphan_nm b
WHERE NOT EXISTS (SELECT 1 FROM ags.stCostNm n WHERE n.stcnKey = b.stcnKey);
SET IDENTITY_INSERT ags.stCostNm OFF;

COMMIT TRAN;

SELECT COUNT(*) AS restored_cost_cnt
FROM ags.stCost c
INNER JOIN ags._bak_stcost_orphan_cost b ON b.stcKey = c.stcKey;

PRINT 'OK: сироты восстановлены из снимка; таблицы _bak_stcost_orphan_* оставлены';
