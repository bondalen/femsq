/* C2 §6.6.3 — ags.impIpgLoadMonfSh (DEV / open)
   Диапазоны схем (АД/ИД) под Monf. Без CREATE OR ALTER / DROP IF EXISTS.
   Note: chats/chat-plan/notes/26-1202-c2-ldm-table-to-db.md
*/
SET NOCOUNT ON;
GO

IF OBJECT_ID(N'ags.impIpgLoadMonfSh', N'U') IS NULL
BEGIN
    CREATE TABLE ags.impIpgLoadMonfSh (
        iilmsKey       int IDENTITY(1, 1) NOT NULL,
        iilmsMonf      int NOT NULL,
        iilmsScheme    int NOT NULL,
        iilmsNum       int NOT NULL
            CONSTRAINT DF_impIpgLoadMonfSh_num DEFAULT (1),
        iilmsStart     int NOT NULL,
        iilmsEnd       int NOT NULL,
        iilmsNote      nvarchar(500) NULL,
        iilmsCreated   datetime NOT NULL
            CONSTRAINT DF_impIpgLoadMonfSh_created DEFAULT (GETDATE()),
        CONSTRAINT PK_impIpgLoadMonfSh PRIMARY KEY CLUSTERED (iilmsKey),
        CONSTRAINT FK_impIpgLoadMonfSh_monf FOREIGN KEY (iilmsMonf)
            REFERENCES ags.impIpgLoadMonf (iilmKey),
        CONSTRAINT FK_impIpgLoadMonfSh_scheme FOREIGN KEY (iilmsScheme)
            REFERENCES ags.ipgSh (ipgsKey),
        CONSTRAINT CK_impIpgLoadMonfSh_rows CHECK (iilmsEnd >= iilmsStart)
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_impIpgLoadMonfSh_monf' AND object_id = OBJECT_ID(N'ags.impIpgLoadMonfSh')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_impIpgLoadMonfSh_monf
        ON ags.impIpgLoadMonfSh (iilmsMonf);
END
GO
