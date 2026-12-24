/* C2 §6.11.9.1 — инвентарь до ALTER AggRow (MSSQL 2012 / прод) */
SET NOCOUNT ON;

SELECT @@VERSION AS sql_version;

SELECT COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM01') AS m01_len,
       COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM12') AS m12_len,
       COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarRole') AS role_len;

SELECT COUNT(*) AS agg_rows_monf9,
       MIN(iilmarExcelRow) AS min_row,
       MAX(iilmarExcelRow) AS max_row
FROM ags.impIpgLoadMonfAggRow
WHERE iilmarMonf = 9;
