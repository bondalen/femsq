-- =============================================================================
-- 00_VERIFY_before.sql — имя «Подрядные работы» до переноса на 195
-- Стенд: FishEye_prod_noM6. Синтаксис 2012-совместимый.
-- =============================================================================
SET NOCOUNT ON;
PRINT '=== 00_VERIFY_before stCostNm Подрядные работы → 195 ===';

SELECT @@VERSION AS version_full;
SELECT SERVERPROPERTY('ProductMajorVersion') AS major_version;
SELECT CASE
         WHEN SERVERPROPERTY('ProductMajorVersion') = 11 THEN 'OK for MSSQL2012 package'
         ELSE 'STAND or non-prod: syntax is 2012-compatible'
       END AS package_compat;

IF OBJECT_ID(N'ags.stCostNm', N'U') IS NULL
BEGIN
    RAISERROR(N'Нет таблицы ags.stCostNm — пакет остановлен', 16, 1);
    RETURN;
END

SELECT stcnKey, stcnCost, stcnNm
FROM ags.stCostNm
WHERE stcnNm = N'Подрядные работы'
ORDER BY stcnKey;

SELECT stcnKey, stcnCost, stcnNm
FROM ags.stCostNm
WHERE stcnCost IN (182, 195)
ORDER BY stcnCost, stcnKey;
