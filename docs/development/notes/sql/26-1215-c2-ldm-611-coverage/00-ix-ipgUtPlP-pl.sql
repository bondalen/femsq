-- Dev (SQL Server 2022 / Docker femsq-mssql) — тот же индекс, что MSSQL2012/.
-- См. MSSQL2012/00-ix-ipgUtPlP-pl.sql

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_ipgUtPlP_Pl_IpgPn'
      AND object_id = OBJECT_ID(N'ags.ipgUtPlP')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_ipgUtPlP_Pl_IpgPn
        ON ags.ipgUtPlP (iuplpPl, iuplpIpgPn)
        INCLUDE (iuplpLim, iuplpSubAg, iuplpKey);
    PRINT '  IX_ipgUtPlP_Pl_IpgPn создан';
END
ELSE
    PRINT '  IX_ipgUtPlP_Pl_IpgPn уже существует';
GO
