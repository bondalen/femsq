# C2 — `ipgpNum` / колонка «№»: формулы Excel и дубли на ipg 30

**Дата:** 2026-12-03  
**lastUpdated:** 2026-12-03  
**Задача:** 0081 · план C2 (хвост O1 / парсер §3.1.6.2; обнаружено при §6.10 UI)  
**Стенд:** `FishEye_prod_noM6`

---

## 1. Симптом

На ИП **`ipgKey=30`** (load **11**, `sql_iii.xlsx`) в гриде «Пункты» колонка **«№»** содержала повторы: 663 пункта, **476** различных `ipgpNum`, **51** группа дублей (до 33× на номер `317`). Остальные ИП на noM6 — без дублей.

Семантика Access: `ipgpNum` = порядковый номер строки пункта в Excel ИП (навигация/join по «Код»/№); уникальность внутри ИП ожидалась.

---

## 2. Корневая причина

1. UI «№» ← `ags.ipgPn.ipgpNum` ← apply ← `iiCtx.nnn` ← колонка **A** парсера.
2. В `sql_iii.xlsx` на всех листьях A — формула  
   `=_xlfn.AGGREGATE(3,3,C$14:$Cr)` (= COUNTA имён в C → задумано как 1…N).
3. Apache POI читает **закэшированный** результат без пересчёта Excel. Кэш устаревший → массовые дубли.
4. Пересчёт COUNTA по фактическому C даёт **663 уникальных** номера.  
   `sql_0` / `sql_i` / `sql_ii` — константы или корректный кэш → дублей не было.
5. Уникальный индекс БД: `(ipgpIpg, ipgpCstAgPn, ipgpSh)` — **не** `(ipg, ipgpNum)`.

---

## 3. Исправления (2026-12-03)

### 3.1 Парсер `IpgAnnualExcelParser`

- Колонка A: ячейки типа **FORMULA** не читаются (`formatNnnCell` → пусто).
- На листьях пустой A → порядковый номер листа L в порядке файла (`1…N`); константа в A сохраняется.

### 3.2 Apply `DefaultImpIpgPointsApplyService`

- `ensureUniqueSequentialNnn`: если в черновиках есть `null`/дубли `ipgpNum` — перенумерация `1…N` в порядке staging (страховка для уже разобранного staging).

### 3.3 Данные noM6 ipg 30

- `ipgpNum` перенумерован `1…663` по порядку листьев load 11 (`iiRowNo`), сопоставление `cstAgPn` + порядковый внутри кода.
- В staging load 11 обновлён `iiCtx.nnn` тем же порядком.
- SQL: `docs/development/notes/sql/26-1203-ipgpnum-renumber-ipg30/`

### 3.4 Тесты

- `IpgAnnualExcelParserTest`: пустой A → seq; `sql_iii` → 663 уникальных `nnn`.
- `DefaultImpIpgPointsApplyServiceTest`: `ensureUniqueSequentialNnn`.

---

## 4. Не делали (осознанно)

- Уникальный индекс `(ipgpIpg, ipgpNum)` — можно добавить позже после стабилизации всех ИП.
- Отдельное поле `excelRow` в домене — навигация по-прежнему через № после фикса; `excelRow` остаётся в staging `iiCtx` / `iiRowNo`.

---

## 5. Связанные файлы

| Файл | Роль |
|------|------|
| `IpgAnnualExcelParser.java` | отброс формул A + seq nnn |
| `DefaultImpIpgPointsApplyService.java` | страховка дублей |
| контракт O1 | `26-1124-c2-o1-excel-load-contract.md` § про nnn |
| план C2 | changelog 0.16.33 |
