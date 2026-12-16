# C2 §3.8 — алгоритм: Excel годовой ИП → `ipgPn` / `ipgStPn`

**Дата:** 2026-12-16 · **Задача:** 0081 · **План:** §3.8  
**Статус:** ✅ design · BE/unit · smoke sql_iii + UI (ipg 32 / load 13 · JAR 420 · 2026-12-16)  
**Образец:** шара `excel/2026-1120/ipg-sql-load/sql_iii.xlsx` (лист «Приложение» / staging `sql`)

**Опоры (слои O1, по аналогии с LdM §6.6.2):**

| Слой | Документ | Роль |
|------|----------|------|
| Контракт сущностей / DoD | [excel-load-contract](./26-1124-c2-o1-excel-load-contract.md) | `impIpgLoad`/`impIpg`, gate, partial §5.8, **§5.9 money** |
| Процесс владельца | план §2.0.1 | целевой контур без листа `sql` |
| Лог «Ход» apply | [ipg-load-log-contract](./26-1126-c2-ipg-load-log-contract.md) | spans APPLY / коды |
| **Алгоритм загрузки** | **этот файл** | pipeline: Prep → Parse/ПТСФ → Gate → sti → sh → **money pre-pass** → Apply |
| Деньги / оси | [ADR 012](../../../../project/decisions/012-money-agg-axes.md) · `FemsqMoney` / `AggAxis` | квант, δ, запрет обхода |
| Помесячные (не здесь) | [ldm-table-to-db](./26-1202-c2-ldm-table-to-db.md) | этап 2 после пунктов |

**Не** дублировать: CRUD Structure/Leaves, детали парсера разделов, Monf/LdM.

---

## 1. Назначение

Описать **pipeline** загрузки **годовой** ИП из Excel: от сессии `impIpgLoad` до записей домена `ipgPn` + `ipgStPn`, включая обработку повторов `cstAgPn` и пустых лимитов (§3.8 / вердикт 2026-12-16).

---

## 2. Входы и выходы

| | |
|--|--|
| **Старт** | Есть `ipg` с `ipgStRlSh`; создан `impIpgLoad`; файл разобран → `impIpg`; ПТСФ по возможности закрыт |
| **После Gate/sti/sh** | Листья L с `stiKey` и кандидатом `ipgpSh` (prev-IP / default) |
| **После money pre-pass** | Черновики только с **ненулевым** Sm; пустые отброшены; multi либо ERROR, либо покрыты доменом (lim-match) |
| **Выход** | `ipgPn` + `ipgStPn`; лог apply; `ready` = нет ERROR в логе (skip OK не ошибка) |

---

## 3. Общая схема

```mermaid
flowchart TB
  Start([Start]) --> Prep["Prep оператора\nipg · load · файл"]
  Prep --> Parse["Parse → impIpg\n+ сверка ПТСФ"]
  Parse --> Gate["Gate: ipgStRlSh\n(+ soft open ПТСФ)"]
  Gate --> Sti["Наследование stiKey"]
  Sti --> Sh["Резолв ipgpSh\nprev / default"]
  Sh --> Money["Money pre-pass\nempty / dedup / multi\nUK + lim-match"]
  Money --> Apply["Insert ipgPn+ipgStPn\npartial · идемпотентный"]
  Apply --> End([End])
```

Детализация money — §4. Остальные фазы — контракт O1 §5 и сервисы §3.2.x.

---

## 4. Money pre-pass (канон)

Группировка (пока нет колонки схемы в Excel): **`cstAgPn`**.  
Позже: `(cstAgPn, схемаExcel)`.

**«Денежная» строка:** после `AggAxis.reconcileMln` хотя бы одна ось Sm (`Ttl`/`Wrk`/`Equ`/`Oth`) ненулевая (`FemsqMoney.nz`, сравнение с 0). Явные нули = пусто.

| Случай | Действие | Код лога |
|--------|----------|----------|
| Строка без денег | не писать `ipgPn` | `SKIP_EMPTY` / `DEDUP_EMPTY` (не ERROR) |
| 1 денежная (+ N пустых) | пустые drop; денежную — дальше UK/insert | как выше + обычный apply |
| ≥2 денежных, покрытие доменом | каждая строка 1:1 → существующий `ipgPn` того же `cstAgPn` с Sm≈Excel (`ε_q`) | `SKIP_LIM_MATCH` → `skippedAlready` |
| ≥2 денежных, есть непокрытые | **ERROR**, непокрытые не insert | `DUP_CSTAGPN_MONEY` |
| 2+ Excel с **одинаковыми** осями и один pn | неоднозначно → ERROR | `DUP_CSTAGPN_MONEY` |

**UK-skip** (как §5.8): уже есть `(ipg, cstAgPn, sh)` → skip OK **до** insert.

**Lim-match** (новый контур): нужен, когда в Excel нет схемы, а в домене пункты уже разведены по `ipgpSh` вручную с теми же лимитами. Lim-match **не создаёт** третий пункт на stub-схеме, если лимиты уже покрыты.

**Запрет:** `ipgPn` с пустым/нулевым лимитом (Sm) из Excel-apply — не создавать (второй барьер на draft).

**`ipgpNum`:** у отброшенных строк номера **не** переносятся → допустимы **пробелы** в нумерации. `ensureUniqueSequentialNnn` — только среди survivors при коллизии/`null`, не уплотнять весь лист из‑за drop.

---

## 4.1 Операторский цикл после multi-ERROR

1. Apply → `DUP_CSTAGPN_MONEY` (перечень code / nnn / Sm).  
2. В Leaves создать `ipgPn` вручную (разные `ipgpSh`, лимиты = Excel).  
3. Повтор apply → lim-match → skip OK, ERROR снят.  
4. Далее этап 2 (Monf / LdM).

---

## 5. Связь с §2.0.1 п.3 (`ipgSh`)

Устарело как единственная реакция: «дубли cstAgPn → разные схемы / ERROR».  
Актуально: empty drop; multi без покрытия → ERROR; покрытие lim-match / UK → OK; истина схем по-прежнему уточняется планом (O2/LdM) и ручным CRUD.

---

## 6. DoD / smoke

| Проверка | Ожидание |
|----------|----------|
| `sql_iii` | 53 empty drop; 0 multi_money без покрытия; нет нулевых `ipgPn` из apply |
| Unit | empty · 1+empty · multi ERROR · lim-match после «ручных» pn · UK skip |
| Повтор после lim-match | `ready`, без `DUP_*` |

---

## 7. Журнал решений

| Дата | Решение |
|------|---------|
| 2026-12-16 | Пустые/нулевые не вносим; multi → ERROR; lim-match для следующей итерации после ручных схем; gaps в `ipgpNum` OK; note-алгоритм §3.8 |
