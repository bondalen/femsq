# 6.6.9.13.5 — smoke 051: очередь 2→1 (lim≠SmTtl) + multi

**Дата:** 2026-12-11 · **WBS:** 6.6.9.13.5 ✅ · **Monf:** 3 · **ipg:** 30 · **filter:** TRIPLET  
**Канон:** [four-baskets](./26-1211-c2-ldm-progprep-four-baskets.md) §1–2 · accept [.13.3](./26-1211-c2-ldm-progprep-four-baskets.md)

---

## 1. Цель

Проверить GraphQL-контур **корзина 2 → accept lim → корзина 1** на кейсе `lim Excel ≠ ipgpSmTtl`, с носителем после G′ (доноры `merged_into`).

---

## 2. Фикстура (DEV, monf3)

Код `051-2006154` / `ipgpKey=14129` (`SmTtl=0.631`):

| key | excel | роль | до | после фикстуры |
|-----|-------|------|----|----------------|
| **22255** | 11402 | ROOT carrier | lim=0.63 · ipg=14129 | lim=0.63 · ipg=∅ · note `smoke135-carrier` |
| 22252 | 11380 | ROOT donor | lim=0.631 · ipg=14129 | `merged_into=22255` · ipg=∅ |
| 22254 | 11397 | ROOT donor | lim=0.001 · ipg=14129 | `merged_into=22255` · ipg=∅ |
| 22253 | 11396 | COST@187 | ipg=14129 | ipg=∅ (корзина 3) |

**Почему фикстура:** на полном 051 после ProgPrep все ROOT уже в корзине 1; естественных unbound с δ≠0 и одним кандидатом не было. Multi-og групп (`код`+≥2 `og`) на monf3 = **0** — G′ на файле не проявляется; доноры смоделированы для пути «носитель после merge».

---

## 3. Прогон (GraphQL · Boot 0.1.0.414)

### 3.1 До accept

`impIpgLoadMonfPassportBaskets(3)`:

- корзина 2 = **33** · корзина 4 = **187**
- hit `A:14129`: view=A · staging=22255 · lim=0.63 · SmTtl=0.631 · δ=−0.001 · status=`δ≠0` · candidates=1

### 3.2 Баг persist (найден и закрыт в .13.5)

`MonfPassportAcceptLimService`: baseline для dirty брался **после** `replaceRow(SE)` → `updateRowsBatch` пустой, lim/ipgPn не писались.  
**Фикс:** baseline = снимок строк **до** SE.

### 3.3 Accept

```
acceptImpIpgLoadMonfPassportLim(monfKey:3, ipgpKey:14129, stagingRowKey:22255)
```

| Поле | Значение |
|------|----------|
| limBefore → limAfter | 0.63 → **0.631** |
| deltaApplied | 0.001 |
| seKind / month | `SE_AUTHOR` · **M12** |
| blocked | false |
| partBound | 756 |
| basket2 | **33 → 32** (−1) |
| still A:14129 | нет |

SQL/GraphQL row 22255: `limYear=0.631` · `ipgPn=14129` · role=ROOT.

Доноры в корзине 4: excel 11380 / 11397 · hint `G′ donor → 22255`.

---

## 4. Multi

| Проверка | Итог |
|----------|------|
| Естественные multi-og на monf3/051 | **0** групп |
| Unit `MonfDualBranchMergerTest` | ✅ (G′ по коду) |
| Smoke: доноры `merged_into` + accept на носителе | ✅ (фикстура) |

---

## 5. DoD

- [x] Очередь 2 показывает вид A с δ≠0 и одним кандидатом  
- [x] Accept пишет lim+ipgPn+SE и убирает строку из корзины 2  
- [x] Доноры G′ видны в корзине 4  
- [x] Баг persist accept закрыт  

**Next:** **6.6.9.12** читаемый лог (после закрытия §6.6.9.13).
