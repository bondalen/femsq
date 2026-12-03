/* C2 §6.9.3.1 — iilmBranchColumn (DEV / SQL 2016+) */
SET NOCOUNT ON;
GO

IF COL_LENGTH(N'ags.impIpgLoadMonf', N'iilmBranchColumn') IS NULL
BEGIN
    ALTER TABLE ags.impIpgLoadMonf ADD iilmBranchColumn nvarchar(256) NULL;
END
GO
