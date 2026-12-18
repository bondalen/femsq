-- =============================================================================
-- 0098 / plan 26-1218 — пакет улик §3.2 (FishEye PROD, SSMS, READ-ONLY)
-- Цель: есть ли НСК26-3000860-22, совпадают ли cac/sender/period с ожиданием Excel.
-- Ожидание с DEV-мини (JAR 421 / noM6 apply adt=20):
--   ra_num=НСК26-3000860-22, period=232 (2026-12-15), cac=4469, org_sender=5
-- Контроль: НСК26-3000860-21 → period=231, cac=4469, org_sender=5
-- =============================================================================
SET NOCOUNT ON;

-- A) Проблемная + контроль-сосед
SELECT
    r.ra_key,
    r.ra_num,
    r.ra_period,
    r.ra_cac,
    r.ra_org_sender,
    r.ra_type,
    r.ra_date,
    r.ra_arrived,
    r.ra_sent
FROM ags.ra AS r
WHERE LTRIM(RTRIM(r.ra_num)) IN (N'НСК26-3000860-22', N'НСК26-3000860-21')
ORDER BY r.ra_num, r.ra_period;

-- B) Расшифровка ключей (если строки нашлись)
SELECT
    r.ra_key,
    r.ra_num,
    r.ra_period,
    rp.rap_datePeriod AS period_date,
    r.ra_cac,
    p.cstapCstName,
    p.cstapOgName AS cstap_og_name,
    r.ra_org_sender,
    og.ogNm AS sender_name
FROM ags.ra AS r
LEFT JOIN ags.ra_period AS rp ON rp.[key] = r.ra_period
LEFT JOIN ags.cstAgPn AS p ON p.cstapKey = r.ra_cac
LEFT JOIN ags.og AS og ON og.ogKey = r.ra_org_sender
WHERE LTRIM(RTRIM(r.ra_num)) IN (N'НСК26-3000860-22', N'НСК26-3000860-21')
ORDER BY r.ra_num;

-- C) Резолв «ГД Ноябрьск» и пункта со стройкой 3000860 (как должен видеть type=5)
SELECT onf.onfKey, onf.onfOg, onf.onfName
FROM ags.ogNmF AS onf
WHERE onf.onfName = N'ГД Ноябрьск'
   OR onf.onfName LIKE N'%Ноябрьск%';

SELECT p.cstapKey, p.cstapCstName, p.cstapOgName
FROM ags.cstAgPn AS p
WHERE p.cstapKey = 4469
   OR p.cstapCstName LIKE N'%3000860%'
   OR p.cstapCstName LIKE N'%Чаяндин%';

-- D) Unique (period, num) — на noM6: index НомерОтчётаОдинЗаПериод
SELECT
    i.name AS index_name,
    i.is_unique,
    COL_NAME(ic.object_id, ic.column_id) AS col_name,
    ic.key_ordinal
FROM sys.indexes AS i
JOIN sys.index_columns AS ic
    ON i.object_id = ic.object_id AND i.index_id = ic.index_id
WHERE i.object_id = OBJECT_ID(N'ags.ra')
  AND (i.is_unique = 1 OR i.is_primary_key = 1)
ORDER BY i.name, ic.key_ordinal;

/*
Интерпретация (вернуть результат в чат / отПрод):
  -22 нет, -21 есть     → apply не коммитит / rollback (смотреть лог JAR)
  -22 есть, cac/sender ≠ 4469/5 (или актуальные ключи из C на проде)
                        → forever-NEW: матч 4-ключа vs unique (period,num);
                          apply type=5 НЕ обновляет ra_cac / ra_org_sender
  -22 есть с теми же ключами → смотреть VERBOSE/нормализацию num / лог
*/
