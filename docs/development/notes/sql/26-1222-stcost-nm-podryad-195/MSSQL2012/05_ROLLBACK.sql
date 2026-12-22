-- =============================================================================
-- 05_ROLLBACK.sql — вернуть имя «Подрядные работы» на 182 по снимку
-- =============================================================================
SET NOCOUNT ON;
SET XACT_ABORT ON;
PRINT '=== 05_ROLLBACK stCostNm Подрядные работы ===';

IF OBJECT_ID(N'ags._bak_stcn_podryad_195', N'U') IS NULL
BEGIN
    RAISERROR(N'Снимка ags._bak_stcn_podryad_195 нет — откат невозможен', 16, 1);
    RETURN;
END

UPDATE n
SET n.stcnCost = b.stcnCost
FROM ags.stCostNm n
INNER JOIN ags._bak_stcn_podryad_195 b ON b.stcnKey = n.stcnKey;

PRINT 'OK: имя возвращено по снимку';

SELECT n.stcnKey, n.stcnCost, n.stcnNm
FROM ags.stCostNm n
INNER JOIN ags._bak_stcn_podryad_195 b ON b.stcnKey = n.stcnKey;
