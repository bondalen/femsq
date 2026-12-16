# DDL: `impIpgLoadMonf.iilmCodeColumn` / `iilmNameColumn` (C2 §6.6.9.9)

Явные колонки Excel: код стройки и имя/stCost. NULL/пусто — legacy автопоиск якоря «Код…» и имя = code+1 (WARN в «Ход»).

Формат значения: буква (`AF`) · 1-based номер (`32`) · или подстрока заголовка (как limColumn).

| Папка | Платформа |
|-------|-----------|
| `open/` | DEV SQL 2016+ |
| `MSSQL2012/` | прод 2012 SP4 |

Связь: ADR 016 · план §6.6.9.9.
