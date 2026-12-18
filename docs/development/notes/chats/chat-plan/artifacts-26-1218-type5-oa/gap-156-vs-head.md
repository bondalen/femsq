# §3.3 — Gap: `prod-jar-0.1.0.156` vs HEAD (AllAgentsReconcileService)

**Тег 156:** `prod-jar-0.1.0.156` @ `7474613`  
**HEAD (на момент разбора):** текущий main / JAR 421 линия  
**Файл:** `code/femsq-backend/femsq-web/src/main/java/com/femsq/web/audit/reconcile/AllAgentsReconcileService.java`  
**Diffstat:** +393 / −38 (два крупных коммита после 156: `633dc51` ra_change_au; `a4f37ab` money agg)

## Вывод

**Ветка RA (ОА / insert NEW / матч / UPDATE полей) между 156 и HEAD по сути та же.**  
Forever-NEW на проде **не объясняется** отличием кода insert/match RA в 156 vs 421. Отличия после 156 — в основном RC/`ra_change_au` и оси денег, не ключ матчинга RA.

## Что одинаково (критично для симптома)

| Механизм | 156 | HEAD |
|----------|-----|------|
| Матч read-model | 4-ключ `(ra_org_sender, ra_cac, ra_period, ra_num)` | то же |
| Dedup / поиск перед INSERT | 2-ключ `(ra_period, ra_num)` | то же |
| Unique в БД | `НомерОтчётаОдинЗаПериод (ra_period, ra_num)` | то же (проверено на noM6) |
| `UPDATE ags.ra` при CHANGED | type/date/arrived/returned/sent — **без** `ra_cac`, **без** `ra_org_sender` | то же |
| Staging «Отчёт внесён…» | Stage1, до domain apply | то же |

## Следствие (механизм forever-NEW, код 156 = HEAD)

1. Excel-строка попадает в **NEW**, если нет домена по **4-ключу**.
2. Apply ищет существующую `ags.ra` только по **(period, num)**.
3. Если запись уже есть с **другими** `ra_cac` / `ra_org_sender`:
   - INSERT пропускается (`wasInsert=false`);
   - `ra_cac`/`ra_org_sender` **не исправляются**;
   - UI/staging уже сказал «внесено»;
   - следующий dry снова **NEW=1**.
4. Если записи нет и INSERT падает на unique — rollback TX (смотреть лог); снова NEW.

На DEV (421 + чистый insert) путь даёт UNCHANGED — данных с «чужим» 4-ключом не было.

## Что изменилось после 156 (не root-cause RA forever-NEW)

- `ra_change_au` / multi-presentation RC (`633dc51`).
- Money / `AggAxis` на суммах (`a4f37ab`).
- Перенос хелперов аудита ошибок (косметика структуры файла).

## Рекомендация по фиксу (после SQL прод)

Приоритет плана: **данные / Excel / словарь**, не обязательный hotfix JAR:

1. SSMS: если `-22` есть с чужим cac/sender → точечный `UPDATE` ключей под резолв Excel (или удаление+повтор apply мини — только по решению владельца).
2. Если `-22` нет → лог apply (unique/rollback); затем контролируемый mini apply на проде.
3. Hotfix кода (писать cac/sender при «NEW но (period,num) найден» или ясный audit) — только если нужна системная защита; база — тег `prod-jar-0.1.0.156`.
