# §6.6.10 — Perf Apply: batch LmMn / одна JDBC-сессия

**Дата:** 2026-12-14 · **План:** [chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md) · **Триггер:** UI full-cycle [66912](./26-1211-c2-ldm-66912-ui-full-cycle-smoke.md) — Apply ~31м abort  
**Статус:** ✅ закрыт

---

## 1. Проблема

`JdbcIpgUtPlDao.upsertLmMnCell` открывал `connectionFactory.createConnection()` **на каждую ячейку** (месяц × stCost).  
Apply monf3: ~413 writers @212 + PART × до 12 месяцев → тысячи RTT к `10.7.0.3` (WireGuard).

---

## 2. Решение

| Шаг | Суть | Итог |
|-----|------|------|
| **6.6.10.1** | `replaceLmMnMonthSeries` (DELETE plPn+stc + batch INSERT) · `writeMonthsAtStc` (ensure + series [+ sync wide@212]) на **одной** Connection | ✅ |
| **6.6.10.2** | `applyTotalMonths212` / `applyMonthsAtStc` → `writeMonthsAtStc` | ✅ |
| **6.6.10.3** | Smoke Apply monf3 GraphQL `dryRun=false` | ✅ **591 с** |

**Вне объёма / бэклог:** одна Connection на весь Apply (цель ≤3–5м); MERGE TVP; Compare depth; хвост .9.

**Сохраняется:** `upsertLmMnCell` для UI-правки одной ячейки / `upsertLmMnMonth`.

---

## 3. Семантика replace

Для `(plPn, stCost)` серия 12 месяцев перезаписывается:  
`DELETE WHERE plPn=? AND stCost=?` → `INSERT` ненулевых. PART других stCost не трогаем.

---

## 4. Замер

| Прогон | Boot | dryRun | writers@212 | wall | JDBC opens | Итог |
|--------|------|--------|-------------|------|------------|------|
| baseline UI 2026-12-11 | 414 | false | ~413 | ~31м+ abort | тысячи/ячейка | ❌ |
| после 6.6.10 GraphQL | 414 overlay | false | 413 | **591 с (~9.9м)** | **≈620** (1/writer) | ✅ errors=0 |

Ответ: `appliedCount=413` · `ambiguousCount=3011` · `errorCount=0` · `problems=[]`.  
LmMn@206 после: 212=3278 · 195=917 · 172=1902 · 187=2776 ячеек · UtPlP=413.

---

## 5. Код

- `IpgUtPlDao` / `JdbcIpgUtPlDao` — `replaceLmMnMonthSeries`, `writeMonthsAtStc`
- `DefaultIpgUtPlService` — Apply-path без цикла `upsertLmMnCell`
