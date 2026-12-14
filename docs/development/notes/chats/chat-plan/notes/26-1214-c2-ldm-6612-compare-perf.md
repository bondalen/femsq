# 6.10.6.4 — Compare perf (LmMn bulk)

**Дата:** 2026-12-14 · **Monf:** 3 · **utPl:** 206 · **Boot:** 0.1.0.414-SNAPSHOT

## Проблема

`compareImpIpgLoadMonf` monf3 после Apply: **~183 с**.

**Корень:** на каждый UtPlP (413) вызывались `sumLmMn212` + 3×`sumLmMnAtStc` → каждый тянул `findLmMnByPlPn` (новое JDBC). Плюс PART writers (~979) снова `sumLmMnAtStc`. Тысячи round-trip к `10.7.0.3`.

## Фикс

- DAO `sumLmMnByPlanGrouped(pl)` — `SUM(iuplpmLim) GROUP BY plPn, stCost` JOIN UtPlP.
- Service `sumLmMnByPlan` → `Map<plPn, Map<stc, sum>>`.
- `ImpIpgLoadMonfCompareService` читает карту один раз; оси T/Ex/G-ip/PART/C в памяти.

«Ход» L1 (Контур / T / Ex / G-ip / PART·C + top-N) без изменений канона §6.2.

## Smoke

| | Wall | Счётчики |
|--|------|----------|
| До | ~183 с | T/Ex 413 · G-ip 410 · PART 978/979 · C 413/413 |
| После | **~5.3 с** | те же · `groups=1392` |

```
sumLmMnByPlanGrouped pl=206 groups=1392
compareMonf monf=3 rows=413 axisT=413 excel=413 gip=410 part=978/979 axisC=413/413
```
