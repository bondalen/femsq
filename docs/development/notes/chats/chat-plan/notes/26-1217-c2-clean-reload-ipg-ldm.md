# C2 — чистый контур ИП + LdM с нуля (UI), затем delete ipg 30/32

**Дата:** 2026-12-17 · **Задача:** 0081 · **План:** [chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md)  
**Статус:** ✅ **completed** (A–C + E + F) · D monf014 — отложен (опц.)  
**lastUpdated:** 2026-12-21  
**JAR:** `0.1.0.422-SNAPSHOT` · БД `FishEye_prod_noM6@10.7.0.3` · машина **asus-kubuntu**

## Зачем

После §3.8 / §6.11.4 эталон money на **ipg 32** (smNull=0), а рабочий monf3 сидел на **legacy ipg 30** (18× PASSPORT dual-empty). Нужен **новый** контур с нуля через UI; 30/32 удалены **после accept**.

## Критерии accept

| # | Критерий | Итог |
|---|----------|------|
| B | Новая ИП: `smNull=0`; empty-drop; ≈573 пунктов; **051-2000812** — один денежный `ipgPn` | ✅ |
| C | monf051: Apply/Compare OK; Покрытие; PASSPORT legacy×18 **не** dual-empty | ✅ PASSPORT=0 |
| E | ipg **30** и **32** + производные удалены | ✅ SQL+UI |
| F | Docs синхронизированы | ✅ |

**014 smoke** — опционально; по умолчанию **не** делали в этом чате.

## Образцы Excel (шара)

| Роль | Путь |
|------|------|
| ИП | `/mnt/nb-win-share/femsq/excel/2026-1120/ipg-sql-load/sql_iii.xlsx` |
| LdM 051 | `/mnt/nb-win-share/femsq/excel/2026-1127/ipg-utpl-26-III/051_2026-3 пол_Распределени_sql.xlsx` (лист **Свод**) |
| LdM 014 (опц.) | `…/014_2026-3_ГИнформ_План освоени.xlsx` |

## Эталон (после delete)

| Артефакт | ID / UI |
|----------|---------|
| ИП | **33** · 2026 **№6** «Корр. I пг. clean 2026-12-17» · **smNull=0** · pn **575** после снятия 32 фантомов 051- (было 607) |
| Load | **14** · sql_iii clean 2026-12-17 |
| UtPl 051 | **211** · «LdM smoke 051 clean» · ag=1 |
| monf 051 | **9** · Excel `2026-1127/…/051_…_sql.xlsx` · Свод · TRIPLET · Sh ID/AD как monf3 |

**Явно:** №4/№5 legacy сняты; эталон — **ipgKey=33**.

## Метрики clean (accept)

| Шаг | Факт |
|-----|------|
| ИП Apply | applied **573** · skippedEmpty **90** · errors **0** · ready · **0812** → ipgpKey **16060** Sm=0.471 sh=1 (один) |
| STI | Reconcile оставил 12 open vs load13; **скопированы sti load13→14** (rowNo) → 2-й Apply — **caveat** для повторов без prev-STI |
| Parse monf9 | **4590** строк |
| Apply monf9 | **415/415** |
| Compare | lim **415/415** · PART **743/744** · C-m **415/415** |
| Покрытие N_excel | **415/415** sitePass (после §6.6.9.13.6: Prep→корз.2→accept lim 7235→Apply) · **PASSPORT=0** |

**Было DELTA_OTHER×1** (`051-2007235`, δ=2·ε_q) из-за unique-bypass при lim≠Sm; закрыто матчем δ=0 + accept-lim оператора.

**Вывод (2026-12-18):** впервые в треке C2 — **полная** загрузка помесячного 051- на контуре N_excel и **0** ipgPn «без зачёта» (sitePass **415/415**, PASSPORT=0). Legacy PASSPORT×18 **не** воспроизводятся.

## Слои 051- (load14 / ipg33 / monf9) — эталон счёта

Excel ИП **не путать** с `COUNT(ipgPn)` после LdM.

| Слой | Число | Формула / смысл |
|------|------:|-----------------|
| L-строки Excel ИП `051-` | **476** | 412 код×1 + 32 код×2 |
| уникальных кодов в Excel | **444** | 412 + 32 |
| empty-drop (§3.8, lim пусто/0) | **−31** | все из once |
| стройки в ИП после apply | **413** | (412−31) + 32 = 381 + 32 |
| scheme-split LdM (ИД+АД) | **+2** | `2384`, `2669` (Sm разный) |
| **эталон `ipgPn` / N_excel** | **415** | 413 + 2 |
| факт `ipgPn` в БД | **415** | после **6.10.9.1** (было 447 = 415 + 32 фантома) |

**Фантомы (32):** на clean после apply+LdM excel-twice коды имели **оба** `ipgpSh` 1 и 2 с **одинаковым** Sm. **6.10.9.1 ✅:** retarget + cleanup — [61091](./26-1221-c2-ldm-61091-phantom-fix.md) · [инвентарь](./26-1221-c2-ldm-61090-tails-inventory.md).

## Legacy (удалены в E)

| Объект | ID (было) |
|--------|-----------|
| ИП | **30** = 2026 №4 «Корр. I пг.» · **32** = 2026 №5 «§3.8 smoke» |
| Loads | **11** (→30) · **13** (→32) |
| UtPl на 30 | **205** (014), **206** (051), **208–210** |
| monf | **2**→209 · **3**→206 · **6**→208 · **7**→205 · **8**→210 |

SQL: [`docs/development/notes/sql/26-1217-c2-clean-reload-delete-ipg30-32/`](../../../sql/26-1217-c2-clean-reload-delete-ipg30-32/) — `01` (32) → `02` (30). `cstAgPn` не трогали.

### Post-delete verify

- SQL: `ipg` 30/32 отсутствуют; load 11/13 нет; monf 2/3/6/7/8 нет; **33 / 14 / 211 / 9** живы; smNull33=0.
- UI карусель: **2026 №6** clean виден; **2026 №4/№5** нет (чужой «№4» — 2022 год).

## Ход

| Шаг | Статус | Факт |
|-----|--------|------|
| A.1 Окружение | ✅ | asus-kubuntu · DBHub · SQL 10.7.0.3:1433 · Boot 421 · mcp DSN=noM6 |
| A.2 Note + план | ✅ | 0.16.153 → 0.16.154 |
| A.3 DELETE dry-run | ✅ | затем исполнено в E |
| B ИП UI | ✅ | ipg**33** · load**14** · §3.8 smNull=0 |
| C UtPl+monf051 | ✅ | UtPl**211** · monf**9** · N_excel 415 · PASSPORT=0 |
| D monf014 (опц.) | ☐ | отложено |
| E delete 30/32 | ✅ | SQL 01→02; UI OK |
| F docs | ✅ | plan/journal/note/sql |

## Ссылки

- §3.8: [26-1216-c2-o1-ipg-excel-to-db.md](./26-1216-c2-o1-ipg-excel-to-db.md)
- taxonomy: [26-1216-c2-ldm-coverage-fail-taxonomy.md](./26-1216-c2-ldm-coverage-fail-taxonomy.md)
- coverage: [26-1203-c2-ldm-611-coverage-rslt.md](./26-1203-c2-ldm-611-coverage-rslt.md)
- monf2 e2e: [26-1216-c2-ldm-61065-monf2-e2e.md](./26-1216-c2-ldm-61065-monf2-e2e.md)
