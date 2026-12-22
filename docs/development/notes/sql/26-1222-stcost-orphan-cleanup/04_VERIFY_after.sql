-- =============================================================================
-- 04_VERIFY_after.sql — контроль после чистки сирот stCost
-- =============================================================================
SET NOCOUNT ON;
PRINT '=== 04_VERIFY_after stCost orphan cleanup ===';

SELECT COUNT(*) AS stCost_cnt FROM ags.stCost;
SELECT COUNT(*) AS stCostNm_cnt FROM ags.stCostNm;

;WITH orphan AS (
    SELECT c.stcKey, c.stcNote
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
SELECT COUNT(*) AS orphan_cnt FROM orphan;

SELECT COUNT(*) AS bak_cost_cnt FROM ags._bak_stcost_orphan_cost;
SELECT COUNT(*) AS bak_nm_cnt FROM ags._bak_stcost_orphan_nm;
SELECT COUNT(*) AS bak_st_cnt FROM ags._bak_stcost_orphan_st;

-- Дерево сети затрат: число узлов fnSt должно совпасть с числом stCost
DECLARE @net int, @root int, @fn int, @cost int;
SELECT TOP 1 @net = stnKey, @root = stnRoot
FROM ags.stNet
WHERE stnType = 2
ORDER BY stnKey;

SELECT @cost = COUNT(*) FROM ags.stCost;
SELECT @fn = COUNT(*) FROM (
    SELECT DISTINCT strChild
    FROM ags.fnSt(@net, @root)
) x;

SELECT @net AS cost_net, @root AS cost_root, @cost AS stCost_cnt, @fn AS fnSt_node_cnt,
       CASE WHEN @cost = @fn THEN 'OK' ELSE 'MISMATCH' END AS tree_vs_dict;

-- Имя подрядчика после чистки должно указывать на один ключ дерева
SELECT n.stcnCost, n.stcnNm
FROM ags.stCostNm n
WHERE LOWER(LTRIM(RTRIM(n.stcnNm))) = N'оборудование поставки подрядчика'
ORDER BY n.stcnCost;

;WITH nm AS (
    SELECT n.stcnCost, LOWER(LTRIM(RTRIM(n.stcnNm))) AS norm
    FROM ags.stCostNm n
    WHERE n.stcnNm IS NOT NULL AND LTRIM(RTRIM(n.stcnNm)) <> N''
)
SELECT norm, COUNT(DISTINCT stcnCost) AS nKeys
FROM nm
GROUP BY norm
HAVING COUNT(DISTINCT stcnCost) > 1
ORDER BY norm;

IF EXISTS (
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
    RAISERROR(N'После чистки остались сироты stCost', 16, 1);
ELSE
    PRINT 'OK: сирот stCost нет';
