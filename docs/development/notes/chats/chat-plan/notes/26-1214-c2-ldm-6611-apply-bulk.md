# §6.6.11 — Apply bulk: одна сессия + #tmp + кэш plPn

**Дата:** 2026-12-14 · **План:** [chat-plan-26-1120](../chat-plan-26-1120-c2-d11-ipg-plans.md) · **База:** [§6.6.10](./26-1214-c2-ldm-6610-apply-perf.md) (591 с)  
**Статус:** ✅ закрыт

---

## 1. Цель

Существенно сократить wall Apply после §6.6.10 (≈1 JDBC checkout / writer ≈ 620 RTT).

Порядок из рекомендаций: **A** одна сессия + кэш plPn → **B** #tmp batch → **C** set-based запись.  
Реализовано одним путём: normalize в Java, запись через `#tmp` на одной Connection.

---

## 2. Решение

| Шаг | Суть | Итог |
|-----|------|------|
| **6.6.11.1** | `writeMonthSeriesBatch`: map plPn, create missing (OUTPUT), `#keys/#cells/#wide`, DELETE JOIN, INSERT SELECT, UPDATE wide | ✅ |
| **6.6.11.2** | `normalizeApplySeries` / `applyMonthSeriesBatch` | ✅ |
| **6.6.11.3** | ApplyService: collect @212+PART → один bulk | ✅ |
| **6.6.11.4** | Smoke monf3 GraphQL | ✅ **30 с** |

Дополнительно: `ConnectionFactory` checkout → `FINE`.

---

## 3. Замер

| Прогон | wall | series | errors | Итог |
|--------|------|--------|--------|------|
| UI abort 2026-12-11 | ~31м+ | — | — | ❌ |
| §6.6.10 | 591 с | ~620 writers×conn | 0 | ✅ |
| **§6.6.11** | **30 с** | **1392** (@212+PART) | **0** | ✅ |

Ответ: `appliedCount=413` · `ambiguousCount=3011` · `problems=[]`.  
Лог: `writeMonthSeriesBatch pl=206 series=1392 createdUtPlP=0`.

---

## 4. Код

- `IpgUtPlMonthSeriesWrite` · `IpgUtPlDao.writeMonthSeriesBatch`
- `IpgUtPlService.normalizeApplySeries` / `applyMonthSeriesBatch`
- `ImpIpgLoadMonfApplyService` — bulk после normalize
