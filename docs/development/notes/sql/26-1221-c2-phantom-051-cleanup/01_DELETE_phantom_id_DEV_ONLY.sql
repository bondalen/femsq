-- DEV ONLY · FishEye_prod_noM6 · ipg 33 · 2026-12-21
-- 32 фантома: excel-twice 051-, apply sh=1, ключ < 16114, без ipgUtPlP.
-- Клоны АД (sh=2, ключ ≥ 16114) и split 2384/2669 не трогать.

DECLARE @ipg int = 33;

IF OBJECT_ID('tempdb..#ph') IS NOT NULL DROP TABLE #ph;
CREATE TABLE #ph (ipgpKey int NOT NULL PRIMARY KEY);

INSERT INTO #ph (ipgpKey)
SELECT p.ipgpKey
FROM ags.ipgPn p
INNER JOIN ags.cstAgPn c ON c.cstapKey = p.ipgpCstAgPn
WHERE p.ipgpIpg = @ipg
  AND c.cstapIpgPnN LIKE '051-%'
  AND p.ipgpSh = 1
  AND p.ipgpKey < 16114
  AND NOT EXISTS (
        SELECT 1 FROM ags.ipgUtPlP u WHERE u.iuplpIpgPn = p.ipgpKey
  )
  AND EXISTS (
        SELECT 1
        FROM ags.ipgPn p2
        INNER JOIN ags.cstAgPn c2 ON c2.cstapKey = p2.ipgpCstAgPn
        WHERE p2.ipgpIpg = @ipg
          AND c2.cstapIpgPnN = c.cstapIpgPnN
          AND p2.ipgpSh = 2
          AND p2.ipgpKey >= 16114
  );

-- dry: ожидание 32
SELECT COUNT(*) AS phantomCount FROM #ph;
SELECT p.ipgpKey, c.cstapIpgPnN, p.ipgpSh, p.ipgpSmTtl
FROM ags.ipgPn p
INNER JOIN ags.cstAgPn c ON c.cstapKey = p.ipgpCstAgPn
INNER JOIN #ph f ON f.ipgpKey = p.ipgpKey
ORDER BY p.ipgpKey;

IF (SELECT COUNT(*) FROM #ph) <> 32
BEGIN
    RAISERROR(N'phantomCount <> 32 — стоп', 16, 1);
    RETURN;
END;

BEGIN TRAN;

DELETE l FROM ags.ipgPnLim l INNER JOIN #ph f ON f.ipgpKey = l.ipgplPn;
DELETE s FROM ags.ipgStPn s INNER JOIN #ph f ON f.ipgpKey = s.ipgspPn;
DELETE p FROM ags.ipgPn p INNER JOIN #ph f ON f.ipgpKey = p.ipgpKey;

COMMIT;

SELECT COUNT(*) AS pn051
FROM ags.ipgPn p
INNER JOIN ags.cstAgPn c ON c.cstapKey = p.ipgpCstAgPn
WHERE p.ipgpIpg = @ipg AND c.cstapIpgPnN LIKE '051-%';
