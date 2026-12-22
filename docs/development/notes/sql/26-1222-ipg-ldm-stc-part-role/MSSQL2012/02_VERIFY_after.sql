/* C2 §6.10.9.3.2c — проверка колонок после ALTER */
SET NOCOUNT ON;

SELECT COL_LENGTH(N'ags.ipgLdMStcPart', N'ildspLoadAll') AS loadAll_len,
       COL_LENGTH(N'ags.ipgLdMStcPartP', N'ildsppRole') AS role_len,
       COL_LENGTH(N'ags.ipgLdMStcPartP', N'ildsppParent') AS parent_len;

SELECT name FROM sys.check_constraints
 WHERE name = N'CK_ipgLdMStcPartP_role'
   AND parent_object_id = OBJECT_ID(N'ags.ipgLdMStcPartP');

SELECT ildspKey, ildspNm, ildspLoadAll FROM ags.ipgLdMStcPart ORDER BY ildspKey;
SELECT ildsppPart, ildsppStc, ildsppRole, ildsppParent
  FROM ags.ipgLdMStcPartP ORDER BY ildsppPart, ildsppStc;
