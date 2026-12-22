/* C2 §6.10.9.3.2c — инвентарь до ALTER (MSSQL 2012 / прод) */
SET NOCOUNT ON;

SELECT COL_LENGTH(N'ags.ipgLdMStcPart', N'ildspLoadAll') AS loadAll_len,
       COL_LENGTH(N'ags.ipgLdMStcPartP', N'ildsppRole') AS role_len,
       COL_LENGTH(N'ags.ipgLdMStcPartP', N'ildsppParent') AS parent_len;

SELECT ildspKey, ildspNm FROM ags.ipgLdMStcPart ORDER BY ildspKey;
SELECT ildsppPart, ildsppStc FROM ags.ipgLdMStcPartP ORDER BY ildsppPart, ildsppStc;
