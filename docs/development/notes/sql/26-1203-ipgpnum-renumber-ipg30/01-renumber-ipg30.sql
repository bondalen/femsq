-- FEMSQ / noM6: перенумерация ipgpNum для ipg 30 (load 11, sql_iii)
-- Причина: устаревший кэш формул AGGREGATE в колонке «№» Excel.
-- См. docs/development/notes/chats/chat-plan/notes/26-1203-c2-ipgpnum-formula-cache.md
-- Важно: явный BEGIN/COMMIT — иначе клиент (DBHub) может откатить batch.

SET NOCOUNT ON;
SET XACT_ABORT ON;
BEGIN TRAN;

IF OBJECT_ID('tempdb..#ipg30num') IS NOT NULL DROP TABLE #ipg30num;

WITH st AS (
  SELECT
    ROW_NUMBER() OVER (ORDER BY iiRowNo, iiKey) AS newNum,
    CASE
      WHEN CHARINDEX('"cstAgPn":"', iiCtx) > 0
      THEN SUBSTRING(
        iiCtx,
        CHARINDEX('"cstAgPn":"', iiCtx) + 11,
        CHARINDEX('"', iiCtx, CHARINDEX('"cstAgPn":"', iiCtx) + 11)
          - (CHARINDEX('"cstAgPn":"', iiCtx) + 11)
      )
    END AS sak,
    ROW_NUMBER() OVER (
      PARTITION BY
        CASE
          WHEN CHARINDEX('"cstAgPn":"', iiCtx) > 0
          THEN SUBSTRING(
            iiCtx,
            CHARINDEX('"cstAgPn":"', iiCtx) + 11,
            CHARINDEX('"', iiCtx, CHARINDEX('"cstAgPn":"', iiCtx) + 11)
              - (CHARINDEX('"cstAgPn":"', iiCtx) + 11)
          )
        END
      ORDER BY iiRowNo, iiKey
    ) AS sakRn
  FROM ags.impIpg
  WHERE iiLoad = 11 AND iiRowKind = 'L'
),
pn AS (
  SELECT
    p.ipgpKey,
    ca.cstapIpgPnN AS sak,
    ROW_NUMBER() OVER (PARTITION BY ca.cstapIpgPnN ORDER BY p.ipgpKey) AS sakRn
  FROM ags.ipgPn p
  JOIN ags.cstAgPn ca ON ca.cstapKey = p.ipgpCstAgPn
  WHERE p.ipgpIpg = 30
)
SELECT pn.ipgpKey, st.newNum
INTO #ipg30num
FROM st
JOIN pn ON st.sak = pn.sak AND st.sakRn = pn.sakRn;

UPDATE p
SET p.ipgpNum = m.newNum
FROM ags.ipgPn p
JOIN #ipg30num m ON m.ipgpKey = p.ipgpKey
WHERE p.ipgpIpg = 30;

IF OBJECT_ID('tempdb..#stnnn') IS NOT NULL DROP TABLE #stnnn;

SELECT
  iiKey,
  ROW_NUMBER() OVER (ORDER BY iiRowNo, iiKey) AS newNum,
  CASE
    WHEN CHARINDEX('"nnn":"', iiCtx) > 0
    THEN SUBSTRING(
      iiCtx,
      CHARINDEX('"nnn":"', iiCtx) + 7,
      CHARINDEX('"', iiCtx, CHARINDEX('"nnn":"', iiCtx) + 7)
        - (CHARINDEX('"nnn":"', iiCtx) + 7)
    )
  END AS oldNnn
INTO #stnnn
FROM ags.impIpg
WHERE iiLoad = 11 AND iiRowKind = 'L';

UPDATE i
SET i.iiCtx = REPLACE(
  i.iiCtx,
  '"nnn":"' + s.oldNnn + '"',
  '"nnn":"' + CAST(s.newNum AS varchar(12)) + '"'
)
FROM ags.impIpg i
JOIN #stnnn s ON s.iiKey = i.iiKey
WHERE s.oldNnn IS NOT NULL
  AND s.oldNnn <> CAST(s.newNum AS varchar(12));

COMMIT TRAN;

SELECT
  COUNT(*) AS pnCnt,
  COUNT(DISTINCT ipgpNum) AS distinctNum,
  MIN(ipgpNum) AS minNum,
  MAX(ipgpNum) AS maxNum
FROM ags.ipgPn
WHERE ipgpIpg = 30;
