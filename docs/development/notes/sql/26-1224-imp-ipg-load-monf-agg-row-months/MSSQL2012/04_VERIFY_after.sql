/* C2 §6.11.9.1 — проверка колонок месяцев и роли AggRow */
SET NOCOUNT ON;

SELECT COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM01') AS m01_len,
       COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarM12') AS m12_len,
       COL_LENGTH(N'ags.impIpgLoadMonfAggRow', N'iilmarRole') AS role_len;

SELECT name
FROM sys.check_constraints
WHERE name = N'CK_impIpgLoadMonfAggRow_role'
  AND parent_object_id = OBJECT_ID(N'ags.impIpgLoadMonfAggRow');
