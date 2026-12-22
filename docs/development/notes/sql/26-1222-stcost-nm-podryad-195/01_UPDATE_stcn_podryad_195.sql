-- =============================================================================
-- 01_UPDATE_stcn_podryad_195.sql — перенести голое имя «Подрядные работы» на 195
-- Снимок: ags._bak_stcn_podryad_195
-- На 195 это имя уже есть — STOP. Уже перенесено — повтор не нужен.
-- =============================================================================
SET NOCOUNT ON;
SET XACT_ABORT ON;
PRINT '=== 01_UPDATE_stcn_podryad_195 ===';

IF EXISTS (
    SELECT 1 FROM ags.stCostNm
    WHERE stcnCost = 195 AND stcnNm = N'Подрядные работы'
)
AND NOT EXISTS (
    SELECT 1 FROM ags.stCostNm
    WHERE stcnCost = 182 AND stcnNm = N'Подрядные работы'
)
BEGIN
    PRINT 'OK: имя уже на 195 — повторный прогон не нужен';
    RETURN;
END

IF EXISTS (
    SELECT 1 FROM ags.stCostNm
    WHERE stcnCost = 195 AND stcnNm = N'Подрядные работы'
)
BEGIN
    RAISERROR(N'Имя «Подрядные работы» уже есть на 195 — перенос даст неоднозначность', 16, 1);
    RETURN;
END

IF NOT EXISTS (
    SELECT 1 FROM ags.stCostNm
    WHERE stcnNm = N'Подрядные работы' AND stcnCost = 182
)
BEGIN
    RAISERROR(N'Имя «Подрядные работы» на 182 не найдено — разбор вручную', 16, 1);
    RETURN;
END

IF OBJECT_ID(N'ags._bak_stcn_podryad_195', N'U') IS NOT NULL
BEGIN
    RAISERROR(N'Снимок уже есть, но имя ещё на 182 — разбор вручную, 01 остановлен', 16, 1);
    RETURN;
END

SELECT stcnKey, stcnCost, stcnNm
INTO ags._bak_stcn_podryad_195
FROM ags.stCostNm
WHERE stcnNm = N'Подрядные работы' AND stcnCost = 182;

UPDATE ags.stCostNm
SET stcnCost = 195
WHERE stcnNm = N'Подрядные работы'
  AND stcnCost = 182;

PRINT 'OK: имя «Подрядные работы» перенесено на 195';
