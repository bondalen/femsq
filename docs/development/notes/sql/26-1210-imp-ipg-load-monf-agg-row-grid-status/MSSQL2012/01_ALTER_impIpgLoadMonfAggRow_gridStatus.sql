/* C2 §6.6.9 — расширить CK gridStatus (таксономия B1s + UI)
   MSSQL 2012: DROP CONSTRAINT + ADD (без IF EXISTS на DROP).
*/
SET NOCOUNT ON;
GO

IF OBJECT_ID(N'ags.impIpgLoadMonfAggRow', N'U') IS NOT NULL
   AND EXISTS (
        SELECT 1
        FROM sys.check_constraints
        WHERE name = N'CK_impIpgLoadMonfAggRow_gridStatus'
          AND parent_object_id = OBJECT_ID(N'ags.impIpgLoadMonfAggRow')
   )
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow
        DROP CONSTRAINT CK_impIpgLoadMonfAggRow_gridStatus;
END
GO

IF OBJECT_ID(N'ags.impIpgLoadMonfAggRow', N'U') IS NOT NULL
   AND NOT EXISTS (
        SELECT 1
        FROM sys.check_constraints
        WHERE name = N'CK_impIpgLoadMonfAggRow_gridStatus'
          AND parent_object_id = OBJECT_ID(N'ags.impIpgLoadMonfAggRow')
   )
BEGIN
    ALTER TABLE ags.impIpgLoadMonfAggRow
        ADD CONSTRAINT CK_impIpgLoadMonfAggRow_gridStatus CHECK (
            iilmarGridStatus IN (
                N'OK', N'MATCH', N'PENDING', N'MISSING',
                N'HOLE', N'SHALLOWER', N'DEEPER', N'SIDE', N'DUP'
            )
        );
END
GO
