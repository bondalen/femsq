<template>
  <div
    class="column fill-pane no-wrap q-pa-md"
    data-test="investment-programs-load-sessions-panel"
  >
    <div class="text-subtitle2 shrink-0 q-mb-xs">Сессии загрузки (impIpgLoad)</div>
    <div class="investment-programs-muted text-caption shrink-0 q-mb-sm">
      Общий корень под ИП: путь к годовому Excel и группа помесячных файлов (Monf). Выбор сессии —
      на вкладках «Загрузка пунктов» и «Загрузка помесячных планов».
    </div>

    <FemsqTable
      class="col"
      root-class="col"
      dense
      flat
      bordered
      fill
      title="Сессии"
      row-key="id"
      :rows="store.loads"
      :columns="columns"
      :loading="store.loadingLoads || store.mutating"
      v-model:filter="tableFilter"
      v-model:pagination="pagination"
      v-model:selected="selectedRows"
      selection="single"
      filter-label="Фильтр"
      filter-test-id="investment-programs-load-sessions-filter"
      data-test="investment-programs-load-sessions-table"
      @row-click="onRowClick"
    >
      <template #actions>
        <QBtn
          flat
          dense
          no-caps
          icon="add"
          label="Создать"
          :disable="store.selectedIpgKey == null || store.mutating"
          data-test="investment-programs-load-sessions-create"
          @click="openCreate"
        />
        <QBtn
          flat
          dense
          icon="refresh"
          :loading="store.loadingLoads"
          aria-label="Обновить"
          data-test="investment-programs-load-sessions-refresh"
          @click="onRefresh"
        />
      </template>
      <template #body-cell-actions="props">
        <QTd :props="props">
          <QBtn
            flat
            dense
            round
            size="sm"
            icon="edit"
            aria-label="Изменить"
            @click.stop="openEdit(props.row)"
          />
          <QBtn
            flat
            dense
            round
            size="sm"
            icon="delete"
            color="negative"
            aria-label="Удалить"
            :disable="store.mutating"
            @click.stop="confirmDelete(props.row)"
          />
        </QTd>
      </template>
    </FemsqTable>

    <QDialog v-model="dialogOpen" persistent>
      <QCard style="min-width: 480px">
        <QCardSection class="text-h6">
          {{ editingId == null ? 'Новая сессия load' : `Сессия ${editingId}` }}
        </QCardSection>
        <QCardSection class="row q-col-gutter-sm">
          <div class="col-12">
            <QInput v-model="form.name" dense outlined label="Наименование" autofocus />
          </div>
          <div class="col-12">
            <QInput
              v-model="form.filePath"
              dense
              outlined
              label="Путь к годовому Excel"
              hint="может быть пустым, если сессия пока только под Monf"
            />
          </div>
          <div class="col-12">
            <QInput v-model="form.note" dense outlined type="textarea" autogrow label="Заметка" />
          </div>
        </QCardSection>
        <QCardActions align="right">
          <QBtn flat no-caps label="Отмена" v-close-popup />
          <QBtn
            unelevated
            color="primary"
            no-caps
            label="Сохранить"
            :loading="store.mutating"
            :disable="!form.name.trim()"
            data-test="investment-programs-load-sessions-save"
            @click="onSave"
          />
        </QCardActions>
      </QCard>
    </QDialog>
  </div>
</template>

<script setup lang="ts">
/**
 * Реестр сессий impIpgLoad (§6.12.1) — единственный CRUD; потребители только выбирают.
 */
import { onMounted, reactive, ref, watch } from 'vue';
import {
  QBtn,
  QCard,
  QCardActions,
  QCardSection,
  QDialog,
  QInput,
  QTd,
  useQuasar
} from 'quasar';
import {
  FemsqTable,
  actionsColumn,
  type FemsqTableColumn
} from 'fequlib';

import { useIpgLeavesStore } from '@/stores/ipg-leaves';
import type { ImpIpgLoadDto } from '@/api/imp-ipg-load-api';

const store = useIpgLeavesStore();
const $q = useQuasar();

const tableFilter = ref('');
const pagination = ref({ page: 1, rowsPerPage: 0 });
const selectedRows = ref<ImpIpgLoadDto[]>([]);
const dialogOpen = ref(false);
const editingId = ref<number | null>(null);
const form = reactive({
  name: '',
  filePath: '',
  note: ''
});

const columns: FemsqTableColumn<ImpIpgLoadDto>[] = [
  { name: 'id', label: 'id', field: 'id', align: 'right', sortable: true },
  { name: 'name', label: 'Имя', field: 'name', align: 'left', sortable: true },
  {
    name: 'filePath',
    label: 'Годовой Excel',
    field: 'filePath',
    align: 'left',
    sortable: true
  },
  { name: 'note', label: 'Заметка', field: 'note', align: 'left' },
  { name: 'created', label: 'Создана', field: 'created', align: 'left', sortable: true },
  actionsColumn<ImpIpgLoadDto>()
];

/**
 * Обновить список сессий текущей ИП.
 */
async function onRefresh(): Promise<void> {
  if (store.selectedIpgKey == null) {
    return;
  }
  await store.fetchLoads(store.selectedIpgKey);
}

function openCreate(): void {
  editingId.value = null;
  form.name = `Загрузка ${new Date().toISOString().slice(0, 16)}`;
  form.filePath = '';
  form.note = '';
  dialogOpen.value = true;
}

function openEdit(row: ImpIpgLoadDto): void {
  editingId.value = row.id;
  form.name = row.name ?? '';
  form.filePath = row.filePath ?? '';
  form.note = row.note ?? '';
  dialogOpen.value = true;
}

function onRowClick(row: ImpIpgLoadDto): void {
  selectedRows.value = [row];
  store.selectLoad(row.id);
}

async function onSave(): Promise<void> {
  if (!form.name.trim()) {
    return;
  }
  try {
    if (editingId.value == null) {
      const created = await store.createLoad({
        name: form.name.trim(),
        filePath: form.filePath || null,
        note: form.note || null
      });
      $q.notify({ type: 'positive', message: `Сессия ${created.id} создана` });
    } else {
      await store.updateLoad(editingId.value, {
        name: form.name.trim(),
        filePath: form.filePath || null,
        note: form.note || null
      });
      $q.notify({ type: 'positive', message: `Сессия ${editingId.value} сохранена` });
    }
    dialogOpen.value = false;
  } catch {
    $q.notify({ type: 'negative', message: store.error || 'Ошибка сохранения сессии' });
  }
}

function confirmDelete(row: ImpIpgLoadDto): void {
  $q.dialog({
    title: 'Удалить сессию?',
    message: `load=${row.id} «${row.name}». Удаление при наличии Monf/staging может завершиться ошибкой БД.`,
    cancel: { flat: true, label: 'Отмена', noCaps: true },
    ok: { unelevated: true, color: 'negative', label: 'Удалить', noCaps: true },
    persistent: true
  }).onOk(() => {
    void (async () => {
      try {
        await store.removeLoad(row.id);
        $q.notify({ type: 'positive', message: `Сессия ${row.id} удалена` });
      } catch {
        $q.notify({ type: 'negative', message: store.error || 'Ошибка удаления' });
      }
    })();
  });
}

watch(
  () => store.selectedIpgKey,
  async (ipgKey) => {
    if (ipgKey != null && store.loads.length === 0) {
      await store.fetchLoads(ipgKey);
    }
  }
);

onMounted(async () => {
  if (store.selectedIpgKey != null) {
    await store.fetchLoads(store.selectedIpgKey);
  }
});
</script>
