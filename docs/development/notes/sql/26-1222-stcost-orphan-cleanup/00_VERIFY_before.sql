-- =============================================================================
-- 00_VERIFY_before.sql — инвентарь сирот stCost перед чисткой
-- Цель: FishEye, SQL Server 2012 SP4. Синтаксис 2012.
-- Сирота = stCost без ребра stRel и не корень stNet type=2.
-- =============================================================================
SET NOCOUNT ON;
PRINT '=== 00_VERIFY_before stCost orphan cleanup ===';

SELECT @@VERSION AS version_full;
SELECT SERVERPROPERTY('ProductMajorVersion') AS major_version;
-- На стенде 2022 скрипт допустим. На проде major_version должен быть 11.
SELECT CASE
         WHEN SERVERPROPERTY('ProductMajorVersion') = 11 THEN 'OK for MSSQL2012 package'
         ELSE 'STAND or non-prod: syntax is 2012-compatible'
       END AS package_compat;

IF OBJECT_ID(N'ags.stCost', N'U') IS NULL
   OR OBJECT_ID(N'ags.stCostNm', N'U') IS NULL
   OR OBJECT_ID(N'ags.stRel', N'U') IS NULL
   OR OBJECT_ID(N'ags.stNet', N'U') IS NULL
BEGIN
    RAISERROR(N'Нет обязательных таблиц stCost/stCostNm/stRel/stNet — пакет остановлен', 16, 1);
    RETURN;
END

SELECT COUNT(*) AS stCost_cnt FROM ags.stCost;
SELECT COUNT(*) AS stCostNm_cnt FROM ags.stCostNm;
SELECT COUNT(*) AS stNet_cost_cnt FROM ags.stNet WHERE stnType = 2;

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
SELECT
    o.stcKey,
    o.stcNote,
    (SELECT COUNT(*) FROM ags.stCostNm n WHERE n.stcnCost = o.stcKey) AS nNm,
    (SELECT COUNT(*) FROM ags.ipgPnLim x WHERE x.ipgplStCost = o.stcKey) AS nPnLim,
    (SELECT COUNT(*) FROM ags.ipgUtPlPnLmYe x WHERE x.iuplpyStCost = o.stcKey) AS nLmYe,
    (SELECT COUNT(*) FROM ags.ipgUtPlPnLmQu x WHERE x.iuplpqStCost = o.stcKey) AS nLmQu,
    (SELECT COUNT(*) FROM ags.ipgUtPlPnLmMn x WHERE x.iuplpmStCost = o.stcKey) AS nLmMn,
    (SELECT COUNT(*) FROM ags.ipgUtPlPnCostIts x WHERE x.iuplpcCostIts = o.stcKey) AS nCostIts,
    (SELECT COUNT(*) FROM ags.factDocCost x WHERE x.fdcoStCost = o.stcKey) AS nFact,
    (SELECT COUNT(*) FROM ags.ra_summCt x WHERE x.rscStCost = o.stcKey) AS nRa,
    (SELECT COUNT(*) FROM ags.ra_change_summCt x WHERE x.rcscStCost = o.stcKey) AS nRaCh,
    (SELECT COUNT(*) FROM ags.impIpgLoadMonfRow x WHERE x.iilmrStcKey = o.stcKey) AS nMonfRow,
    (SELECT COUNT(*) FROM ags.impIpgLoadMonfAggRow x WHERE x.iilmarStcKey = o.stcKey) AS nAgg
FROM orphan o
ORDER BY o.stcKey;

;WITH orphan AS (
    SELECT c.stcKey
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

;WITH orphan AS (
    SELECT c.stcKey
    FROM ags.stCost c
    WHERE NOT EXISTS (
            SELECT 1 FROM ags.stRel r
            WHERE r.strParent = c.stcKey OR r.strChild = c.stcKey
          )
      AND NOT EXISTS (
            SELECT 1 FROM ags.stNet n
            WHERE n.stnType = 2 AND n.stnRoot = c.stcKey
          )
),
blocked AS (
    SELECT o.stcKey
    FROM orphan o
    WHERE EXISTS (SELECT 1 FROM ags.ipgPnLim x WHERE x.ipgplStCost = o.stcKey)
       OR EXISTS (SELECT 1 FROM ags.ipgUtPlPnLmYe x WHERE x.iuplpyStCost = o.stcKey)
       OR EXISTS (SELECT 1 FROM ags.ipgUtPlPnLmQu x WHERE x.iuplpqStCost = o.stcKey)
       OR EXISTS (SELECT 1 FROM ags.ipgUtPlPnLmMn x WHERE x.iuplpmStCost = o.stcKey)
       OR EXISTS (SELECT 1 FROM ags.ipgUtPlPnCostIts x WHERE x.iuplpcCostIts = o.stcKey)
       OR EXISTS (SELECT 1 FROM ags.factDocCost x WHERE x.fdcoStCost = o.stcKey)
       OR EXISTS (SELECT 1 FROM ags.ra_summCt x WHERE x.rscStCost = o.stcKey)
       OR EXISTS (SELECT 1 FROM ags.ra_change_summCt x WHERE x.rcscStCost = o.stcKey)
       OR EXISTS (SELECT 1 FROM ags.impIpgLoadMonfRow x WHERE x.iilmrStcKey = o.stcKey)
       OR EXISTS (SELECT 1 FROM ags.impIpgLoadMonfAggRow x WHERE x.iilmarStcKey = o.stcKey)
)
SELECT COUNT(*) AS orphan_with_amounts_cnt FROM blocked;

-- Коллизия имён после trim+lower: сирота ↔ узел дерева
;WITH orphan AS (
    SELECT c.stcKey
    FROM ags.stCost c
    WHERE NOT EXISTS (
            SELECT 1 FROM ags.stRel r
            WHERE r.strParent = c.stcKey OR r.strChild = c.stcKey
          )
      AND NOT EXISTS (
            SELECT 1 FROM ags.stNet n
            WHERE n.stnType = 2 AND n.stnRoot = c.stcKey
          )
),
nm AS (
    SELECT n.stcnCost, LOWER(LTRIM(RTRIM(n.stcnNm))) AS norm, n.stcnNm
    FROM ags.stCostNm n
    WHERE n.stcnNm IS NOT NULL AND LTRIM(RTRIM(n.stcnNm)) <> N''
)
SELECT
    o.stcnCost AS orphanKey,
    o.stcnNm AS orphanName,
    t.stcnCost AS treeKey,
    t.stcnNm AS treeName
FROM nm o
INNER JOIN orphan ON orphan.stcKey = o.stcnCost
INNER JOIN nm t ON t.norm = o.norm AND t.stcnCost <> o.stcnCost
WHERE NOT EXISTS (SELECT 1 FROM orphan x WHERE x.stcKey = t.stcnCost)
ORDER BY o.stcnCost, t.stcnCost;

IF OBJECT_ID(N'ags._bak_stcost_orphan_cost', N'U') IS NOT NULL
    PRINT 'WARN: снимок _bak_stcost_orphan_cost уже есть — 01 проверит повторный прогон';
ELSE
    PRINT 'OK: снимка чистки ещё нет';
