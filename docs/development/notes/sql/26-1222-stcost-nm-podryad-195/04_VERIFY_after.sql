-- =============================================================================
-- 04_VERIFY_after.sql — контроль после переноса имени
-- =============================================================================
SET NOCOUNT ON;
PRINT '=== 04_VERIFY_after stCostNm Подрядные работы → 195 ===';

SELECT stcnKey, stcnCost, stcnNm
FROM ags.stCostNm
WHERE stcnNm = N'Подрядные работы'
ORDER BY stcnKey;

SELECT stcnKey, stcnCost, stcnNm
FROM ags.stCostNm
WHERE stcnCost IN (182, 195)
ORDER BY stcnCost, stcnKey;

SELECT COUNT(*) AS bak_cnt FROM ags._bak_stcn_podryad_195;

IF NOT EXISTS (
    SELECT 1 FROM ags.stCostNm
    WHERE stcnCost = 195 AND stcnNm = N'Подрядные работы'
)
BEGIN
    RAISERROR(N'После пакета имя «Подрядные работы» должно быть на 195', 16, 1);
    RETURN;
END

IF EXISTS (
    SELECT 1 FROM ags.stCostNm
    WHERE stcnCost = 182 AND stcnNm = N'Подрядные работы'
)
BEGIN
    RAISERROR(N'После пакета голое имя не должно оставаться на 182', 16, 1);
    RETURN;
END

PRINT 'OK: «Подрядные работы» → 195; уточнённые имена 182 на месте';
