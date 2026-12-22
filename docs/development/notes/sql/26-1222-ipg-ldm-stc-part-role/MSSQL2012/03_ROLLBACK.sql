/* C2 §6.10.9.3.2c — откат ролей фильтра (MSSQL 2012)
   Снимает только добавленные колонки и ограничение. Данные ролей теряются.
*/
SET NOCOUNT ON;
GO

IF EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_ipgLdMStcPartP_role'
      AND parent_object_id = OBJECT_ID(N'ags.ipgLdMStcPartP')
)
BEGIN
    ALTER TABLE ags.ipgLdMStcPartP DROP CONSTRAINT CK_ipgLdMStcPartP_role;
END
GO

IF COL_LENGTH(N'ags.ipgLdMStcPartP', N'ildsppParent') IS NOT NULL
BEGIN
    ALTER TABLE ags.ipgLdMStcPartP DROP COLUMN ildsppParent;
END
GO

IF COL_LENGTH(N'ags.ipgLdMStcPartP', N'ildsppRole') IS NOT NULL
BEGIN
    ALTER TABLE ags.ipgLdMStcPartP DROP COLUMN ildsppRole;
END
GO

IF EXISTS (
    SELECT 1 FROM sys.default_constraints
    WHERE name = N'DF_ipgLdMStcPart_loadAll'
      AND parent_object_id = OBJECT_ID(N'ags.ipgLdMStcPart')
)
BEGIN
    ALTER TABLE ags.ipgLdMStcPart DROP CONSTRAINT DF_ipgLdMStcPart_loadAll;
END
GO

IF COL_LENGTH(N'ags.ipgLdMStcPart', N'ildspLoadAll') IS NOT NULL
BEGIN
    ALTER TABLE ags.ipgLdMStcPart DROP COLUMN ildspLoadAll;
END
GO
