# DELETE legacy ipg 30 / 32 (DEV only)

**Дата:** 2026-12-17 · **БД:** `FishEye_prod_noM6` · **После accept** clean: ipg **33** / load **14** / UtPl **211** / monf **9**

| Файл | Назначение |
|------|------------|
| `01_DELETE_ipg32_DEV_ONLY.sql` | §3.8 smoke ipg32 + load13 |
| `02_DELETE_ipg30_DEV_ONLY.sql` | legacy «Корр. I пг.» ipg30 + load11 + UtPl/monf |

Порядок: **32 → 30**. Не трогает `cstAgPn`. Guards на clean-контур внутри скриптов.

**Применено:** 2026-12-17 (DBHub) — legacyIpg=0, ipg33/monf9 живы.
