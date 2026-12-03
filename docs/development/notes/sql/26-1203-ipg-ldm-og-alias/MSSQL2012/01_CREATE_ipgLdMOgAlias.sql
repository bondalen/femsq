/* C2 §6.9.3.2 — ipgLdMOgAlias (MSSQL 2012 / прод)
   Алиасы филиалов LdM в зоне агента. UNIQUE (ildaAg, ildaAlias).
*/
SET NOCOUNT ON;
GO

IF OBJECT_ID(N'ags.ipgLdMOgAlias', N'U') IS NULL
BEGIN
    CREATE TABLE ags.ipgLdMOgAlias (
        ildaKey   int IDENTITY(1, 1) NOT NULL,
        ildaAg    int NOT NULL,
        ildaAlias nvarchar(255) NOT NULL,
        ildaOg    int NOT NULL,
        ildaNote  nvarchar(512) NULL,
        ildaCreated datetime NOT NULL CONSTRAINT DF_ipgLdMOgAlias_created DEFAULT (GETDATE()),
        CONSTRAINT PK_ipgLdMOgAlias PRIMARY KEY CLUSTERED (ildaKey),
        CONSTRAINT UQ_ipgLdMOgAlias_ag_alias UNIQUE (ildaAg, ildaAlias),
        CONSTRAINT FK_ipgLdMOgAlias_ag FOREIGN KEY (ildaAg) REFERENCES ags.ogAg (ogaKey),
        CONSTRAINT FK_ipgLdMOgAlias_og FOREIGN KEY (ildaOg) REFERENCES ags.og (ogKey)
    );
END
GO
