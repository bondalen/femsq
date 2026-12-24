/* C2 §6.11.9.1 — откат колонок месяцев и роли AggRow (MSSQL 2012) */
SET NOCOUNT ON;
GO

IF EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_impIpgLoadMonfAggRow_role'
      AND parent_object_id = OBJECT_ID(N'ags.impIpgLoadMonfAggRow')
)
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP CONSTRAINT CK_impIpgLoadMonfAggRow_role;
END
GO

IF OBJECT_ID(N'DF_impIpgLoadMonfAggRow_role', N'D') IS NOT NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP CONSTRAINT DF_impIpgLoadMonfAggRow_role;
END
GO

IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarRole') IS NOT NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarRole;
END
GO

IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM12') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM12;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM11') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM11;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM10') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM10;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM09') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM09;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM08') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM08;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM07') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM07;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM06') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM06;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM05') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM05;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM04') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM04;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM03') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM03;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM02') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM02;
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM01') IS NOT NULL
    ALTER TABLE ags.impIpgLoadMonfAggRow DROP COLUMN iilmarM01;
GO
