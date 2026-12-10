/* C2 §6.6.9.7 — AggRow: ручной выбор stcKey (MSSQL 2012)
   iilmarStcSource AUTO|MANUAL · iilmarStcAutoKey — авто-кандидат.
   Без CREATE OR ALTER / DROP IF EXISTS.
   Note: chats/chat-plan/notes/26-1209-c2-ldm-agg-cost-b.md
*/
SET NOCOUNT ON;
GO

IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarStcSource') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarStcSource nvarchar(8) NOT NULL
        CONSTRAINT DF_impIpgLoadMonfAggRow_stcSource DEFAULT (N'AUTO');
END
GO

IF COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarStcAutoKey') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow ADD iilmarStcAutoKey int NULL;
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_impIpgLoadMonfAggRow_stcSource'
      AND parent_object_id = OBJECT_ID(N'ags.impIpgLoadMonfAggRow')
)
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow WITH NOCHECK
        ADD CONSTRAINT CK_impIpgLoadMonfAggRow_stcSource
        CHECK (iilmarStcSource IN (N'AUTO', N'MANUAL'));
END
GO
