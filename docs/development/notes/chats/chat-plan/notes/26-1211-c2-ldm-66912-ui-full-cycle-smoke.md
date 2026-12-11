# UI full-cycle smoke — load11 / monf3 (LdM smoke 051)

**Дата:** 2026-12-11 · **Boot:** 0.1.0.414-SNAPSHOT · **IPG:** 30 · **utPl:** 206 · **Monf:** 3 · **filter:** TRIPLET  
**Цель:** полный операторский цикл UI после .14 (Параметры→…→Ход) · **статус: прерван на Apply**

---

## 1. Результат по шагам

| Шаг | UI | Wall (прибл.) | Итог |
|-----|-----|---------------|------|
| Разобрать | ✅ | ~3м 42с | staging **4590** |
| Подготовить | ✅ | ~14м (15:55→16:09) | строк 4590 · ipgPn 3424 · сумм±14 · PART к записи=981 · корзина 2=32 / 4=185 |
| Проверить (dryRun) | ✅ | ~1–2м | к записи **413** / 3424 · dualSkip=3011 · блок=0 |
| Сравнить | ✅ | ~сек | лимит Excel 7/7 · PART 10/979 · ось C 3/6 |
| **Применить** | ❌ **abort** | **~31м** (16:15→16:46) затем kill Boot | не завершён; частичная запись в utPl=206 |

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
- [ ] Apply до конца — **нет** (блокер производительности записи)
- [x] Причина зафиксирована (per-cell connection)
