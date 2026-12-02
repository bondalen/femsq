/* C2 §6.6.3 — ags.impIpgLoadMonfRow (MSSQL 2012)
   Строки импорта ∈ fSh; stamps ProgPrep A–H; суммы MVP @212.
   Без CREATE OR ALTER / DROP IF EXISTS.
   Note: chats/chat-plan/notes/26-1202-c2-ldm-table-to-db.md
*/
SET NOCOUNT ON;
GO

IF OBJECT_ID(N'ags.impIpgLoadMonfRow', N'U') IS NULL
BEGIN
    CREATE TABLE ags.impIpgLoadMonfRow (
        iilmrKey         int IDENTITY(1, 1) NOT NULL,
        iilmrMonf        int NOT NULL,
        iilmrSh          int NOT NULL,
        iilmrExcelRow    int NOT NULL,
        iilmrCode        nvarchar(64) NULL,
        iilmrName        nvarchar(512) NULL,
        /* меры (млн ₽, scale 8) — корень @212 MVP */
        iilmrLimYear     decimal(23, 8) NULL,
        iilmrQ1          decimal(23, 8) NULL,
        iilmrQ2          decimal(23, 8) NULL,
        iilmrQ3          decimal(23, 8) NULL,
        iilmrQ4          decimal(23, 8) NULL,
        iilmrM01         decimal(23, 8) NULL,
        iilmrM02         decimal(23, 8) NULL,
        iilmrM03         decimal(23, 8) NULL,
        iilmrM04         decimal(23, 8) NULL,
        iilmrM05         decimal(23, 8) NULL,
        iilmrM06         decimal(23, 8) NULL,
        iilmrM07         decimal(23, 8) NULL,
        iilmrM08         decimal(23, 8) NULL,
        iilmrM09         decimal(23, 8) NULL,
        iilmrM10         decimal(23, 8) NULL,
        iilmrM11         decimal(23, 8) NULL,
        iilmrM12         decimal(23, 8) NULL,
        /* stamps ProgPrep (без FK — заполняются пакетом) */
        iilmrCstAgPn     int NULL,
        iilmrStcKey      int NULL,
        iilmrIpgPn       int NULL,
        iilmrOgKey       int NULL,
        /* ROOT | COST | OTHER | SKIP */
        iilmrRole        nvarchar(16) NULL,
        /* G: слияние двоящур → носитель */
        iilmrMergedInto  int NULL,
        /* H: A-hard — не MERGE */
        iilmrBlockHard   bit NOT NULL
            CONSTRAINT DF_impIpgLoadMonfRow_blockHard DEFAULT (0),
        /* задел блока стройки Access Start..End */
        iilmrBlockStart  int NULL,
        iilmrBlockEnd    int NULL,
        iilmrNote        nvarchar(500) NULL,
        iilmrCreated     datetime NOT NULL
            CONSTRAINT DF_impIpgLoadMonfRow_created DEFAULT (GETDATE()),
        CONSTRAINT PK_impIpgLoadMonfRow PRIMARY KEY CLUSTERED (iilmrKey),
        CONSTRAINT FK_impIpgLoadMonfRow_monf FOREIGN KEY (iilmrMonf)
            REFERENCES ags.impIpgLoadMonf (iilmKey),
        CONSTRAINT FK_impIpgLoadMonfRow_sh FOREIGN KEY (iilmrSh)
            REFERENCES ags.impIpgLoadMonfSh (iilmsKey),
        CONSTRAINT UQ_impIpgLoadMonfRow_monf_excel UNIQUE (iilmrMonf, iilmrExcelRow)
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_impIpgLoadMonfRow_sh' AND object_id = OBJECT_ID(N'ags.impIpgLoadMonfRow')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_impIpgLoadMonfRow_sh
        ON ags.impIpgLoadMonfRow (iilmrSh);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_impIpgLoadMonfRow_ipgpn' AND object_id = OBJECT_ID(N'ags.impIpgLoadMonfRow')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_impIpgLoadMonfRow_ipgpn
        ON ags.impIpgLoadMonfRow (iilmrIpgPn);
END
GO
