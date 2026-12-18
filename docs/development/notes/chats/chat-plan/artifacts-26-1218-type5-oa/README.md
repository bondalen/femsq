# Артефакты 0098 / plan 26-1218 type5 forever-NEW

| Файл | Назначение |
|------|------------|
| `2026_OA_mini_r15300.xlsx` | Мини-свод для FEMSQ type=5 (лист `Отчеты` + `mini_map` + `README`) |
| `2026_OA_mini_r15300.sha256.json` | sha256 и карта source→mini rows |
| `ssms-prod-ra-nck26.sql` | §3.2 SSMS readonly: `-22`/`-21`, резолв og/cstap, unique |
| `log-harvest-prod-156.md` | §3.1 рецепт среза лога JAR 156 |
| `gap-156-vs-head.md` | §3.3 gap AllAgentsReconcileService 156↔HEAD |
| `rca-forever-new.md` | §4.1 RCA + приоритет фикса |

**Копия пакета улик:** `~/Downloads/продОбмен/26-12/26-1218_09-32/в_Прод/`  
**AES-zip (канал продОбмен):** `26-1218_11-46_в_Прод_TYPE5_OA_0098.zip` (+ `.sha256`) — 4 файла улик, AES-256

**Проблема:** source Excel row **15300** = mini row **7** = `НСК26-3000860-22` (ГД Ноябрьск).  
**Контроль:** source **13963** = mini row **3** = `НСК26-3000860-21`.  
**Пароль полного свода:** `303` (не нужен для мини-xlsx).

**DEV-ориентир ключей (noM6 after apply):** `-22` → ra_key=130639, period=232, cac=4469, og=5.  
**ОА прочие (тест 4.3):** mini row 10 = `ИРП26-2000714-22` / ra_key=129935; бэкап xlsx `2026_OA_mini_r15300.before-oa-prochie.xlsx`; откат RA `rollback-mini-ra-2026-12-18.sql`.  
**Вечный CHANGED «ОА прочие»:** Excel `ОА прочие` ↔ домен `ОА, прочие` — нужен `mapToDomainRaType` в `isSameAsSource` (JAR ≥422).
