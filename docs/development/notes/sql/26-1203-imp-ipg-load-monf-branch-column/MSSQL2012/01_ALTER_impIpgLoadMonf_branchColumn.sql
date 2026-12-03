/* C2 §6.9.3.1 — iilmBranchColumn (MSSQL 2012 / прод)
   Имя заголовка колонки филиала в Excel; NULL = не читать филиалы.
*/
SET NOCOUNT ON;
GO

IF COL_LENGTH(N'ags.impIpgLoadMonf', N'iilmBranchColumn') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonf ADD iilmBranchColumn nvarchar(256) NULL;
END
GO
