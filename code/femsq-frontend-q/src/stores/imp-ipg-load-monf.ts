/**
 * Стор LdM / Monf (C2 §6.4 · §6.8 HTML-лог / polish UI).
 */

import { defineStore } from 'pinia';
import { computed, ref } from 'vue';

import {
  applyImpIpgLoadMonf,
  compareImpIpgLoadMonf,
  createImpIpgLoadMonf,
  deleteImpIpgLoadMonf,
  fetchImpIpgLoadMonf,
  fetchImpIpgLoadMonfCoverage,
  fetchImpIpgLoadMonfs,
  parseImpIpgLoadMonf,
  progPrepImpIpgLoadMonf,
  recognizeImpIpgLoadMonfAggCost,
  updateImpIpgLoadMonf,
  updateImpIpgLoadMonfStcFilter,
  type CreateImpIpgLoadMonfInput,
  type ImpIpgLoadMonfDto, // used by setStcFilter
  type ImpIpgMonfAggCostRecognizeResultDto,
  type ImpIpgMonfApplyResultDto,
  type ImpIpgMonfCompareResultDto,
  type ImpIpgMonfCoverageResultDto,
  type ImpIpgMonfParseResultDto,
  type ImpIpgMonfProgPrepResultDto,
  type UpdateImpIpgLoadMonfInput
} from '@/api/imp-ipg-load-monf-api';

export const useImpIpgLoadMonfStore = defineStore('imp-ipg-load-monf', () => {
  const rows = ref<ImpIpgLoadMonfDto[]>([]);
  const selectedId = ref<number | null>(null);
  const filterLoadKey = ref<number | null>(null);
  const loading = ref(false);
  const mutating = ref(false);
  const parsing = ref(false);
  const applying = ref(false);
  const progPrepping = ref(false);
  const recognizingAggCost = ref(false);
  const comparing = ref(false);
  const covering = ref(false);
  const parseResult = ref<ImpIpgMonfParseResultDto | null>(null);
  const applyResult = ref<ImpIpgMonfApplyResultDto | null>(null);
  const progPrepResult = ref<ImpIpgMonfProgPrepResultDto | null>(null);
  const aggCostRecognizeResult = ref<ImpIpgMonfAggCostRecognizeResultDto | null>(null);
  const compareResult = ref<ImpIpgMonfCompareResultDto | null>(null);
  const coverageResult = ref<ImpIpgMonfCoverageResultDto | null>(null);
  const error = ref<string | null>(null);

  const selected = computed(
    () => rows.value.find((r) => r.id === selectedId.value) ?? null
  );

  /**
   * Накопительный HTML «Ход» выбранной строки Monf ({@code iilmResults}).
   */
  const logHtml = computed(() => selected.value?.logHtml ?? null);

  const filteredRows = computed(() => {
    if (filterLoadKey.value == null) {
      return rows.value;
    }
    return rows.value.filter((r) => r.loadKey === filterLoadKey.value);
  });

  const busy = computed(
    () =>
      parsing.value ||
      applying.value ||
      progPrepping.value ||
      recognizingAggCost.value ||
      comparing.value ||
      covering.value ||
      mutating.value
  );

  /**
   * Обновить logHtml выбранной строки после операции.
   */
  function patchSelectedLog(nextLog: string | null | undefined): void {
    if (selectedId.value == null || nextLog == null) {
      return;
    }
    rows.value = rows.value.map((r) =>
      r.id === selectedId.value ? { ...r, logHtml: nextLog } : r
    );
  }

  /**
   * Загрузить Monf текущей ИП.
   */
  async function loadForIpg(ipgKey: number): Promise<void> {
    loading.value = true;
    error.value = null;
    try {
      rows.value = await fetchImpIpgLoadMonfs(ipgKey);
      if (
        selectedId.value != null &&
        !rows.value.some((r) => r.id === selectedId.value)
      ) {
        selectedId.value = null;
      }
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      rows.value = [];
    } finally {
      loading.value = false;
    }
  }

  /**
   * Фильтр по сессии load (null = все).
   */
  function setLoadFilter(loadKey: number | null): void {
    filterLoadKey.value = loadKey;
  }

  /**
   * Выбрать строку.
   */
  function select(id: number | null): void {
    selectedId.value = id;
  }

  /**
   * Создать Monf.
   */
  async function create(input: CreateImpIpgLoadMonfInput): Promise<ImpIpgLoadMonfDto> {
    mutating.value = true;
    error.value = null;
    try {
      const created = await createImpIpgLoadMonf(input);
      rows.value = [created, ...rows.value];
      selectedId.value = created.id;
      return created;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /**
   * Обновить Monf.
   */
  async function update(
    id: number,
    input: UpdateImpIpgLoadMonfInput
  ): Promise<ImpIpgLoadMonfDto> {
    mutating.value = true;
    error.value = null;
    try {
      const updated = await updateImpIpgLoadMonf(id, input);
      rows.value = rows.value.map((r) => (r.id === id ? updated : r));
      return updated;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /**
   * Удалить Monf.
   */
  async function remove(id: number): Promise<boolean> {
    mutating.value = true;
    error.value = null;
    try {
      const ok = await deleteImpIpgLoadMonf(id);
      if (ok) {
        rows.value = rows.value.filter((r) => r.id !== id);
        if (selectedId.value === id) {
          selectedId.value = null;
        }
      }
      return ok;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /** Сброс итогов других этапов: журнал = только последний шаг. */
  function clearSiblingStageResults(keep: 'parse' | 'progPrep' | 'apply' | 'compare'): void {
    if (keep !== 'parse') {
      parseResult.value = null;
    }
    if (keep !== 'progPrep') {
      progPrepResult.value = null;
    }
    if (keep !== 'apply') {
      applyResult.value = null;
    }
    if (keep !== 'compare') {
      compareResult.value = null;
    }
  }

  /**
   * Parse выбранной строки Monf; пока идёт запрос — опрос logHtml (heartbeat §4.6).
   */
  async function parse(filePath?: string | null): Promise<ImpIpgMonfParseResultDto | null> {
    if (selectedId.value == null) {
      error.value = 'Выберите строку Monf';
      return null;
    }
    const monfId = selectedId.value;
    parsing.value = true;
    error.value = null;
    let pollTimer: ReturnType<typeof setInterval> | null = null;
    try {
      pollTimer = setInterval(() => {
        void (async () => {
          try {
            const row = await fetchImpIpgLoadMonf(monfId);
            if (row?.logHtml) {
              patchSelectedLog(row.logHtml);
            }
          } catch {
            /* опрос не должен рвать Parse */
          }
        })();
      }, 2000);
      const result = await parseImpIpgLoadMonf(monfId, filePath);
      clearSiblingStageResults('parse');
      parseResult.value = result;
      patchSelectedLog(result.logHtml);
      return result;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      if (pollTimer != null) {
        clearInterval(pollTimer);
      }
      parsing.value = false;
    }
  }

  /**
   * ProgPrep A–H: staging + stamps + G + H.
   */
  async function progPrep(): Promise<ImpIpgMonfProgPrepResultDto | null> {
    if (selectedId.value == null) {
      error.value = 'Выберите строку Monf';
      return null;
    }
    progPrepping.value = true;
    error.value = null;
    try {
      const result = await progPrepImpIpgLoadMonf(selectedId.value);
      clearSiblingStageResults('progPrep');
      progPrepResult.value = result;
      patchSelectedLog(result.logHtml);
      return result;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      progPrepping.value = false;
    }
  }

  /**
   * UX C §6.6.9: «Распознать cost» (B0+B1) на вкладке AGG.
   */
  async function recognizeAggCost(): Promise<ImpIpgMonfAggCostRecognizeResultDto | null> {
    if (selectedId.value == null) {
      error.value = 'Выберите строку Monf';
      return null;
    }
    recognizingAggCost.value = true;
    error.value = null;
    try {
      const result = await recognizeImpIpgLoadMonfAggCost(selectedId.value);
      aggCostRecognizeResult.value = result;
      if (result.logHtml) {
        patchSelectedLog(result.logHtml);
      }
      return result;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      recognizingAggCost.value = false;
    }
  }

  /**
   * Apply Monf → UtPlP / LmMn@212.
   */
  async function apply(dryRun = false): Promise<ImpIpgMonfApplyResultDto | null> {
    if (selectedId.value == null) {
      error.value = 'Выберите строку Monf';
      return null;
    }
    applying.value = true;
    error.value = null;
    try {
      const result = await applyImpIpgLoadMonf(selectedId.value, dryRun);
      clearSiblingStageResults('apply');
      applyResult.value = result;
      // Журнал перезаписывается целиком (в т.ч. dry-run пишет iilmResults на backend).
      patchSelectedLog(result.logHtml);
      return result;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      applying.value = false;
    }
  }

  /**
   * §6.9.1.4: сохранить профиль PART (ALL|TRIPLET|CUSTOM:…).
   */
  async function setStcFilter(stcFilter: string | null): Promise<ImpIpgLoadMonfDto | null> {
    if (selectedId.value == null) {
      error.value = 'Выберите строку Monf';
      return null;
    }
    mutating.value = true;
    error.value = null;
    try {
      const updated = await updateImpIpgLoadMonfStcFilter(selectedId.value, stcFilter);
      rows.value = rows.value.map((r) => (r.id === updated.id ? updated : r));
      return updated;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /**
   * Sum compare / G-ip после MERGE.
   */
  async function compare(): Promise<ImpIpgMonfCompareResultDto | null> {
    if (selectedId.value == null) {
      error.value = 'Выберите строку Monf';
      return null;
    }
    comparing.value = true;
    error.value = null;
    try {
      const result = await compareImpIpgLoadMonf(selectedId.value);
      clearSiblingStageResults('compare');
      compareResult.value = result;
      patchSelectedLog(result.logHtml);
      return result;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      comparing.value = false;
    }
  }

  /**
   * §6.11 покрытие Rslt (lazy, не пишет в «Ход»).
   */
  async function loadCoverage(): Promise<ImpIpgMonfCoverageResultDto | null> {
    if (selectedId.value == null) {
      error.value = 'Выберите строку Monf';
      return null;
    }
    covering.value = true;
    error.value = null;
    try {
      const result = await fetchImpIpgLoadMonfCoverage(selectedId.value);
      coverageResult.value = result;
      return result;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      covering.value = false;
    }
  }

  /**
   * Сброс при смене ИП.
   */
  function reset(): void {
    rows.value = [];
    selectedId.value = null;
    filterLoadKey.value = null;
    parseResult.value = null;
    applyResult.value = null;
    progPrepResult.value = null;
    aggCostRecognizeResult.value = null;
    compareResult.value = null;
    coverageResult.value = null;
    error.value = null;
  }

  return {
    rows,
    filteredRows,
    selectedId,
    selected,
    filterLoadKey,
    loading,
    mutating,
    parsing,
    applying,
    progPrepping,
    recognizingAggCost,
    comparing,
    covering,
    busy,
    parseResult,
    applyResult,
    progPrepResult,
    aggCostRecognizeResult,
    compareResult,
    coverageResult,
    logHtml,
    error,
    loadForIpg,
    setLoadFilter,
    select,
    create,
    update,
    remove,
    parse,
    progPrep,
    recognizeAggCost,
    apply,
    compare,
    loadCoverage,
    setStcFilter,
    reset
  };
});
