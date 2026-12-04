/* C2 §6.13.3 — ipgLdMStcPart + PartP (MSSQL 2012 / прод)
   Справочник профилей PART stCost для LdM (выше файла Monf).
*/
SET NOCOUNT ON;
GO

IF OBJECT_ID(N'ags.ipgLdMStcPart', N'U') IS NULL
BEGIN
    CREATE TABLE ags.ipgLdMStcPart (
        ildspKey     int IDENTITY(1, 1) NOT NULL,
        ildspNm      nvarchar(255) NOT NULL,
        ildspNote    nvarchar(512) NULL,
        ildspCreated datetime NOT NULL CONSTRAINT DF_ipgLdMStcPart_created DEFAULT (GETDATE()),
        CONSTRAINT PK_ipgLdMStcPart PRIMARY KEY CLUSTERED (ildspKey)
    );
END
GO

IF OBJECT_ID(N'ags.ipgLdMStcPartP', N'U') IS NULL
BEGIN
    CREATE TABLE ags.ipgLdMStcPartP (
        ildsppKey  int IDENTITY(1, 1) NOT NULL,
        ildsppPart int NOT NULL,
        ildsppStc  int NOT NULL,
        CONSTRAINT PK_ipgLdMStcPartP PRIMARY KEY CLUSTERED (ildsppKey),
        CONSTRAINT UQ_ipgLdMStcPartP_part_stc UNIQUE (ildsppPart, ildsppStc),
        CONSTRAINT FK_ipgLdMStcPartP_part FOREIGN KEY (ildsppPart)
            REFERENCES ags.ipgLdMStcPart (ildspKey)
    );
END
GO
