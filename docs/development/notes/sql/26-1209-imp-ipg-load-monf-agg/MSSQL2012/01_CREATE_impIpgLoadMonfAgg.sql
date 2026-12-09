/* C2 §6.6.9.1 — ags.impIpgLoadMonfAgg (MSSQL 2012)
   AGG-окна cost под Monf. Без CREATE OR ALTER / DROP IF EXISTS.
   Note: chats/chat-plan/notes/26-1209-c2-ldm-agg-cost-b.md
*/
SET NOCOUNT ON;
GO

IF OBJECT_ID(N'ags.impIpgLoadMonfAgg', N'U') IS NULL
BEGIN
    CREATE TABLE ags.impIpgLoadMonfAgg (
        iilmaKey       int IDENTITY(1, 1) NOT NULL,
        iilmaMonf      int NOT NULL,
        /* NULL = общий блок агента; иначе схема ipgSh */
        iilmaScheme    int NULL,
        iilmaNum       int NOT NULL
            CONSTRAINT DF_impIpgLoadMonfAgg_num DEFAULT (1),
        iilmaStart     int NOT NULL,
        iilmaEnd       int NOT NULL,
        iilmaNote      nvarchar(500) NULL,
        iilmaCreated   datetime NOT NULL
            CONSTRAINT DF_impIpgLoadMonfAgg_created DEFAULT (GETDATE()),
        CONSTRAINT PK_impIpgLoadMonfAgg PRIMARY KEY CLUSTERED (iilmaKey),
        CONSTRAINT FK_impIpgLoadMonfAgg_monf FOREIGN KEY (iilmaMonf)
            REFERENCES ags.impIpgLoadMonf (iilmKey),
        CONSTRAINT FK_impIpgLoadMonfAgg_scheme FOREIGN KEY (iilmaScheme)
            REFERENCES ags.ipgSh (ipgsKey),
        CONSTRAINT CK_impIpgLoadMonfAgg_rows CHECK (iilmaEnd >= iilmaStart)
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_impIpgLoadMonfAgg_monf'
      AND object_id = OBJECT_ID(N'ags.impIpgLoadMonfAgg')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_impIpgLoadMonfAgg_monf
        ON ags.impIpgLoadMonfAgg (iilmaMonf);
END
GO
