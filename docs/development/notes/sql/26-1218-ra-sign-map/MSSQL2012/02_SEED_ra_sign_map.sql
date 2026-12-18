/* 26-1218 — seed ags.ra_sign_map (MSSQL 2012 / прод)
   Канонические признаки type=5. Идемпотентный MERGE по rsm_excel.
*/
SET NOCOUNT ON;
GO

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
GO
