-- FEMSQ / FishEye_prod_noM6: удаление legacy ipg 32 (§3.8 smoke) + load 13.
-- После accept clean: ipg33 / load14 / UtPl211 / monf9.
-- Не трогает cstAgPn. Явный BEGIN/COMMIT (DBHub).
-- См. notes/26-1217-c2-clean-reload-ipg-ldm.md

SET NOCOUNT ON;
SET XACT_ABORT ON;
BEGIN TRAN;

DECLARE @ipg INT = 32;

-- Guard: clean contour must remain
IF NOT EXISTS (SELECT 1 FROM ags.ipg WHERE ipgKey = 33)
BEGIN
  RAISERROR('Guard fail: ipg 33 missing', 16, 1);
  ROLLBACK TRAN;
  RETURN;
END
IF EXISTS (SELECT 1 FROM ags.impIpgLoadMonf WHERE iilmKey = 9 AND iilmLoad IN (SELECT iilKey FROM ags.impIpgLoad WHERE iilIpg = @ipg))
BEGIN
  RAISERROR('Guard fail: monf9 tied to legacy load', 16, 1);
  ROLLBACK TRAN;
  RETURN;
END

-- 1) monf staging (ipg32 has none expected; keep order generic)
DELETE ar FROM ags.impIpgLoadMonfAggRow ar
WHERE ar.iilmarMonf IN (
  SELECT m.iilmKey FROM ags.impIpgLoadMonf m
  WHERE m.iilmLoad IN (SELECT iilKey FROM ags.impIpgLoad WHERE iilIpg = @ipg)
     OR m.iilmUtPl IN (SELECT iuplKey FROM ags.ipgUtPl WHERE iuplIpg = @ipg)
);
DELETE rr FROM ags.impIpgLoadMonfRowRev rr
WHERE rr.iilmrrMonf IN (
  SELECT m.iilmKey FROM ags.impIpgLoadMonf m
  WHERE m.iilmLoad IN (SELECT iilKey FROM ags.impIpgLoad WHERE iilIpg = @ipg)
     OR m.iilmUtPl IN (SELECT iuplKey FROM ags.ipgUtPl WHERE iuplIpg = @ipg)
);
DELETE r FROM ags.impIpgLoadMonfRow r
WHERE r.iilmrMonf IN (
  SELECT m.iilmKey FROM ags.impIpgLoadMonf m
  WHERE m.iilmLoad IN (SELECT iilKey FROM ags.impIpgLoad WHERE iilIpg = @ipg)
     OR m.iilmUtPl IN (SELECT iuplKey FROM ags.ipgUtPl WHERE iuplIpg = @ipg)
);
DELETE a FROM ags.impIpgLoadMonfAgg a
WHERE a.iilmaMonf IN (
  SELECT m.iilmKey FROM ags.impIpgLoadMonf m
  WHERE m.iilmLoad IN (SELECT iilKey FROM ags.impIpgLoad WHERE iilIpg = @ipg)
     OR m.iilmUtPl IN (SELECT iuplKey FROM ags.ipgUtPl WHERE iuplIpg = @ipg)
);
DELETE s FROM ags.impIpgLoadMonfSh s
WHERE s.iilmsMonf IN (
  SELECT m.iilmKey FROM ags.impIpgLoadMonf m
  WHERE m.iilmLoad IN (SELECT iilKey FROM ags.impIpgLoad WHERE iilIpg = @ipg)
     OR m.iilmUtPl IN (SELECT iuplKey FROM ags.ipgUtPl WHERE iuplIpg = @ipg)
);
DELETE m FROM ags.impIpgLoadMonf m
WHERE m.iilmLoad IN (SELECT iilKey FROM ags.impIpgLoad WHERE iilIpg = @ipg)
   OR m.iilmUtPl IN (SELECT iuplKey FROM ags.ipgUtPl WHERE iuplIpg = @ipg);

-- 2) UtPl domain (ожидаемо пусто на 32)
DELETE c FROM ags.ipgUtPlPnCostIts c
WHERE c.iuplpcPlPn IN (SELECT p.iuplpKey FROM ags.ipgUtPlP p INNER JOIN ags.ipgUtPl u ON u.iuplKey = p.iuplpPl WHERE u.iuplIpg = @ipg);
DELETE m FROM ags.ipgUtPlPnLmMn m
WHERE m.iuplpmPlPn IN (SELECT p.iuplpKey FROM ags.ipgUtPlP p INNER JOIN ags.ipgUtPl u ON u.iuplKey = p.iuplpPl WHERE u.iuplIpg = @ipg);
DELETE q FROM ags.ipgUtPlPnLmQu q
WHERE q.iuplpqPlPn IN (SELECT p.iuplpKey FROM ags.ipgUtPlP p INNER JOIN ags.ipgUtPl u ON u.iuplKey = p.iuplpPl WHERE u.iuplIpg = @ipg);
DELETE y FROM ags.ipgUtPlPnLmYe y
WHERE y.iuplpyPlPn IN (SELECT p.iuplpKey FROM ags.ipgUtPlP p INNER JOIN ags.ipgUtPl u ON u.iuplKey = p.iuplpPl WHERE u.iuplIpg = @ipg);
DELETE p FROM ags.ipgUtPlP p
WHERE p.iuplpPl IN (SELECT iuplKey FROM ags.ipgUtPl WHERE iuplIpg = @ipg);

DELETE FROM ags.ipgChRl WHERE ipgcrIpg = @ipg;
DELETE FROM ags.ipgChRl_2606 WHERE ipgcrvIpg = @ipg;
DELETE gp FROM ags.ipgUtPlGrP gp
WHERE gp.iuplgpGr IN (SELECT g.iuplgKey FROM ags.ipgUtPlGr g WHERE g.iuplgIpg = @ipg)
   OR gp.iuplgpPl IN (SELECT iuplKey FROM ags.ipgUtPl WHERE iuplIpg = @ipg);
DELETE FROM ags.ipgUtPlGr WHERE iuplgIpg = @ipg;
DELETE FROM ags.ipgUtPl WHERE iuplIpg = @ipg;

-- 3) годовой load staging
UPDATE ags.impIpg SET iiParent = NULL WHERE iiLoad IN (SELECT iilKey FROM ags.impIpgLoad WHERE iilIpg = @ipg);
DELETE FROM ags.impIpg WHERE iiLoad IN (SELECT iilKey FROM ags.impIpgLoad WHERE iilIpg = @ipg);
DELETE FROM ags.impIpgLoad WHERE iilIpg = @ipg;

-- 4) пункты ИП
DELETE lim FROM ags.ipgPnLim lim
WHERE lim.ipgplPn IN (SELECT ipgpKey FROM ags.ipgPn WHERE ipgpIpg = @ipg);
DELETE st FROM ags.ipgStPn st
WHERE st.ipgspPn IN (SELECT ipgpKey FROM ags.ipgPn WHERE ipgpIpg = @ipg);
DELETE FROM ags.ipgPn WHERE ipgpIpg = @ipg;

-- 5) корень
DELETE FROM ags.ipg WHERE ipgKey = @ipg;

-- Post-guard clean
IF NOT EXISTS (SELECT 1 FROM ags.ipg WHERE ipgKey = 33)
   OR NOT EXISTS (SELECT 1 FROM ags.impIpgLoad WHERE iilKey = 14)
   OR NOT EXISTS (SELECT 1 FROM ags.ipgUtPl WHERE iuplKey = 211)
   OR NOT EXISTS (SELECT 1 FROM ags.impIpgLoadMonf WHERE iilmKey = 9)
BEGIN
  RAISERROR('Post-guard fail: clean contour damaged', 16, 1);
  ROLLBACK TRAN;
  RETURN;
END

COMMIT TRAN;
SELECT 'deleted_ipg32' AS status, COUNT(*) AS ipg33 FROM ags.ipg WHERE ipgKey = 33;
