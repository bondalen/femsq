-- =============================================================================
-- 0098 откат после UI-теста мини-файла (FishEye_prod_noM6)
-- Снимок до apply 2026-12-18 ~13:04. Восстанавливает атрибуты известных ra_key.
-- НЕ удаляет строки, созданные apply как NEW (их перечислить отдельно при необходимости).
-- =============================================================================
SET NOCOUNT ON;
SET XACT_ABORT ON;
BEGIN TRANSACTION;

UPDATE ags.ra SET ra_type=N'ОА', ra_org_sender=177, ra_cac=4313,
  ra_arrived=N'29/8/2/03-5945-ГС', ra_arrived_date='2026-12-16', ra_arrived_dateFact='2026-12-16',
  ra_returned=NULL, ra_returned_date=NULL, ra_returnedReason=NULL,
  ra_sent=N'2070', ra_sent_date='2026-12-16'
WHERE ra_key=130638 AND LTRIM(RTRIM(ra_num))=N'ГС26-2007098-7';

UPDATE ags.ra SET ra_type=N'ОА', ra_org_sender=179, ra_cac=1507,
  ra_arrived=N'09/01/02/02-21343', ra_arrived_date='2026-12-16', ra_arrived_dateFact='2026-12-16',
  ra_returned=NULL, ra_returned_date=NULL, ra_returnedReason=NULL,
  ra_sent=N'СЗ-02/2-2083', ra_sent_date='2026-12-17'
WHERE ra_key=130640 AND LTRIM(RTRIM(ra_num))=N'ИР26-2000714-47/2';

UPDATE ags.ra SET ra_type=N'ОА, прочие', ra_org_sender=179, ra_cac=1507,
  ra_arrived=N'09/01/02/02-19211', ra_arrived_date='2026-11-18', ra_arrived_dateFact='2026-11-18',
  ra_returned=NULL, ra_returned_date=NULL, ra_returnedReason=NULL,
  ra_sent=NULL, ra_sent_date=NULL
WHERE ra_key=129935 AND LTRIM(RTRIM(ra_num))=N'ИРП26-2000714-22';

UPDATE ags.ra SET ra_type=N'ОА', ra_org_sender=5, ra_cac=4469,
  ra_arrived=N'32/908-32', ra_arrived_date='2026-02-02', ra_arrived_dateFact='2026-02-02',
  ra_returned=NULL, ra_returned_date=NULL, ra_returnedReason=NULL,
  ra_sent=N'СЗ-02/2-191', ra_sent_date='2026-02-03'
WHERE ra_key=130636 AND LTRIM(RTRIM(ra_num))=N'НСК26-3000860-1';

UPDATE ags.ra SET ra_type=N'ОА', ra_org_sender=5, ra_cac=4469,
  ra_arrived=N'32/11008-03-06', ra_arrived_date='2026-12-03', ra_arrived_dateFact='2026-12-04',
  ra_returned=NULL, ra_returned_date=NULL, ra_returnedReason=NULL,
  ra_sent=N'СЗ-02/2-1917', ra_sent_date='2026-12-09'
WHERE ra_key=130637 AND LTRIM(RTRIM(ra_num))=N'НСК26-3000860-21';

UPDATE ags.ra SET ra_type=N'ОА', ra_org_sender=5, ra_cac=4469,
  ra_arrived=N'32/11477-03-06', ra_arrived_date='2026-12-16', ra_arrived_dateFact='2026-12-16',
  ra_returned=NULL, ra_returned_date=NULL, ra_returnedReason=NULL,
  ra_sent=N'СЗ-02/2-2086', ra_sent_date='2026-12-17'
WHERE ra_key=130639 AND LTRIM(RTRIM(ra_num))=N'НСК26-3000860-22';

SELECT ra_key, ra_num, ra_type, ra_org_sender, ra_cac FROM ags.ra
WHERE ra_key IN (130638,130640,129935,130636,130637,130639)
ORDER BY ra_key;

COMMIT TRANSACTION;
-- ROLLBACK TRANSACTION;
