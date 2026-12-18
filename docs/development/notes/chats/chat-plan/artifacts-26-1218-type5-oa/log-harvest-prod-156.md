# §3.1 — Срез лога JAR 0.1.0.156 (apply type=5)

**Хост:** `23121PC05780077`  
**Каталог деплоя:** `26-0716-1600`  
**Файлы:** `logs/app_ГГММДД-ЧЧММ.log`, `logs/spring-boot_now.log`  
**Цель:** тот прогон «внести в БД», после которого UI показал «внесено», а следующий dry снова NEW=1 по стр. 15300.

## Что вырезать

1. Время старта/конца reconcile (или `execKey` / `adt_key` из UI журнала аудита).
2. Все строки, где встречаются:

```
НСК26-3000860-22
15300
RA_NEW_
Reconcile failed
sqlState
errorCode
duplicate
UNIQUE
НомерОтчётаОдинЗаПериод
rollback
[Type5]
matchCategoryNEW
```

3. Контекст ±30 строк вокруг первого hit по `НСК26-3000860-22` / `Reconcile failed`.

## Как снять (на сервере приложения)

```bash
cd /path/to/26-0716-1600/logs   # уточнить mount/home оператора
rg -n 'НСК26-3000860-22|RA_NEW_|Reconcile failed|sqlState|НомерОтчётаОдинЗаПериод|matchCategoryNEW' \
  app_*.log spring-boot_now.log | tail -n 200
```

Либо в Проводнике: найти `app_*.log` за дату прогона → поиск по `НСК26-3000860-22`.

## Куда положить

- продОбмен `…/отПрод/` (текстовый вырез или весь `app_*.log` за день), **или**
- вставить вырез в чат.

## На что смотреть

| В логе | Смысл |
|--------|--------|
| `RA_NEW_CREATED` + `wasInsert=true` затем SQL fail | insert пытался, TX могла откатиться |
| `RA_NEW_CREATED` + `wasInsert=false` / «уже есть по (period,num)» | строка в БД есть под 2-ключом, 4-ключ не совпал → classic forever-NEW |
| `UNIQUE` / `НомерОтчётаОдинЗаПериод` / `2627` | конфликт unique → rollback |
| Нет упоминания `-22`, только SUMMARY NEW | деталь обрезана; нужен VERBOSE или SQL §3.2 |
