/* C2 §6.9.1.4 — iilmStcFilter (MSSQL 2012 / прод)
   ALL | TRIPLET | CUSTOM:195,172,…
*/
SET NOCOUNT ON;
GO

IF COL_LENGTH(N'ags.impIpgLoadMonf', N'iilmStcFilter') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonf ADD iilmStcFilter nvarchar(512) NULL;
END
GO
