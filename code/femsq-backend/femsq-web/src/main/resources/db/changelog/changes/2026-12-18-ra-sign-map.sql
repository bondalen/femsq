--liquibase formatted sql

--changeset femsq:2026-12-18-ra-sign-map-table runOnChange:false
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
END;

--changeset femsq:2026-12-18-ra-sign-map-seed runOnChange:false
MERGE ags.ra_sign_map AS t
USING (
    SELECT N'ОА' AS rsm_excel, N'ОА' AS rsm_domain, N'RA' AS rsm_kind,
           N'Капитальный отчёт агента' AS rsm_note
    UNION ALL
    SELECT N'ОА прочие', N'ОА, прочие', N'RA',
           N'Некапитальный ОА; Excel без запятой → домен с запятой'
    UNION ALL
    SELECT N'ОА изм', NULL, N'RC',
           N'Изменение к базе; ra_type берётся у связанного ra'
) AS s
ON t.rsm_excel = s.rsm_excel
WHEN MATCHED THEN
    UPDATE SET
        t.rsm_domain = s.rsm_domain,
        t.rsm_kind = s.rsm_kind,
        t.rsm_note = s.rsm_note
WHEN NOT MATCHED THEN
    INSERT (rsm_excel, rsm_domain, rsm_kind, rsm_note)
    VALUES (s.rsm_excel, s.rsm_domain, s.rsm_kind, s.rsm_note);
