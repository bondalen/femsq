# UI: канон отображения денежных величин (R-MONEY-AGG display)

**Дата:** 2026-12-03  
**Связь:** [ADR 012](../../../../../project/decisions/012-money-agg-axes.md) · feQuLib `0.1.22` · C2 D1.1 (после §6.9.2)

## Канон

| Контур | Маска | API |
|--------|-------|-----|
| млн ₽ | `* *** **0,000 000 00` (8 знаков, дробная `000 000 00`) | `formatMln` / `mlnColumn` / `FemsqMoneyInput unit="mln"` |
| ₽ | `* *** *** *** **0,00` | `formatMoney`/`formatRub` / `moneyColumn` / `FemsqMoneyInput unit="rub"` |

Выравнивание денежных колонок и полей — **вправо**. Хранение (scale 8 / `money`) без изменений.

## Сделано

- feQuLib: `formatMln`, `formatRub`, `parseMoneyInput`, `mlnColumn`, `valueKind: 'mln'`
- FEMSQ: `FemsqMoneyInput`; IPG Sm/UtPl; leaves Sm*; RA summ; СУДЗ Debts/Brief/PmtUpl/Rslt preview; rent AU
- Docs: ADR 012 §display · `.cursorrules` R-MONEY-AGG display

## Примеры

- `0.11` млн → `0,110 000 00`
- `186961.48` ₽ → `186 961,48`
