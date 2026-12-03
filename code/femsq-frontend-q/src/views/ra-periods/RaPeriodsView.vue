<template>
  <QPage class="ra-periods-view q-pa-none" data-test="ra-periods-view">
    <div class="absolute-full q-px-md q-pt-sm q-pb-sm column no-wrap">
      <div class="row items-center q-gutter-sm q-mb-xs shrink-0 no-wrap">
        <div class="text-subtitle1 text-weight-medium ellipsis">Периоды отчётов агентов</div>
        <div class="text-caption text-grey">P2 2.1.0 · ags.ra_period</div>
        <QSpace />
        <QBtn
          flat
          dense
          no-caps
          icon="add"
          label="Создать"
          :disable="store.mutating"
          data-test="ra-periods-create"
          @click="openCreate"
        />
        <QBtn
          flat
          dense
          round
          icon="refresh"
          :loading="store.loading"
          :disable="store.mutating"
          aria-label="Обновить"
          data-test="ra-periods-refresh"
          @click="reload"
        />
      </div>

      <QBanner v-if="store.error" class="bg-negative text-white q-mb-xs shrink-0" rounded>
        {{ store.error }}
      </QBanner>

      <div class="row col no-wrap q-col-gutter-sm ra-periods-body">
        <div class="col-12 col-md-8 column no-wrap">
          <FemsqTable
            class="col"
            fill
            :rows="store.periods"
            :columns="columns"
            row-key="key"
            :loading="store.loading"
            v-model:filter="tableFilter"
            :filters-visible="true"
            show-filter
            filter-label="Фильтр"
            filter-test-id="ra-periods-filter"
            data-test="ra-periods-table"
            @row-click="onRowClick"
          >
            <template #body-cell-actions="props">
              <QTd :props="props" class="text-right">
                <QBtn
                  flat
                  dense
                  round
                  icon="edit"
                  size="sm"
                  :disable="store.mutating"
                  :data-test="`ra-periods-edit-${props.row.key}`"
                  @click.stop="openEdit(props.row)"
                />
                <QBtn
                  flat
                  dense
                  round
                  icon="delete"
                  size="sm"
                  color="negative"
                  :disable="store.mutating"
                  :data-test="`ra-periods-delete-${props.row.key}`"
                  @click.stop="confirmDelete(props.row)"
                />
              </QTd>
            </template>
          </FemsqTable>
        </div>

        <div class="col-12 col-md-4 column no-wrap ra-periods-senders" data-test="ra-periods-senders">
          <div class="text-subtitle2 q-mb-xs shrink-0">
            Отправители
            <span v-if="store.selectedPeriod" class="text-caption text-grey">
              · {{ store.selectedPeriod.label || store.selectedPeriod.p }}
            </span>
          </div>
          <div v-if="store.selectedKey == null" class="text-caption text-grey">
            Выберите период в таблице
          </div>
          <FemsqTable
            v-else
            class="col"
            fill
            :rows="store.senders"
            :columns="senderColumns"
            row-key="ogKey"
            :loading="store.loadingSenders"
            data-test="ra-periods-senders-table"
          />
        </div>
      </div>
    </div>

    <QDialog v-model="dialogOpen" persistent>
      <QCard style="min-width: 420px" data-test="ra-periods-dialog">
        <QCardSection class="text-h6">
          {{ editId == null ? 'Новый период' : `Период ${editId}` }}
        </QCardSection>
        <QCardSection class="q-gutter-sm">
          <QSelect
            v-model="form.y"
            dense
            outlined
            emit-value
            map-options
            :options="store.yearOptions"
            label="Год *"
            data-test="ra-periods-form-y"
          />
          <QSelect
            v-model="form.m"
            dense
            outlined
            emit-value
            map-options
            :options="store.monthOptions"
            label="Месяц *"
            data-test="ra-periods-form-m"
          />
          <QInput
            v-model="form.p"
            dense
            outlined
            label="Подпись (p) *"
            hint="напр. 1-я половина (дата считается в БД)"
            data-test="ra-periods-form-p"
          />
        </QCardSection>
        <QCardActions align="right">
          <QBtn flat label="Отмена" v-close-popup :disable="store.mutating" />
          <QBtn
            color="primary"
            label="Сохранить"
            :loading="store.mutating"
            :disable="!canSave"
            data-test="ra-periods-save"
            @click="save"
          />
        </QCardActions>
      </QCard>
    </QDialog>
  </QPage>
</template>

<script setup lang="ts">
/**
 * UI CRUD периодов RA + панель отправителей (C2 §7.3–7.4).
 */
import { computed, onMounted, reactive, ref } from 'vue';
import {
  QBanner,
  QBtn,
  QCard,
  QCardActions,
  QCardSection,
  QDialog,
  QInput,
  QPage,
  QSelect,
  QSpace,
  QTd,
  useQuasar
} from 'quasar';
import { FemsqTable, actionsColumn, type FemsqTableColumn } from 'fequlib';

import { useRaPeriodsStore } from '@/stores/ra-periods';
import type { RaPeriodDto, RaPeriodSenderDto } from '@/types/construction-sites';

const store = useRaPeriodsStore();
const $q = useQuasar();

const tableFilter = ref('');
const dialogOpen = ref(false);
const editId = ref<number | null>(null);
const form = reactive({
  y: null as number | null,
  m: null as number | null,
  p: ''
});

const columns: FemsqTableColumn<RaPeriodDto>[] = [
  { name: 'key', label: 'key', field: 'key', align: 'right', style: 'width: 4.5rem' },
  { name: 'label', label: 'Период', field: 'label', align: 'left', style: 'min-width: 14rem' },
  { name: 'yyyy', label: 'Год', field: 'yyyy', align: 'right', style: 'width: 4rem' },
  { name: 'mCs', label: 'Месяц', field: 'mCs', align: 'left', style: 'width: 8rem' },
  { name: 'p', label: 'p', field: 'p', align: 'left', style: 'width: 8rem' },
  {
    name: 'rapDatePeriod',
    label: 'Дата (вычисл.)',
    field: 'rapDatePeriod',
    align: 'right',
    style: 'width: 7.5rem',
    format: (v: unknown) => formatDate(v as string | null | undefined)
  },
  actionsColumn()
];

const senderColumns: FemsqTableColumn<RaPeriodSenderDto>[] = [
  { name: 'ogKey', label: 'ogKey', field: 'ogKey', align: 'right', style: 'width: 4.5rem' },
  { name: 'ogNm', label: 'Организация', field: 'ogNm', align: 'left' },
  { name: 'raCount', label: 'RA', field: 'raCount', align: 'right', style: 'width: 3.5rem' },
  { name: 'rcCount', label: 'RC', field: 'rcCount', align: 'right', style: 'width: 3.5rem' }
];

const canSave = computed(
  () => form.y != null && form.m != null && form.p.trim().length > 0 && !store.mutating
);

onMounted(() => {
  void reload();
});

/**
 * Обновить список.
 */
async function reload(): Promise<void> {
  try {
    await store.loadAll();
  } catch {
    /* banner */
  }
}

/**
 * Клик по строке периода → список отправителей.
 */
function onRowClick(_evt: Event, row: RaPeriodDto): void {
  void store.selectPeriod(row.key);
}

/**
 * Диалог создания.
 */
function openCreate(): void {
  editId.value = null;
  const latestYear = store.yearOptions[0]?.value ?? null;
  form.y = latestYear;
  form.m = store.monthOptions[0]?.value ?? null;
  form.p = '1-я половина';
  dialogOpen.value = true;
}

/**
 * Диалог правки.
 *
 * @param row период
 */
function openEdit(row: RaPeriodDto): void {
  editId.value = row.key;
  form.y = row.y ?? null;
  form.m = row.m ?? null;
  form.p = row.p ?? '';
  dialogOpen.value = true;
}

/**
 * Сохранить create/update.
 */
async function save(): Promise<void> {
  if (!canSave.value || form.y == null || form.m == null) {
    return;
  }
  const input = {
    y: form.y,
    m: form.m,
    p: form.p.trim()
  };
  try {
    if (editId.value == null) {
      await store.create(input);
      $q.notify({ type: 'positive', message: 'Период создан', timeout: 1500 });
    } else {
      await store.update(editId.value, input);
      $q.notify({ type: 'positive', message: 'Период сохранён', timeout: 1500 });
    }
    dialogOpen.value = false;
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : String(err),
      timeout: 4000
    });
  }
}

/**
 * Подтверждение удаления.
 *
 * @param row период
 */
function confirmDelete(row: RaPeriodDto): void {
  $q.dialog({
    title: 'Удалить период?',
    message: `${row.label || row.p} (key=${row.key})`,
    cancel: { flat: true, label: 'Отмена' },
    ok: { color: 'negative', label: 'Удалить' },
    persistent: true
  }).onOk(() => {
    void doDelete(row.key);
  });
}

async function doDelete(id: number): Promise<void> {
  try {
    await store.remove(id);
    if (store.selectedKey === id) {
      await store.selectPeriod(null);
    }
    $q.notify({ type: 'positive', message: 'Период удалён', timeout: 1500 });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : String(err),
      timeout: 5000
    });
  }
}

function formatDate(value?: string | null): string {
  if (!value) {
    return '—';
  }
  return value.length >= 10 ? value.slice(0, 10) : value;
}
</script>

<style scoped>
.ra-periods-body {
  min-height: 0;
}
.ra-periods-senders {
  min-height: 0;
}
</style>
