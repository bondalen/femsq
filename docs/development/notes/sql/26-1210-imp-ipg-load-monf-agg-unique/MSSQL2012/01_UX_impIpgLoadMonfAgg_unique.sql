-- Unique AGG windows: one agent-wide (scheme NULL) + one per scheme per Monf
-- Prod FishEye / SQL Server 2012 SP4
USE FishEye;
GO

IF EXISTS (
  SELECT 1 FROM sys.indexes
  WHERE name = N'UX_impIpgLoadMonfAgg_monf_agent'
    AND object_id = OBJECT_ID(N'ags.impIpgLoadMonfAgg')
)
  DROP INDEX UX_impIpgLoadMonfAgg_monf_agent ON ags.impIpgLoadMonfAgg;
GO

CREATE UNIQUE NONCLUSTERED INDEX UX_impIpgLoadMonfAgg_monf_agent
  ON ags.impIpgLoadMonfAgg (iilmaMonf)
  WHERE iilmaScheme IS NULL;
GO

IF EXISTS (
  SELECT 1 FROM sys.indexes
  WHERE name = N'UX_impIpgLoadMonfAgg_monf_scheme'
    AND object_id = OBJECT_ID(N'ags.impIpgLoadMonfAgg')
)
  DROP INDEX UX_impIpgLoadMonfAgg_monf_scheme ON ags.impIpgLoadMonfAgg;
GO

CREATE UNIQUE NONCLUSTERED INDEX UX_impIpgLoadMonfAgg_monf_scheme
  ON ags.impIpgLoadMonfAgg (iilmaMonf, iilmaScheme)
  WHERE iilmaScheme IS NOT NULL;
GO
