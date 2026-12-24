/* C2 §6.11.9.1 — AggRow: месяцы M01–M12 и роль COST|TOTAL (MSSQL 2012)
   Без CREATE OR ALTER / DROP IF EXISTS.
   Note: chats/chat-plan/notes/26-1224-c2-ldm-6119-agent-totals-coverage.md
*/
SET NOCOUNT ON;
GO

IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM01') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM01 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM02') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM02 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM03') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM03 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM04') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM04 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM05') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM05 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM06') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM06 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM07') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM07 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM08') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM08 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM09') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM09 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM10') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM10 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM11') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM11 decimal(23, 8) NULL;
END
GO
IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM12') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarM12 decimal(23, 8) NULL;
END
GO

IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarRole') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarRole nvarchar(8) NOT NULL
        CONSTRAINT DF_impIpgLoadMonfAggRow_role DEFAULT (N'COST');
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_impIpgLoadMonfAggRow_role'
      AND parent_object_id = OBJECT_ID(N'ags.impIpgLoadMonfAggRow')
)
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow WITH NOCHECK
        ADD CONSTRAINT CK_impIpgLoadMonfAggRow_role
        CHECK (iilmarRole IN (N'COST', N'TOTAL'));
END
GO
