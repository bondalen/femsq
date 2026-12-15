-- =============================================================================
-- Файл:    00-ix-ipgUtPlP-pl.sql
-- Пакет:   docs/development/notes/sql/26-1215-c2-ldm-611-coverage/
-- Назначение: §6.11.1 — индекс под listUtPlPByPlan / покрытие Rslt (ведущий iuplpPl).
--   Уже есть UK IX_IpgPlnSubag (iuplpIpgPn, iuplpPl, iuplpSubAg) — seek pn+pl.
--   Этот индекс ускоряет WHERE iuplpPl = ? (Compare / Coverage / Apply).
-- Платформа: MSSQL 2012 SP4 (продуктив).
-- Автор:   Александр
-- Дата:    2026-12-15
-- =============================================================================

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
