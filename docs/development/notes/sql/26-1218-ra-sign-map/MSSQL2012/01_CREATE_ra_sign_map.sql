/* 26-1218 — ags.ra_sign_map (MSSQL 2012 / прод)
   Справочник Excel «Признак» → доменный ra_type / роль RA|RC (type=5).
*/
SET NOCOUNT ON;
GO

IF OBJECT_ID(N'ags.ra_sign_map', N'U') IS NULL
BEGIN
    CREATE TABLE ags.ra_sign_map (
        rsm_key    int IDENTITY(1, 1) NOT NULL,
        rsm_excel  nvarchar(64) NOT NULL,
        rsm_domain nvarchar(64) NULL,
        rsm_kind   nvarchar(8) NOT NULL,
        rsm_note   nvarchar(256) NULL,
        CONSTRAINT PK_ra_sign_map PRIMARY KEY CLUSTERED (rsm_key),
        CONSTRAINT UQ_ra_sign_map_excel UNIQUE (rsm_excel),
        CONSTRAINT CK_ra_sign_map_kind CHECK (rsm_kind IN (N'RA', N'RC'))
    );
END
GO
