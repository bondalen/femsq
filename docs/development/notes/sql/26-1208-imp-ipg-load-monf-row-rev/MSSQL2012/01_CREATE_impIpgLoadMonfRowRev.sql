/* C2 §6.10 — ags.impIpgLoadMonfRowRev (MSSQL 2012)
   Хвост Parse «на проверку»: ∈ fSh, lim≠0, код не MASK и не пустой.
   Без CREATE OR ALTER / DROP IF EXISTS.
   Note: chats/chat-plan/notes/26-1203-c2-ldm-610-operator-ui-accept.md §4.5
*/
SET NOCOUNT ON;
GO

IF OBJECT_ID(N'ags.impIpgLoadMonfRowRev', N'U') IS NULL
BEGIN
    CREATE TABLE ags.impIpgLoadMonfRowRev (
        iilmrrKey        int IDENTITY(1, 1) NOT NULL,
        iilmrrMonf       int NOT NULL,
        iilmrrSh         int NOT NULL,
        iilmrrExcelRow   int NOT NULL,
        iilmrrCode       nvarchar(64) NULL,
        iilmrrName       nvarchar(512) NULL,
        /* меры (млн ₽, scale 8) — для просмотра; не MERGE */
        iilmrrLimYear    decimal(23, 8) NULL,
        iilmrrQ1         decimal(23, 8) NULL,
        iilmrrQ2         decimal(23, 8) NULL,
        iilmrrQ3         decimal(23, 8) NULL,
        iilmrrQ4         decimal(23, 8) NULL,
        iilmrrM01        decimal(23, 8) NULL,
        iilmrrM02        decimal(23, 8) NULL,
        iilmrrM03        decimal(23, 8) NULL,
        iilmrrM04        decimal(23, 8) NULL,
        iilmrrM05        decimal(23, 8) NULL,
        iilmrrM06        decimal(23, 8) NULL,
        iilmrrM07        decimal(23, 8) NULL,
        iilmrrM08        decimal(23, 8) NULL,
        iilmrrM09        decimal(23, 8) NULL,
        iilmrrM10        decimal(23, 8) NULL,
        iilmrrM11        decimal(23, 8) NULL,
        iilmrrM12        decimal(23, 8) NULL,
        /* OTHER_CODE | HDR_TOTAL | … */
        iilmrrReason     nvarchar(32) NOT NULL,
        iilmrrNote       nvarchar(500) NULL,
        iilmrrCreated    datetime NOT NULL
            CONSTRAINT DF_impIpgLoadMonfRowRev_created DEFAULT (GETDATE()),
        CONSTRAINT PK_impIpgLoadMonfRowRev PRIMARY KEY CLUSTERED (iilmrrKey),
        CONSTRAINT FK_impIpgLoadMonfRowRev_monf FOREIGN KEY (iilmrrMonf)
            REFERENCES ags.impIpgLoadMonf (iilmKey),
        CONSTRAINT FK_impIpgLoadMonfRowRev_sh FOREIGN KEY (iilmrrSh)
            REFERENCES ags.impIpgLoadMonfSh (iilmsKey),
        CONSTRAINT UQ_impIpgLoadMonfRowRev_monf_excel UNIQUE (iilmrrMonf, iilmrrExcelRow)
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_impIpgLoadMonfRowRev_sh'
      AND object_id = OBJECT_ID(N'ags.impIpgLoadMonfRowRev')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_impIpgLoadMonfRowRev_sh
        ON ags.impIpgLoadMonfRowRev (iilmrrSh);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_impIpgLoadMonfRowRev_monf'
      AND object_id = OBJECT_ID(N'ags.impIpgLoadMonfRowRev')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_impIpgLoadMonfRowRev_monf
        ON ags.impIpgLoadMonfRowRev (iilmrrMonf);
END
GO
