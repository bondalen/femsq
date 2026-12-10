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
        /* AUTO | MANUAL — источник штампа stcKey (§6.6.9.7 override) */
        iilmarStcSource    nvarchar(8) NOT NULL
            CONSTRAINT DF_impIpgLoadMonfAggRow_stcSource DEFAULT (N'AUTO'),
        /* Авто-кандидат (до ручного выбора); NULL если авто не нашёл */
        iilmarStcAutoKey   int NULL,
        /* OK | NONE | AMBIGUOUS | FILTERED | WARN_FILTER */
        iilmarNameStatus   nvarchar(16) NOT NULL
            CONSTRAINT DF_impIpgLoadMonfAggRow_nameStatus DEFAULT (N'NONE'),
        /* MATCH|SHALLOWER|DEEPER|SIDE|HOLE|DUP|PENDING (+OK/MISSING legacy) */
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
            iilmarGridStatus IN (
                N'OK', N'MATCH', N'PENDING', N'MISSING',
                N'HOLE', N'SHALLOWER', N'DEEPER', N'SIDE', N'DUP'
            )
        ),
        CONSTRAINT CK_impIpgLoadMonfAggRow_stcSource CHECK (
            iilmarStcSource IN (N'AUTO', N'MANUAL')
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
