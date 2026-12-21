# DEV: снять 32 фантома 051- на ipg 33

**Дата:** 2026-12-21 · **Задача:** 0081 · **Контур:** только `FishEye_prod_noM6`  
**План:** 6.10.9.1 · [инвентарь](../../chats/chat-plan/notes/26-1221-c2-ldm-61090-tails-inventory.md)

Не применять на прод. UtPlP 211 ссылается на клоны **sh=2** (`ipgpKey≥16114`); фантомы — исходные пункты apply **sh=1** без UtPl.

Порядок: `01_DELETE_phantom_id_DEV_ONLY.sql` (сначала dry SELECT, затем DELETE lim → stPn → pn).

Критерий: `ipgPn` 051- = **415**; UtPlP 211 = **415**; twin-коды — один пункт sh=2.

**Применено 2026-12-21** на `FishEye_prod_noM6`: dry **32** → DELETE; склад 051- **415**; ipg33 **575**. Повтор не нужен. См. [61091](../../chats/chat-plan/notes/26-1221-c2-ldm-61091-phantom-fix.md).
