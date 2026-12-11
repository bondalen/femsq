# 6.6.9.12.5 — smoke полный «Подготовить» 051 (TRIPLET + ALL)

**Дата:** 2026-12-11 · **WBS:** 6.6.9.12.5 ✅ · **Monf:** 3 · **ipg:** 30 · **Boot:** 0.1.0.414-SNAPSHOT  
**Канон:** [hod-log-catalog §4.1](./26-1209-c2-ldm-hod-log-catalog.md#progprep) · инвентарь [66912](./26-1211-c2-ldm-66912-progprep-hod-inventory.md)

---

## 1. Цель

Проверить, что после **12.1–12.4** полный ProgPrep на 051 даёт читаемый «Ход» (G′/H/блоки/PART + корзины, без простыни `D row`) при фильтрах **TRIPLET** и **ALL**.

---

## 2. Прогоны (GraphQL)

| Шаг | filter | wall | stcStamped | COST | ROOT† | ipg | H δ | markers G′/H/блоки/PART | `D row` |
|-----|--------|------|------------|------|-------|-----|-----|-------------------------|---------|
| A | TRIPLET (до сбоя) | ≈313 с | 3 | 756 | 3834* | 3647 | Q/A/блок=0 | ✅ | 0 |
| B | **ALL** | ≈242 с | **29** | 756 | 3834* | 3647 | 0 | ✅ · `фильтр stCost = ALL` | 0 |
| C | TRIPLET restore | ≈244 с | 3 | 941‡ | 3649 | 3647 | 0 | ✅ | 0 |

\* `rootCount` mutation = ROOT+merged donors в ответе; staging ROLE ROOT после restore = **3649**.  
‡ COST/PENDING снова после TRIPLET (941 = COST+часть DETAIL/PENDING в счётчике mutation).

**Проблемы (агрегаты, не простыня):**

- 4× E: фикстура smoke135 (`… | smoke135-*`) — нет алиаса ag=1 (хвост **.13.5**, не блокер лога).
- корзина 2 ≈ 32 · корзина 4 ≈ 187 (TRIPLET) / ≈ 2 (ALL после иного разреза ролей).
- ALL: WARN B1s «лишнее (родитель ∉ AGG)» — ожидаемо при stamped=29 vs профиль.

---

## 3. DoD маркеры «Ход»

| Маркер (12.x) | TRIPLET | ALL |
|---------------|---------|-----|
| `G′ Двоящуры` + «multi не найдено» | ✅ | ✅ |
| `δ: Q(квант)=… · A(исправлено)=…` | ✅ | ✅ |
| блоки «уже были» | ✅ | ✅ |
| `COST в блоках ROOT (к записи)` · PART | ✅ | ✅ |
| корзина 2 / 4 в Проблемы | ✅ | ✅ |
| нет `D row ` | ✅ | ✅ |

Скрин TRIPLET (G′/H/блоки/PART раскрыты):  
![hod triplet](./26-1211-c2-ldm-669125-hod-triplet.png)

Сырой HTML: `/tmp/monf3-hod-progprep-triplet-125.html`, `/tmp/monf3-hod-progprep-all-125.html` (не в git).

---

## 4. Окружение / восстановление

После interrupt сессии: Boot был мёртв; `/tmp` артефакты потеряны. Подняты Boot+Vite; smoke ALL+TRIPLET restore; filter monf3 снова **TRIPLET**; logHtml в БД = restore.

---

## 5. DoD

- [x] ProgPrep TRIPLET: RU-сводки G′/H/блоки/PART, без `D row`
- [x] ProgPrep ALL: те же маркеры + `фильтр stCost = ALL`
- [x] filter restored TRIPLET; скрин «Ход»
- [x] §6.6.9.12 закрыт (12.0–12.5)
