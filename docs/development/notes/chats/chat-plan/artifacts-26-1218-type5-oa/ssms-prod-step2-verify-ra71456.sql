-- =============================================================================
-- 0098 / plan 26-1218 — шаг 2: проверка перед UPDATE (FishEye PROD, READ-ONLY)
-- После результата A/B: -22 = ra_key 71456, ra_org_sender=8 (Надым), ожидаем 5 (Ноябрьск)
-- =============================================================================
SET NOCOUNT ON;

SELECT ogKey, ogNm
FROM ags.og
WHERE ogKey IN (5, 8);

SELECT ra_key, ra_num, ra_org_sender, ra_cac, ra_period
FROM ags.ra
WHERE ra_key = 71456;
