import { describe, expect, it } from 'vitest';

import { buildStructureTree } from './st-ipg-structure';
import type { StIpgTreeNodeDto } from '@/api/st-ipg-structure-api';

describe('buildStructureTree', () => {
  it('собирает вложенное дерево из плоского fnSt', () => {
    const flat: StIpgTreeNodeDto[] = [
      {
        childKey: 1,
        parentKey: null,
        stpnNum: null,
        pnLevel: 0,
        stNum: '+.',
        name: 'Корень',
        stRelKey: null,
        stNetPnKey: null
      },
      {
        childKey: 2,
        parentKey: 1,
        stpnNum: 1,
        pnLevel: 1,
        stNum: '+.01.',
        name: 'Раздел',
        stRelKey: 10,
        stNetPnKey: 20
      },
      {
        childKey: 3,
        parentKey: 2,
        stpnNum: 1,
        pnLevel: 2,
        stNum: '+.01.01.',
        name: 'Лист',
        stRelKey: 11,
        stNetPnKey: 21
      }
    ];

    const tree = buildStructureTree(flat);
    expect(tree).toHaveLength(1);
    expect(tree[0].key).toBe(1);
    expect(tree[0].stiKey).toBe(1);
    expect(tree[0].leaf).toBe(false);
    expect(tree[0].children).toHaveLength(1);
    expect(tree[0].children?.[0].key).toBe(10);
    expect(tree[0].children?.[0].stiKey).toBe(2);
    expect(tree[0].children?.[0].children?.[0].key).toBe(11);
    expect(tree[0].children?.[0].children?.[0].stiKey).toBe(3);
    expect(tree[0].children?.[0].children?.[0].leaf).toBe(true);
  });

  it('дедуплицирует одинаковые рёбра и клонирует multi-parent без коллизии key', () => {
    const flat: StIpgTreeNodeDto[] = [
      {
        childKey: 1,
        parentKey: null,
        stpnNum: null,
        pnLevel: 0,
        stNum: '+.',
        name: 'Корень',
        stRelKey: null,
        stNetPnKey: null
      },
      {
        childKey: 2,
        parentKey: 1,
        stpnNum: 1,
        pnLevel: 1,
        stNum: '+.01.',
        name: 'A',
        stRelKey: 20,
        stNetPnKey: null
      },
      {
        childKey: 3,
        parentKey: 1,
        stpnNum: 2,
        pnLevel: 1,
        stNum: '+.02.',
        name: 'B',
        stRelKey: 21,
        stNetPnKey: null
      },
      {
        childKey: 9,
        parentKey: 2,
        stpnNum: 1,
        pnLevel: 2,
        stNum: '+.01.01.',
        name: 'X',
        stRelKey: 30,
        stNetPnKey: null
      },
      // exact dup edge
      {
        childKey: 9,
        parentKey: 2,
        stpnNum: 1,
        pnLevel: 2,
        stNum: '+.01.01.',
        name: 'X',
        stRelKey: 30,
        stNetPnKey: null
      },
      // same sti under other parent
      {
        childKey: 9,
        parentKey: 3,
        stpnNum: 1,
        pnLevel: 2,
        stNum: '+.02.01.',
        name: 'X',
        stRelKey: 31,
        stNetPnKey: null
      }
    ];

    const tree = buildStructureTree(flat);
    const a = tree[0].children?.find((n) => n.stiKey === 2);
    const b = tree[0].children?.find((n) => n.stiKey === 3);
    expect(a?.children).toHaveLength(1);
    expect(b?.children).toHaveLength(1);
    expect(a?.children?.[0].key).toBe(30);
    expect(b?.children?.[0].key).toBe(31);
    expect(a?.children?.[0].stiKey).toBe(9);
    expect(b?.children?.[0].stiKey).toBe(9);
  });
});
