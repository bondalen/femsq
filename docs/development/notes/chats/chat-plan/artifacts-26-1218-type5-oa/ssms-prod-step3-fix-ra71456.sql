-- =============================================================================
-- 0098 / plan 26-1218 — шаг 3: фикс forever-NEW (FishEye PROD)
-- ra_key=71456 НСК26-3000860-22: ra_org_sender 8 (Надым) → 5 (Ноябрьск)
-- Согласовано шагом 2. Выполнять только после явного ОК владельца.
-- Безопасно: COMMIT только при ровно 1 обновлённой строке, иначе ROLLBACK.
-- =============================================================================
SET NOCOUNT ON;
SET XACT_ABORT ON;

BEGIN TRANSACTION;

UPDATE ags.ra
SET ra_org_sender = 5
WHERE ra_key = 71456
  AND LTRIM(RTRIM(ra_num)) = N'НСК26-3000860-22'
  AND ra_period = 232
  AND ra_cac = 4469
  AND ra_org_sender = 8;

DECLARE @n int = @@ROWCOUNT;
SELECT @n AS rows_updated;

SELECT ra_key, ra_num, ra_org_sender, ra_cac, ra_period
FROM ags.ra
WHERE ra_key = 71456;

IF @n = 1
BEGIN
    COMMIT TRANSACTION;
    SELECT N'COMMIT OK: ra_org_sender → 5' AS status;
END
ELSE
BEGIN
    ROLLBACK TRANSACTION;
    SELECT N'ROLLBACK: ожидалась 1 строка, получено ' + CAST(@n AS nvarchar(11)) AS status;
END
