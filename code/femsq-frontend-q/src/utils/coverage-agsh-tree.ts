/**
 * Свёртка сводки покрытия агент×схема (GrAgSh) в дерево FemsqTreeList.
 * Корень = агент (Σ всех схем), лист = строка схемы. GraphQL не расширяется.
 */

import type { ImpIpgMonfCoverageAgShRowDto } from '@/api/imp-ipg-load-monf-api';

/** Узел дерева «Агент×схема» для FemsqTreeList. */
export interface CoverageAgShTreeNode {
  key: string;
  label: string;
  leaf: boolean;
  children?: CoverageAgShTreeNode[];
  agentName: string;
  schemeKey: number | null;
  schemeName: string | null;
  pointCount: number;
  coveredCount: number;
  missingCount: number;
  sitePassCount: number;
  sumSmTtl: number | null;
  sumUtPlLim: number | null;
  diffSm: number | null;
  stubScheme: boolean;
  stubAfterPlan: boolean;
}

/**
 * Строка схемы проблемна: stub, дыры или δ ≠ 0.
 */
export function isCoverageAgShProblem(row: ImpIpgMonfCoverageAgShRowDto): boolean {
  return (
    row.stubAfterPlan ||
    row.stubScheme ||
    row.missingCount > 0 ||
    (row.diffSm != null && row.diffSm !== 0)
  );
}

function addNullable(a: number | null | undefined, b: number | null | undefined): number | null {
  if (a == null && b == null) {
    return null;
  }
  return (a ?? 0) + (b ?? 0);
}

/**
 * Лист дерева из строки GrAgSh.
 */
function toLeaf(row: ImpIpgMonfCoverageAgShRowDto): CoverageAgShTreeNode {
  const schemeLabel = row.schemeName?.trim() || '—';
  return {
    key: `agsh:${row.agentName}|${row.schemeKey}`,
    label: schemeLabel,
    leaf: true,
    agentName: row.agentName,
    schemeKey: row.schemeKey,
    schemeName: row.schemeName ?? null,
    pointCount: row.pointCount,
    coveredCount: row.coveredCount,
    missingCount: row.missingCount,
    sitePassCount: row.sitePassCount,
    sumSmTtl: row.sumSmTtl ?? null,
    sumUtPlLim: row.sumUtPlLim ?? null,
    diffSm: row.diffSm ?? null,
    stubScheme: row.stubScheme,
    stubAfterPlan: row.stubAfterPlan
  };
}

/**
 * Корень-агент: суммы по всем схемам агента, дети — листья схем.
 */
function toAgentRoot(agentName: string, schemes: ImpIpgMonfCoverageAgShRowDto[]): CoverageAgShTreeNode {
  const children = schemes
    .slice()
    .sort((a, b) => (a.schemeName ?? '').localeCompare(b.schemeName ?? '', 'ru'))
    .map(toLeaf);
  let pointCount = 0;
  let coveredCount = 0;
  let missingCount = 0;
  let sitePassCount = 0;
  let sumSmTtl: number | null = null;
  let sumUtPlLim: number | null = null;
  let diffSm: number | null = null;
  let stubScheme = false;
  let stubAfterPlan = false;
  for (const row of schemes) {
    pointCount += row.pointCount;
    coveredCount += row.coveredCount;
    missingCount += row.missingCount;
    sitePassCount += row.sitePassCount;
    sumSmTtl = addNullable(sumSmTtl, row.sumSmTtl);
    sumUtPlLim = addNullable(sumUtPlLim, row.sumUtPlLim);
    diffSm = addNullable(diffSm, row.diffSm);
    stubScheme = stubScheme || row.stubScheme;
    stubAfterPlan = stubAfterPlan || row.stubAfterPlan;
  }
  return {
    key: `agent:${agentName}`,
    label: agentName,
    leaf: false,
    children,
    agentName,
    schemeKey: null,
    schemeName: null,
    pointCount,
    coveredCount,
    missingCount,
    sitePassCount,
    sumSmTtl,
    sumUtPlLim,
    diffSm,
    stubScheme,
    stubAfterPlan
  };
}

/**
 * Плоские `agShRows` → лес агент→схема.
 * Итог агента всегда по всем схемам. При `problemsOnly` агент остаётся,
 * если проблемна хотя бы одна его схема (дети — все схемы агента).
 */
export function buildCoverageAgShTree(
  rows: readonly ImpIpgMonfCoverageAgShRowDto[] | null | undefined,
  problemsOnly: boolean
): CoverageAgShTreeNode[] {
  const byAgent = new Map<string, ImpIpgMonfCoverageAgShRowDto[]>();
  for (const row of rows ?? []) {
    const list = byAgent.get(row.agentName);
    if (list) {
      list.push(row);
    } else {
      byAgent.set(row.agentName, [row]);
    }
  }
  const roots: CoverageAgShTreeNode[] = [];
  const names = [...byAgent.keys()].sort((a, b) => a.localeCompare(b, 'ru'));
  for (const name of names) {
    const schemes = byAgent.get(name) ?? [];
    if (problemsOnly && !schemes.some(isCoverageAgShProblem)) {
      continue;
    }
    roots.push(toAgentRoot(name, schemes));
  }
  return roots;
}

/**
 * Ключи корней для раскрытия всего дерева (22 агента).
 */
export function coverageAgShRootKeys(roots: readonly CoverageAgShTreeNode[]): string[] {
  return roots.filter((node) => !node.leaf).map((node) => node.key);
}
