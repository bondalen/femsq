# 26-1203 — перенумерация `ipgpNum` для ipg 30

**Стенд:** `FishEye_prod_noM6` (dev)  
**Контекст:** [notes/26-1203-c2-ipgpnum-formula-cache.md](../../chats/chat-plan/notes/26-1203-c2-ipgpnum-formula-cache.md)

Скрипт `01-renumber-ipg30.sql` — **уже применён** 2026-12-03 на noM6:

- `ags.ipgPn` where `ipgpIpg=30` → `ipgpNum` = 1…663 (порядок листьев load 11);
- `ags.impIpg` load 11 → `iiCtx.nnn` синхронизирован.

Повторный прогон идемпотентен по смыслу (снова 1…663 в том же порядке). На продуктив **не** выкладывать без отдельного решения.
