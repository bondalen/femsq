# Coverage fail taxonomy — monf3 / 051- (снимок)

**Дата:** 2026-12-16 · **Monf:** 3 · **utPl:** 206 · **filter:** TRIPLET · **IPG:** 30  
**Цель фазы:** идентификация 100% причин «нет зачёта» (не требование sitePass=100%).  
**Связь:** план C2 §6.11 · [611 coverage](./26-1203-c2-ldm-611-coverage-rslt.md) · [ADR 015](../../../../../project/decisions/015-ldm-scheme-split-coverage-agsh.md) · [scheme-split](./26-1216-c2-ldm-scheme-split.md)

**Обновление 2026-12-16 (после §6.11.7 + вердикты):** split 2384/2669 · Apply 414/414 · EPS/CM fix · N_excel зафиксирован.  
**Обновление 2026-12-16 (0.16.140):** API/UI эмит `failClass` + контур `inExcel` / `excelRowCount` / `excelSitePassCount`; toggle «Контур Excel (N_excel)» на зерне покрытия.  
**Обновление 2026-12-16 (0.16.141):** `SM_NULL` → явный класс **`PASSPORT`** + `excelPassportCount`; в UI колонка «passport»; Sm заполняется через вкладку «Паспорта» (accept lim), не автоматом.  
**Re-verify 2026-12-17 (§6.11.4.1 ✅, JAR 421):** monf3 GQL — excelRow **414** · excelSitePass **393** · excelPassport **18** · GIP×**3** · unexpected failClass=0 · stubAfterPlan=0 · 2384/2669 схемы 1+2 sitePass.

---

## 1. Зерно: `ipgPn` ≡ `cstAgPn + схема`

| Проверка | Результат |
|----------|-----------|
| UK БД | `Ipg_CstAgPn_Sh_Unique` = `(ipgpIpg, ipgpCstAgPn, ipgpSh)` |
| ipg=30 / 051- | **N_A = 478** ipgPn (после split +2 ID) |
| **N_excel** | **414** = ROOT monf3 (code×scheme) ∩ ipgPn — контур приёмки Excel |
| Покрытие GQL | одна строка = один `ipgpKey` (включает схему) |

**Ограничения:**

1. Один **код** может иметь **2+** `ipgPn` (разные `ipgpSh`). Зачёт — **по каждому** `ipgpKey`.
2. В Excel LdM monf3 две схемы только у **2** кодов (`2384`, `2669`); после §6.11.7 у них два `ipgPn`, Sm≡UtPlLim, sitePass.
3. **N_excel** (контур): зачёт только по `(code, scheme)` из ROOT Excel. **N_A** (вариант A) = все `ipgPn` префикса — даёт MISS_SIBLING / MISS_ALONE как «шум ИП».
4. UtPlP/LmMn → `ipgpKey`. Фильтр PART не меняет N.
5. Покрытие агент×схема — §6.11.6 ✅.

---

## 2. Снимок N / P / F (051-, TRIPLET) — после split/Apply

| | Count | %N_A | Примечание |
|--|------:|----:|------------|
| **N_A** | **478** | 100% | вариант A |
| **N_excel** | **414** | — | ROOT ∩ ipgPn |
| **P** sitePass (GQL) | **~411–412** | ~86% | +EPS после ε_q / UPDATE lim |
| **F** нет зачёта (классы ниже) | **~66→65** | ~14% | |

Full IPG (вне 051-): rowCount GQL **665** / covered **433** / stubAfterPlan **0**.

---

## 3. Разложение F и **закрытые вердикты**

| Класс | Count | Вердикт | Смысл |
|-------|------:|---------|--------|
| `MISS_ALONE` | **31** | **ACCEPT** | нет UtPlP; **0/31 в Excel ROOT** → только N_A, не дыра LdM |
| `MISS_SIBLING_PASS` | **14** | **ACCEPT** | схема в ИП без окна в Excel; сиблинг pass (было 32 до split) |
| `PASSPORT` (бывш. SM_NULL) | **18** | **ACCEPT (passport)** | UtPl есть, `ipgpSmTtl` null — корзина 2 / Sm ИП пуст; lim записан; sitePass нет до accept lim на «Паспортах» |
| `GIP` | **3** | **ACCEPT** | Sm≪Excel lim; T+; без silent fix Sm (0618, 0961, 1182) |
| `EPS` | **1** | **FIXED** | 7235: lim `…00002` → UPDATE `1301.585`; coverage `exactEqual` допускает \|δ\|≤ε_q |
| `CM` | **1 plPn** | **FIXED** | 12721 / `051-2001179`: stale **195** после ALL→TRIPLET (в Excel PART только 172/187); purge + Apply cleanup |

**Сумма «ожидаемых» fail на N_A:** MISS_ALONE+MISS_SIBLING+PASSPORT+GIP ≈ **66** (не баг Parse/Apply).  
**На N_excel:** целевой fail ≈ GIP×3 + PASSPORT×18 — MISS_* исчезают.

### 3.1 GIP (карточки) — ACCEPT

| Код | ipgpKey | Sm | Excel/UtPl lim | Вердикт |
|-----|--------:|---:|---------------:|---------|
| 051-2000618 | 14306 | 78.79 | 195.2 | **ACCEPT** — план ≫ Sm ИП |
| 051-2000961 | 13923 | 42224.25 | 121164.4 | **ACCEPT** |
| 051-2001182 | 13944 | 4293.88 | 12375.77 | **ACCEPT** |

### 3.2 EPS — FIXED

| Код | было | стало |
|-----|------|-------|
| 051-2007235 | lim 1301.58500002 | lim **1301.585**; sitePass через ε_q на read |

### 3.3 CM — FIXED

| plPn | код | факт | Фикс |
|-----:|-----|------|------|
| 12721 | 051-2001179 | m=12 @212=0.41208 · stale 195=1289.19 | DELETE 195; Apply: purge вне фильтра + stale PART не из bulk |

Код: `IpgUtPlDao.deleteLmMnOutsideKeepStc` · `ImpIpgLoadMonfApplyService` после bulk.

---

## 4. Картина после вердиктов

```
N_A     = 478   (все ipgPn 051-)
N_excel = 414   (ROOT Excel ∩ ipgPn)  ← контур приёмки
P       ≈ 412   sitePass на N_A
F_expect≈  66   ACCEPT: MISS_* + PASSPORT + GIP
EXCEL/BUG доказанный = 0
EPS/CM  = FIXED
```

---

## 5. Next

1. ~~UI эмит failClass + контур N_excel~~ ✅ 0.16.140.  
2. ~~Явный статус passport (SM_NULL→PASSPORT)~~ ✅ 0.16.141 (`excelPassportCount`; Sm — через accept lim «Паспорта»).  
3. ~~**6.6.9.9** явные колонки~~ ✅ ADR 016. Отложено: multi-Monf lim · авто-Sm.  
4. ~~**6.11.4.1** re-verify N_excel~~ ✅ 2026-12-17 (414/393/18/GIP3).  
5. ~~**6.11.4.2** sync notes~~ ✅ 2026-12-17 (coverage-rslt критерии + UI Покрытие).  
6. ~~**6.11.4.3–.4** smoke 014 + multi-Monf switch~~ ✅ 2026-12-17 (monf2 N_excel 6/6 · monf3 414; полная multi-Monf lim отложена). Next: **6.10.7** / **6.10.9.0**.

§6.11.6 GrAgSh ✅ · §6.11.7 split ✅ · taxonomy вердикты ✅ (2026-12-16).
