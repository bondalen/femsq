/* C2 §6.10.9.3.2c — роли фильтра сложения (DEV)
   Синтаксис совпадает с MSSQL2012/: без CREATE OR ALTER / DROP IF EXISTS.
*/
SET NOCOUNT ON;
GO

IF COL_LENGTH(N'ags.ipgLdMStcPart', N'ildspLoadAll') IS NULL
BEGIN
    ALTER TABLE ags.ipgLdMStcPart ADD ildspLoadAll bit NOT NULL
        CONSTRAINT DF_ipgLdMStcPart_loadAll DEFAULT (0);
END
GO

IF COL_LENGTH(N'ags.ipgLdMStcPartP', N'ildsppRole') IS NULL
BEGIN
    ALTER TABLE ags.ipgLdMStcPartP ADD ildsppRole nvarchar(16) NULL;
END
GO

IF COL_LENGTH(N'ags.ipgLdMStcPartP', N'ildsppParent') IS NULL
BEGIN
    ALTER TABLE ags.ipgLdMStcPartP ADD ildsppParent int NULL;
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_ipgLdMStcPartP_role'
      AND parent_object_id = OBJECT_ID(N'ags.ipgLdMStcPartP')
)
BEGIN
    ALTER TABLE ags.ipgLdMStcPartP WITH CHECK
        ADD CONSTRAINT CK_ipgLdMStcPartP_role
        CHECK (ildsppRole IS NULL OR ildsppRole IN (N'SUM', N'INCLUSIVE'));
END
GO
