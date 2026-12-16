/* C2 §6.6.9.9 — iilmCodeColumn / iilmNameColumn (MSSQL 2012 / прод)
   Без CREATE OR ALTER / DROP IF EXISTS.
*/
SET NOCOUNT ON;
GO

IF COL_LENGTH(N'ags.impIpgLoadMonf', N'iilmCodeColumn') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonf ADD iilmCodeColumn nvarchar(64) NULL;
END
GO

IF COL_LENGTH(N'ags.impIpgLoadMonf', N'iilmNameColumn') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonf ADD iilmNameColumn nvarchar(64) NULL;
END
GO
