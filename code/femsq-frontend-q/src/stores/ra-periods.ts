/**
 * Pinia: периоды отчётности RA + отправители (P2 2.1.0 / C2 §7.3–7.4).
 */
import { defineStore } from 'pinia';
import { computed, ref } from 'vue';

import {
  createRaPeriod,
  deleteRaPeriod,
  getRaPeriodMonthLookups,
  getRaPeriodYearLookups,
  listRaPeriodSenders,
  listRaPeriods,
  updateRaPeriod
} from '@/api/ra-period-api';
import type {
  RaPeriodDto,
  RaPeriodMonthLookupDto,
  RaPeriodSenderDto,
  RaPeriodWriteRequest,
  RaPeriodYearLookupDto
} from '@/types/construction-sites';

export const useRaPeriodsStore = defineStore('ra-periods', () => {
  const periods = ref<RaPeriodDto[]>([]);
  const yearLookups = ref<RaPeriodYearLookupDto[]>([]);
  const monthLookups = ref<RaPeriodMonthLookupDto[]>([]);
  const selectedKey = ref<number | null>(null);
  const senders = ref<RaPeriodSenderDto[]>([]);
  const loading = ref(false);
  const loadingSenders = ref(false);
  const mutating = ref(false);
  const error = ref<string | null>(null);

  const selectedPeriod = computed(
    () => periods.value.find((p) => p.key === selectedKey.value) ?? null
  );

  const yearOptions = computed(() =>
    yearLookups.value.map((y) => ({ label: String(y.yyyy), value: y.yKey }))
  );

  const monthOptions = computed(() =>
    monthLookups.value.map((m) => ({ label: m.mCs, value: m.mKey }))
  );

  /**
   * Загрузка списка и справочников yyyy/mmmm.
   */
  async function loadAll(): Promise<void> {
    loading.value = true;
    error.value = null;
    try {
      const [list, years, months] = await Promise.all([
        listRaPeriods(),
        yearLookups.value.length ? Promise.resolve(yearLookups.value) : getRaPeriodYearLookups(),
        monthLookups.value.length ? Promise.resolve(monthLookups.value) : getRaPeriodMonthLookups()
      ]);
      periods.value = list;
      yearLookups.value = years;
      monthLookups.value = months;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      loading.value = false;
    }
  }

  /**
   * Создать период.
   */
  async function create(input: RaPeriodWriteRequest): Promise<RaPeriodDto> {
    mutating.value = true;
    error.value = null;
    try {
      const row = await createRaPeriod(input);
      await reloadList();
      return row;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /**
   * Обновить период.
   */
  async function update(id: number, input: RaPeriodWriteRequest): Promise<RaPeriodDto> {
    mutating.value = true;
    error.value = null;
    try {
      const row = await updateRaPeriod(id, input);
      await reloadList();
      return row;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  /**
   * Удалить период.
   */
  async function remove(id: number): Promise<boolean> {
    mutating.value = true;
    error.value = null;
    try {
      const ok = await deleteRaPeriod(id);
      await reloadList();
      return ok;
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      mutating.value = false;
    }
  }

  async function reloadList(): Promise<void> {
    periods.value = await listRaPeriods();
  }

  /**
   * Выбрать период и загрузить отправителей.
   */
  async function selectPeriod(key: number | null): Promise<void> {
    selectedKey.value = key;
    senders.value = [];
    if (key == null) {
      return;
    }
    loadingSenders.value = true;
    error.value = null;
    try {
      senders.value = await listRaPeriodSenders(key);
    } catch (err) {
      error.value = err instanceof Error ? err.message : String(err);
      throw err;
    } finally {
      loadingSenders.value = false;
    }
  }

  return {
    periods,
    yearLookups,
    monthLookups,
    selectedKey,
    selectedPeriod,
    senders,
    loading,
    loadingSenders,
    mutating,
    error,
    yearOptions,
    monthOptions,
    loadAll,
    create,
    update,
    remove,
    selectPeriod
  };
});
