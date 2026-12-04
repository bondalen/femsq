/**
 * Стор экрана Structure ИПГ (C2 §2.5.1): схемы, дерево fnSt, CRUD.
 */

import { computed, ref } from 'vue';
import { defineStore } from 'pinia';

import {
  createImpIpgLoad,
  deleteImpIpgLoad,
  getImpIpgLoads,
  mapImpIpgRowSti,
  parseImpIpgLoad,
  reconcileImpIpgStructure,
  updateImpIpgLoad,
  type ImpIpgLoadDto,
  type ImpIpgReconcileResultDto,
  type ImpIpgReconcileRowDto
} from '@/api/imp-ipg-load-api';
import {
  getInvestmentProgramsFull,
  type IpgFullDto
} from '@/api/ipg-leaves-api';
import {
  addStIpgNodeName,
  attachStIpgEdge,
  cloneStIpgNetwork,
  createStIpgChildNode,
  createStIpgNetwork,
  deleteStIpgNode,
  detachStIpgEdge,
  getStIpgNetworkTree,
  getStIpgNetworks,
  getStIpgNodeNames,
  moveStIpgEdge,
  renameStIpgNetwork,
  renameStIpgNode,
  type StIpgNetworkDto,
  type StIpgNmDto,
  type StIpgTreeNodeDto
} from '@/api/st-ipg-structure-api';

/** Сессия load, обогащённая именем ИП для таблицы Structure. */
export interface StructureLoadRow extends ImpIpgLoadDto {
  ipgNm: string;
}

/** Узел FemsqTree / FemsqTreeList, собранный из плоского fnSt. */
export interface StIpgStructureTreeNode {
  /**
   * Уникальный ключ строки дерева для FemsqTreeList.
   * `stRelKey` (ребро) или `childKey` у корня — иначе коллизии при DAG/дублях fnSt.
   */
  key: number;
  /** Доменный sti/stc (`childKey`) для CRUD и выбора. */
  stiKey: number;
  label: string;
  stNum: string | null;
  parentKey: number | null;
  stpnNum: number | null;
  pnLevel: number | null;
  stRelKey: number | null;
  stNetPnKey: number | null;
  leaf?: boolean;
  children?: StIpgStructureTreeNode[];
}

/**
 * Идентификатор ребра fnSt для дедупликации.
 */
function edgeId(row: StIpgTreeNodeDto): string {
  if (row.stRelKey != null) {
    return `rel:${row.stRelKey}`;
  }
  return `p:${row.parentKey ?? 'null'}:c:${row.childKey}`;
}

/**
 * Уникальный key узла в UI-дереве (не путать с stiKey).
 */
function treeNodeKey(row: StIpgTreeNodeDto): number {
  return row.stRelKey ?? row.childKey;
}

/**
 * Строит вложенное дерево из плоских строк fnSt.
 * Дедуп рёбер; узел с одним sti под несколькими родителями — отдельные клоны
 * (уникальный `key` = stRelKey), иначе FemsqTreeList падает на коллизии key.
 *
 * @param flat строки обхода
 */
export function buildStructureTree(flat: StIpgTreeNodeDto[]): StIpgStructureTreeNode[] {
  const seenEdges = new Set<string>();
  const rows: StIpgTreeNodeDto[] = [];
  for (const row of flat) {
    const id = edgeId(row);
    if (seenEdges.has(id)) {
      continue;
    }
    seenEdges.add(id);
    rows.push(row);
  }

  /** Первый узел каждого sti — точка привязки детей (parentKey ссылается на sti). */
  const parentTargetBySti = new Map<number, StIpgStructureTreeNode>();
  const roots: StIpgStructureTreeNode[] = [];

  for (const row of rows) {
    const node: StIpgStructureTreeNode = {
      key: treeNodeKey(row),
      stiKey: row.childKey,
      label: row.name?.trim() || `узел ${row.childKey}`,
      stNum: row.stNum,
      parentKey: row.parentKey,
      stpnNum: row.stpnNum,
      pnLevel: row.pnLevel,
      stRelKey: row.stRelKey,
      stNetPnKey: row.stNetPnKey,
      children: []
    };
    if (row.parentKey == null || !parentTargetBySti.has(row.parentKey)) {
      roots.push(node);
    } else {
      parentTargetBySti.get(row.parentKey)?.children?.push(node);
    }
    if (!parentTargetBySti.has(row.childKey)) {
      parentTargetBySti.set(row.childKey, node);
    }
  }

  const markLeaves = (nodes: StIpgStructureTreeNode[]): void => {
    for (const node of nodes) {
      const kids = node.children ?? [];
      if (kids.length === 0) {
        node.leaf = true;
        delete node.children;
      } else {
        node.leaf = false;
        markLeaves(kids);
      }
    }
  };
  markLeaves(roots);
  return roots;
}

/**
 * Найти узел дерева по UI-key (`stRelKey` / корень).
 */
export function findStructureNodeByKey(
  nodes: StIpgStructureTreeNode[],
  key: number
): StIpgStructureTreeNode | null {
  for (const node of nodes) {
    if (node.key === key) {
      return node;
    }
    if (node.children?.length) {
      const hit = findStructureNodeByKey(node.children, key);
      if (hit) {
        return hit;
      }
    }
  }
  return null;
}

/**
 * Найти узел дерева по доменному sti/stc (первый в обходе).
 */
export function findStructureNodeBySti(
  nodes: StIpgStructureTreeNode[],
  stiKey: number
): StIpgStructureTreeNode | null {
  for (const node of nodes) {
    if (node.stiKey === stiKey) {
      return node;
    }
    if (node.children?.length) {
      const hit = findStructureNodeBySti(node.children, stiKey);
      if (hit) {
        return hit;
      }
    }
  }
  return null;
}

export const useStIpgStructureStore = defineStore('stIpgStructure', () => {
  const networks = ref<StIpgNetworkDto[]>([]);
  const selectedNetworkKey = ref<number | null>(null);
  const flatTree = ref<StIpgTreeNodeDto[]>([]);
  const selectedNodeKey = ref<number | null>(null);
  const selectedNodeNames = ref<StIpgNmDto[]>([]);
  const loadingNetworks = ref(false);
  const loadingTree = ref(false);
  const loadingNames = ref(false);
  const mutating = ref(false);
  const error = ref<string | null>(null);

  /** ИП, привязанные к текущей схеме (ipgStRlSh = stNetKey). */
  const structureIpgs = ref<IpgFullDto[]>([]);
  /** Сверка Excel / ПТСФ (§3.1.6.3): сессии всех ИП схемы. */
  const selectedIpgKey = ref<number | null>(null);
  const loads = ref<StructureLoadRow[]>([]);
  const selectedLoadKey = ref<number | null>(null);
  const excelFilePath = ref('');
  const reconcileResult = ref<ImpIpgReconcileResultDto | null>(null);
  const loadingLoads = ref(false);
  const reconciling = ref(false);

  const selectedNetwork = computed(() =>
    networks.value.find((item) => item.stNetKey === selectedNetworkKey.value) ?? null
  );

  const treeNodes = computed(() => buildStructureTree(flatTree.value));

  const selectedFlatNode = computed(() =>
    flatTree.value.find((item) => item.childKey === selectedNodeKey.value) ?? null
  );

  const selectedLoad = computed(
    () => loads.value.find((item) => item.id === selectedLoadKey.value) ?? null
  );

  /** Накопительный HTML «Ход загрузки» выбранной сессии (iilResults), C2 §3.5.4. */
  const loadLogHtml = computed(() => selectedLoad.value?.logHtml ?? null);

  /** Подставляет свежий logHtml из ответа мутации в кэш сессий (без повторного запроса). */
  function applyLoadLog(loadKey: number, html: string | null | undefined): void {
    if (html == null) {
      return;
    }
    loads.value = loads.value.map((item) =>
      item.id === loadKey ? { ...item, logHtml: html } : item
    );
  }

  /** Открытые строки ПТСФ для вкладки «не сопоставлено». */
  const unmatchedRows = computed(() =>
    (reconcileResult.value?.rows ?? []).filter((row) => !row.closed)
  );

  /** stiKey закрытых строк — для «+» на узлах дерева. */
  const closedStiKeys = computed(() => {
    const keys = new Set<number>();
    for (const row of reconcileResult.value?.rows ?? []) {
      if (row.closed && row.stiKey != null) {
        keys.add(row.stiKey);
      }
    }
    return keys;
  });

  /**
   * Загружает список схем; при необходимости выбирает первую.
   */
  async function fetchNetworks(preferKey?: number | null): Promise<void> {
    loadingNetworks.value = true;
    error.value = null;
    try {
      console.info('[st-ipg-structure] fetchNetworks');
      networks.value = await getStIpgNetworks();
      const prefer = preferKey ?? selectedNetworkKey.value;
      if (prefer != null && networks.value.some((item) => item.stNetKey === prefer)) {
        selectedNetworkKey.value = prefer;
      } else if (networks.value.length > 0) {
        selectedNetworkKey.value = networks.value[0].stNetKey;
      } else {
        selectedNetworkKey.value = null;
        flatTree.value = [];
        selectedNodeKey.value = null;
        clearLoadSelection();
      }
      if (selectedNetworkKey.value != null) {
        await fetchTree(selectedNetworkKey.value);
        await fetchStructureLoads();
      }
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      console.error('[st-ipg-structure] fetchNetworks failed', err);
    } finally {
      loadingNetworks.value = false;
    }
  }

  /**
   * Загружает дерево выбранной схемы.
   */
  async function fetchTree(stNetKey: number): Promise<void> {
    loadingTree.value = true;
    error.value = null;
    try {
      console.info('[st-ipg-structure] fetchTree', stNetKey);
      flatTree.value = await getStIpgNetworkTree(stNetKey);
      if (
        selectedNodeKey.value != null &&
        !flatTree.value.some((item) => item.childKey === selectedNodeKey.value)
      ) {
        selectedNodeKey.value = null;
      }
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      console.error('[st-ipg-structure] fetchTree failed', err);
      flatTree.value = [];
    } finally {
      loadingTree.value = false;
    }
  }

  /**
   * Сбросить выбор сессии / сверки при смене схемы.
   */
  function clearLoadSelection(): void {
    selectedIpgKey.value = null;
    selectedLoadKey.value = null;
    loads.value = [];
    structureIpgs.value = [];
    excelFilePath.value = '';
    reconcileResult.value = null;
  }

  /**
   * Выбрать схему, загрузить дерево и сессии Excel связанных ИП.
   */
  async function selectNetwork(stNetKey: number): Promise<void> {
    selectedNetworkKey.value = stNetKey;
    selectedNodeKey.value = null;
    clearLoadSelection();
    await fetchTree(stNetKey);
    await fetchStructureLoads();
  }

  function selectNode(key: number | null): void {
    selectedNodeKey.value = key;
    selectedNodeNames.value = [];
    if (key != null) {
      void fetchNodeNames(key);
    }
  }

  /**
   * Загружает aliases выбранного узла.
   */
  async function fetchNodeNames(stiKey: number): Promise<void> {
    loadingNames.value = true;
    try {
      selectedNodeNames.value = await getStIpgNodeNames(stiKey);
    } catch (err) {
      console.error('[st-ipg-structure] fetchNodeNames failed', err);
      selectedNodeNames.value = [];
    } finally {
      loadingNames.value = false;
    }
  }

  async function createNetwork(name: string, rootKey: number): Promise<void> {
    mutating.value = true;
    error.value = null;
    try {
      const created = await createStIpgNetwork(name, rootKey);
      await fetchNetworks(created.stNetKey);
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  async function renameNetwork(id: number, name: string): Promise<void> {
    mutating.value = true;
    error.value = null;
    try {
      await renameStIpgNetwork(id, name);
      await fetchNetworks(id);
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  async function cloneNetwork(sourceId: number, newName: string): Promise<void> {
    mutating.value = true;
    error.value = null;
    try {
      const cloned = await cloneStIpgNetwork(sourceId, newName);
      await fetchNetworks(cloned.stNetKey);
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  async function createChild(parentKey: number, name: string): Promise<void> {
    const netKey = selectedNetworkKey.value;
    if (netKey == null) {
      throw new Error('Схема не выбрана');
    }
    mutating.value = true;
    error.value = null;
    try {
      const created = await createStIpgChildNode({ stNetKey: netKey, parentKey, name });
      await fetchTree(netKey);
      selectedNodeKey.value = created.childKey;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  async function renameNode(stiKey: number, name: string): Promise<void> {
    const netKey = selectedNetworkKey.value;
    if (netKey == null) {
      throw new Error('Схема не выбрана');
    }
    mutating.value = true;
    error.value = null;
    try {
      await renameStIpgNode(stiKey, name);
      await fetchTree(netKey);
      selectedNodeKey.value = stiKey;
      await fetchNodeNames(stiKey);
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  async function addNodeName(stiKey: number, name: string): Promise<void> {
    mutating.value = true;
    error.value = null;
    try {
      await addStIpgNodeName(stiKey, name);
      await fetchNodeNames(stiKey);
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  async function attachExistingChild(parentKey: number, childKey: number): Promise<void> {
    const netKey = selectedNetworkKey.value;
    if (netKey == null) {
      throw new Error('Схема не выбрана');
    }
    mutating.value = true;
    error.value = null;
    try {
      await attachStIpgEdge({ stNetKey: netKey, parentKey, childKey });
      await fetchTree(netKey);
      selectedNodeKey.value = childKey;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  async function moveSelectedToParent(toParentKey: number): Promise<void> {
    const netKey = selectedNetworkKey.value;
    const node = selectedFlatNode.value;
    if (netKey == null || node == null || node.parentKey == null) {
      throw new Error('Нужен выбранный дочерний узел с родителем');
    }
    mutating.value = true;
    error.value = null;
    try {
      await moveStIpgEdge({
        stNetKey: netKey,
        childKey: node.childKey,
        fromParentKey: node.parentKey,
        toParentKey
      });
      await fetchTree(netKey);
      selectedNodeKey.value = node.childKey;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  async function detachSelectedEdge(): Promise<void> {
    const netKey = selectedNetworkKey.value;
    const node = selectedFlatNode.value;
    if (netKey == null || node == null || node.parentKey == null) {
      throw new Error('Нужен выбранный дочерний узел с родителем');
    }
    mutating.value = true;
    error.value = null;
    try {
      await detachStIpgEdge(netKey, node.parentKey, node.childKey);
      selectedNodeKey.value = null;
      await fetchTree(netKey);
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  async function deleteSelectedNode(): Promise<void> {
    const netKey = selectedNetworkKey.value;
    const node = selectedFlatNode.value;
    if (netKey == null || node == null) {
      throw new Error('Узел не выбран');
    }
    mutating.value = true;
    error.value = null;
    try {
      await deleteStIpgNode(netKey, node.childKey);
      selectedNodeKey.value = null;
      await fetchTree(netKey);
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /**
   * Загрузить ИП схемы (ipgStRlSh) и их сессии impIpgLoad — единый реестр §6.12.1.
   */
  async function fetchStructureLoads(): Promise<void> {
    const stNetKey = selectedNetworkKey.value;
    if (stNetKey == null) {
      clearLoadSelection();
      return;
    }
    loadingLoads.value = true;
    error.value = null;
    try {
      console.info('[st-ipg-structure] fetchStructureLoads', stNetKey);
      const allIpgs = await getInvestmentProgramsFull();
      structureIpgs.value = allIpgs.filter((ipg) => ipg.ipgStRlSh === stNetKey);
      const nameByIpg = new Map(
        structureIpgs.value.map((ipg) => [ipg.ipgKey, ipg.ipgNm?.trim() || `ИП ${ipg.ipgKey}`])
      );
      const aggregated: StructureLoadRow[] = [];
      await Promise.all(
        structureIpgs.value.map(async (ipg) => {
          const rows = await getImpIpgLoads(ipg.ipgKey);
          for (const row of rows) {
            aggregated.push({
              ...row,
              ipgNm: nameByIpg.get(row.ipgKey) ?? `ИП ${row.ipgKey}`
            });
          }
        })
      );
      aggregated.sort((a, b) => {
        const ca = a.created ?? '';
        const cb = b.created ?? '';
        if (ca !== cb) {
          return cb.localeCompare(ca);
        }
        return b.id - a.id;
      });
      loads.value = aggregated;
      if (
        selectedLoadKey.value != null &&
        !loads.value.some((item) => item.id === selectedLoadKey.value)
      ) {
        selectedLoadKey.value = null;
        selectedIpgKey.value = null;
        reconcileResult.value = null;
      } else if (selectedLoadKey.value != null) {
        const current = loads.value.find((item) => item.id === selectedLoadKey.value);
        if (current) {
          selectedIpgKey.value = current.ipgKey;
          if (current.filePath) {
            excelFilePath.value = current.filePath;
          }
        }
      }
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      console.error('[st-ipg-structure] fetchStructureLoads failed', err);
      loads.value = [];
      structureIpgs.value = [];
    } finally {
      loadingLoads.value = false;
    }
  }

  /**
   * Выбрать сессию из таблицы Structure (задаёт ИП + load + путь Excel).
   */
  function selectLoad(loadKey: number | null): void {
    selectedLoadKey.value = loadKey;
    reconcileResult.value = null;
    if (loadKey == null) {
      selectedIpgKey.value = null;
      return;
    }
    const load = loads.value.find((item) => item.id === loadKey);
    if (load == null) {
      selectedIpgKey.value = null;
      return;
    }
    selectedIpgKey.value = load.ipgKey;
    excelFilePath.value = load.filePath ?? '';
  }

  /**
   * Создать сессию загрузки под ИП схемы (тот же API, что §6.12.1).
   */
  async function createStructureLoad(input: {
    ipgKey: number;
    name: string;
    filePath?: string | null;
    note?: string | null;
  }): Promise<StructureLoadRow> {
    if (!structureIpgs.value.some((ipg) => ipg.ipgKey === input.ipgKey)) {
      throw new Error('ИП не привязана к выбранной схеме');
    }
    mutating.value = true;
    error.value = null;
    try {
      const created = await createImpIpgLoad({
        ipgKey: input.ipgKey,
        name: input.name,
        filePath: input.filePath ?? null,
        note: input.note ?? null
      });
      await fetchStructureLoads();
      selectedIpgKey.value = created.ipgKey;
      selectedLoadKey.value = created.id;
      excelFilePath.value = created.filePath ?? input.filePath ?? '';
      const row = loads.value.find((item) => item.id === created.id);
      return (
        row ?? {
          ...created,
          ipgNm:
            structureIpgs.value.find((ipg) => ipg.ipgKey === created.ipgKey)?.ipgNm?.trim() ||
            `ИП ${created.ipgKey}`
        }
      );
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /**
   * Обновить сессию (имя / путь / заметка) — общий реестр §6.12.1.
   */
  async function updateStructureLoad(
    id: number,
    input: { name: string; filePath?: string | null; note?: string | null }
  ): Promise<void> {
    mutating.value = true;
    error.value = null;
    try {
      await updateImpIpgLoad(id, input);
      await fetchStructureLoads();
      if (selectedLoadKey.value === id) {
        excelFilePath.value = input.filePath ?? '';
      }
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /**
   * Удалить сессию загрузки.
   */
  async function deleteStructureLoad(id: number): Promise<void> {
    mutating.value = true;
    error.value = null;
    try {
      await deleteImpIpgLoad(id);
      if (selectedLoadKey.value === id) {
        selectedLoadKey.value = null;
        selectedIpgKey.value = null;
        excelFilePath.value = '';
        reconcileResult.value = null;
      }
      await fetchStructureLoads();
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /**
   * Разобрать Excel в staging выбранной сессии.
   */
  async function parseSelectedLoad(): Promise<void> {
    const loadKey = selectedLoadKey.value;
    if (loadKey == null) {
      throw new Error('Выберите сессию загрузки');
    }
    if (!excelFilePath.value.trim()) {
      throw new Error('Укажите путь к Excel');
    }
    mutating.value = true;
    reconciling.value = true;
    error.value = null;
    try {
      const parsed = await parseImpIpgLoad(loadKey, excelFilePath.value || null);
      console.info('[st-ipg-structure] parse', parsed);
      await fetchStructureLoads();
      applyLoadLog(loadKey, parsed.logHtml);
      reconcileResult.value = null;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
      reconciling.value = false;
    }
  }

  /**
   * Сверить ПТСФ с текущей схемой CardStrip.
   */
  async function reconcileSelected(): Promise<ImpIpgReconcileResultDto> {
    const loadKey = selectedLoadKey.value;
    const stNetKey = selectedNetworkKey.value;
    if (loadKey == null) {
      throw new Error('Выберите сессию загрузки');
    }
    if (stNetKey == null) {
      throw new Error('Выберите схему');
    }
    reconciling.value = true;
    error.value = null;
    try {
      const result = await reconcileImpIpgStructure(loadKey, stNetKey, true);
      reconcileResult.value = result;
      applyLoadLog(loadKey, result.logHtml);
      return result;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      reconciling.value = false;
    }
  }

  /**
   * Ручной map строки ПТСФ → stiKey, затем повторная сверка.
   */
  async function mapUnmatchedRow(rowId: number, stiKey: number): Promise<void> {
    mutating.value = true;
    try {
      await mapImpIpgRowSti(rowId, stiKey, false);
      await reconcileSelected();
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /**
   * Добавить сырое имя Excel как alias к stiKey строки и пересверить.
   */
  async function addAliasFromRow(row: ImpIpgReconcileRowDto): Promise<void> {
    if (row.stiKey == null || !row.text?.trim()) {
      throw new Error('Нужны stiKey и текст строки');
    }
    mutating.value = true;
    try {
      await addStIpgNodeName(row.stiKey, row.text.trim());
      await reconcileSelected();
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  return {
    networks,
    selectedNetworkKey,
    selectedNetwork,
    flatTree,
    treeNodes,
    selectedNodeKey,
    selectedFlatNode,
    selectedNodeNames,
    loadingNetworks,
    loadingTree,
    loadingNames,
    mutating,
    error,
    fetchNetworks,
    fetchTree,
    fetchNodeNames,
    selectNetwork,
    selectNode,
    createNetwork,
    renameNetwork,
    cloneNetwork,
    createChild,
    renameNode,
    addNodeName,
    attachExistingChild,
    moveSelectedToParent,
    detachSelectedEdge,
    deleteSelectedNode,
    structureIpgs,
    selectedIpgKey,
    loads,
    selectedLoadKey,
    selectedLoad,
    loadLogHtml,
    excelFilePath,
    reconcileResult,
    unmatchedRows,
    closedStiKeys,
    loadingLoads,
    reconciling,
    fetchStructureLoads,
    selectLoad,
    createStructureLoad,
    updateStructureLoad,
    deleteStructureLoad,
    parseSelectedLoad,
    reconcileSelected,
    mapUnmatchedRow,
    addAliasFromRow
  };
});
