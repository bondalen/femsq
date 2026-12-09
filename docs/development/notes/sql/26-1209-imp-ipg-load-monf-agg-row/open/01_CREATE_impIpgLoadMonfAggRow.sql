/* C2 §6.6.9.5c — ags.impIpgLoadMonfAggRow (DEV / open)
   Staging строк cost ∈ AGG-окон. Без CREATE OR ALTER / DROP IF EXISTS.
   Note: chats/chat-plan/notes/26-1209-c2-ldm-agg-cost-b.md §8
*/
SET NOCOUNT ON;
GO

IF OBJECT_ID(N'ags.impIpgLoadMonfAggRow', N'U') IS NULL
BEGIN
    CREATE TABLE ags.impIpgLoadMonfAggRow (
        iilmarKey          int IDENTITY(1, 1) NOT NULL,
        iilmarMonf         int NOT NULL,
        iilmarAgg          int NOT NULL,
        iilmarExcelRow     int NOT NULL,
        iilmarName         nvarchar(512) NULL,
        iilmarCode         nvarchar(64) NULL,
        /* млн ₽, scale 8 (R-MONEY-AGG) */
        iilmarLimYear      decimal(23, 8) NULL,
        iilmarStcKey       int NULL,
        /* OK | NONE | AMBIGUOUS | FILTERED | WARN_FILTER */
        iilmarNameStatus   nvarchar(16) NOT NULL
            CONSTRAINT DF_impIpgLoadMonfAggRow_nameStatus DEFAULT (N'NONE'),
        /* OK | PENDING | MISSING */
        iilmarGridStatus   nvarchar(16) NOT NULL
            CONSTRAINT DF_impIpgLoadMonfAggRow_gridStatus DEFAULT (N'PENDING'),
        iilmarCreated      datetime NOT NULL
            CONSTRAINT DF_impIpgLoadMonfAggRow_created DEFAULT (GETDATE()),
        CONSTRAINT PK_impIpgLoadMonfAggRow PRIMARY KEY CLUSTERED (iilmarKey),
        CONSTRAINT FK_impIpgLoadMonfAggRow_monf FOREIGN KEY (iilmarMonf)
            REFERENCES ags.impIpgLoadMonf (iilmKey),
        CONSTRAINT FK_impIpgLoadMonfAggRow_agg FOREIGN KEY (iilmarAgg)
            REFERENCES ags.impIpgLoadMonfAgg (iilmaKey),
        CONSTRAINT UQ_impIpgLoadMonfAggRow_monf_excel UNIQUE (iilmarMonf, iilmarExcelRow),
        CONSTRAINT CK_impIpgLoadMonfAggRow_nameStatus CHECK (
            iilmarNameStatus IN (N'OK', N'NONE', N'AMBIGUOUS', N'FILTERED', N'WARN_FILTER')
        ),
        CONSTRAINT CK_impIpgLoadMonfAggRow_gridStatus CHECK (
            iilmarGridStatus IN (N'OK', N'PENDING', N'MISSING')
        )
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_impIpgLoadMonfAggRow_monf'
      AND object_id = OBJECT_ID(N'ags.impIpgLoadMonfAggRow')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_impIpgLoadMonfAggRow_monf
        ON ags.impIpgLoadMonfAggRow (iilmarMonf);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_impIpgLoadMonfAggRow_agg'
      AND object_id = OBJECT_ID(N'ags.impIpgLoadMonfAggRow')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_impIpgLoadMonfAggRow_agg
        ON ags.impIpgLoadMonfAggRow (iilmarAgg);
END
GO
