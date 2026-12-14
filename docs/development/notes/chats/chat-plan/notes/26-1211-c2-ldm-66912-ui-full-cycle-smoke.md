# UI full-cycle smoke — load11 / monf3 (LdM smoke 051)

**Дата:** 2026-12-11 · **повтор:** 2026-12-14 · **Boot:** 0.1.0.414-SNAPSHOT · **IPG:** 30 · **utPl:** 206 · **Monf:** 3 · **filter:** TRIPLET  
**Цель:** полный операторский цикл после .14 · **статус: ✅** Apply §6.6.11 bulk · ProgPrep stamps/meta · «Ход» L1 rename

---

## 1. Результат по шагам

| Шаг | UI/API | Wall (прибл.) | Итог |
|-----|-----|---------------|------|
| Разобрать | ✅ | ~3м 31–42с | staging **4590** |
| Подготовить | ✅ | было ~14м → **~10–14 с** (stamps/meta) | ipgPn 3424 · PART=981 · корзина 2=32 / 4=185 · L1 «Сопоставление с Пунктом ИП…» |
| Проверить (dryRun) | ✅ | ~2 с | к записи **413** / 3424 · ambiguous=3011 |
| **Применить** | ✅ **§6.6.11** | **~30–31 с** | applied=413 · series=1392 · errors=0 · [6611](./26-1214-c2-ldm-6611-apply-bulk.md) |
| Сравнить (после Apply) | ✅ | было ~183 с → **~5 с** ([6612](./26-1214-c2-ldm-6612-compare-perf.md)) | T/Ex **413/413** · G-ip **410/413** · PART **978/979** · ось C **413/413** |

Скрины:  
`26-1211-c2-ldm-66912-ui-params.png` · `…-parse-hod.png` · `…-prep-hod.png` · `…-verify-hod.png` · `…-compare-hod.png`

UI-фазы (.14): липкий тулбар, «Ход» с секциями 1–4, вкладка «Паспорта · 2:32 · 4:185» — работают на пройденных шагах.

---

## 2. Почему Apply неприемлем

**Наблюдение:** `applyImpIpgLoadMonf dryRun=false` писал ~406 `createUtPlP`, затем часами крутил `applyMonthsAtStc` → `upsertLmMnCell`.

**Корень:** `JdbcIpgUtPlDao.upsertLmMnCell` на **каждую** ячейку (plPn × stCost × месяц) открывает **новое** JDBC-соединение:

```234:236:code/femsq-backend/femsq-database/src/main/java/com/femsq/database/dao/JdbcIpgUtPlDao.java
    public void upsertLmMnCell(int plPnKey, int stCost, int month, BigDecimal lim) {
        boolean delete = lim == null || lim.compareTo(BigDecimal.ZERO) == 0;
        try (Connection connection = connectionFactory.createConnection()) {
```

Оценка нагрузки при 413 пунктах × до 3 stc × 12 месяцев ≈ **тысячи round-trip** к `10.7.0.3` (в логе — сплошной `Opening JDBC connection`). Это не UI-проблема .14.

**Направление фикса (отдельный пункт, не .14):** batch / одна connection на plPn (или на Apply) · желательно MERGE/batch upsert LmMn · не `createConnection()` на ячейку.

---

## 3. Состояние данных после abort

- Boot **убит** (8080 свободен); Vite может быть жив.
- В utPl **206** уже есть частично созданные `ipgUtPlP` / ячейки LmMn от этого прогона — **не считать Apply успешным**.
- monf3: logHtml остался на Verify (dryRun=true) + Compare; секция Apply в «Ход» не записана.

Откат/повтор Apply — только после ускорения записи (или осознанного длинного прогона с batch).

---

## 4. DoD этого smoke

- [x] UI цикл до Compare на monf3 / load11
- [x] «Ход» / фазы / паспорта видны и кликабельны
- [x] Apply до конца — ✅ §6.6.11 bulk (~30–31 с; series=1392)
- [x] Причина зафиксирована (per-cell connection) → batch / `#tmp` series
- [x] ProgPrep stamps/meta — Prep не минуты на VPN
- [x] Compare perf — ✅ **6.10.6.4** ~5 с ([6612](./26-1214-c2-ldm-6612-compare-perf.md))
