<template>
  <div
    class="column fill-pane no-wrap q-pa-md"
    data-test="investment-programs-load-utpl-panel"
  >
    <!-- A: сессии load — скролл + Обновить справа (§6.12) -->
    <FemsqCardStrip
      class="q-mb-xs shrink-0"
      :items="store.loads"
      item-key="id"
      :selected-key="selectedLoadKey"
      :loading="store.loadingLoads"
      dense
      test-id-prefix="investment-programs-monf-load-card"
      data-test="investment-programs-monf-load-strip"
      @update:selected-key="onSelectLoad"
    >
      <template #item="{ item }">
        <div class="text-weight-medium">{{ item.id }}: {{ item.name }}</div>
      </template>
      <template #empty>Нет сессий — создайте на вкладке «Сессии загрузки»</template>
      <template #trailing>
        <QBtn
          dense
          flat
          no-caps
          icon="refresh"
          label="Обновить"
          :loading="monfStore.loading || store.loadingLoads"
          data-test="investment-programs-monf-refresh"
          @click="onRefresh"
        />
      </template>
    </FemsqCardStrip>

    <!-- B: файлы Monf — скролл + CRUD справа (§6.12) -->
    <FemsqCardStrip
      class="q-mb-xs shrink-0"
      :items="monfStore.filteredRows"
      item-key="id"
      :selected-key="monfStore.selectedId"
      :loading="monfStore.loading"
      dense
      test-id-prefix="investment-programs-monf-row-card"
      data-test="investment-programs-monf-row-strip"
      @update:selected-key="onSelectMonf"
    >
      <template #item="{ item }">
        <div class="text-weight-medium">{{ item.id }}: {{ item.name }}</div>
      </template>
      <template #empty>
        {{
          selectedLoadKey == null
            ? 'Выберите сессию load'
            : 'Нет файлов Monf — «Новая строка»'
        }}
      </template>
      <template #trailing>
        <div class="row items-center q-gutter-xs no-wrap">
          <QBtn
            dense
            unelevated
            color="primary"
            no-caps
            label="Новая строка"
            :disable="selectedLoadKey == null || monfStore.busy"
            data-test="investment-programs-monf-create"
            @click="openCreateMonf"
          />
          <QBtn
            dense
            unelevated
            color="primary"
            no-caps
            label="Сохранить"
            :loading="monfStore.mutating"
            :disable="monfStore.selectedId == null || (monfStore.busy && !monfStore.mutating)"
            data-test="investment-programs-monf-save"
            @click="onSaveMonf"
          />
          <QBtn
            dense
            outline
            color="negative"
            no-caps
            label="Удалить"
            :loading="monfStore.mutating"
            :disable="monfStore.selectedId == null || (monfStore.busy && !monfStore.mutating)"
            data-test="investment-programs-monf-delete"
            @click="onDeleteMonf"
          />
        </div>
      </template>
    </FemsqCardStrip>

    <QBanner
      v-if="monfStore.busy"
      dense
      class="bg-info text-white q-mb-xs shrink-0"
      rounded
      data-test="investment-programs-monf-busy"
    >
      Идёт операция Monf… смотрите «Ход».
    </QBanner>
    <div v-if="monfStore.error" class="text-negative text-body2 shrink-0">
      {{ monfStore.error }}
    </div>

    <QTabs
      v-model="ldmTab"
      dense
      class="text-primary shrink-0"
      data-test="investment-programs-monf-inner-tabs"
    >
      <QTab name="general" label="Общая" data-test="investment-programs-monf-tab-general" />
      <QTab name="run" label="Ход" data-test="investment-programs-monf-tab-run" />
      <QTab name="coverage" label="Покрытие" data-test="investment-programs-monf-tab-coverage" />
    </QTabs>

    <QTabPanels v-model="ldmTab" animated class="bg-transparent col column">
      <!-- Общая: поля + подвкладки (CRUD Monf — на полосе B) -->
      <QTabPanel name="general" class="q-pa-none column fill-pane no-wrap">
        <template v-if="monfStore.selected">
          <div class="row q-col-gutter-sm shrink-0 investment-programs-monf-form">
            <div class="col-6">
              <QInput v-model="monfForm.name" dense outlined label="Наименование" />
            </div>
            <div class="col-6">
              <QSelect
                v-model="monfForm.utPlKey"
                dense
                outlined
                emit-value
                map-options
                clearable
                label="План UtPl"
                :options="utPlPlanOptions"
              />
            </div>
            <div class="col-12">
              <QInput v-model="monfForm.filePath" dense outlined label="Путь Excel" />
            </div>
            <div class="col-4">
              <QInput v-model="monfForm.sheet" dense outlined label="Лист" />
            </div>
            <div class="col-3">
              <QInput v-model="monfForm.limColumn" dense outlined label="Якорь колонки лимита" />
            </div>
            <div class="col-3">
              <QInput
                v-model="monfForm.branchColumn"
                dense
                outlined
                label="Колонка филиала"
                hint="пусто = не читать"
                data-test="investment-programs-monf-branch-column"
              />
            </div>
            <div class="col-2">
              <QInput
                v-model.number="monfForm.sumFirst"
                dense
                outlined
                type="number"
                label="SumFirst"
              />
            </div>
            <div class="col-2 flex items-center">
              <QBtn
                dense
                outline
                no-caps
                :color="monfForm.quarter ? 'primary' : 'grey'"
                :label="monfForm.quarter ? 'Q+M (16)' : '12 M'"
                data-test="investment-programs-monf-quarter"
                @click="monfForm.quarter = !monfForm.quarter"
              />
            </div>
            <div class="col-6">
              <QSelect
                :model-value="monfStcFilterPreset"
                dense
                outlined
                emit-value
                map-options
                label="PART stCost (фильтр)"
                :options="monfStcFilterOptions"
                data-test="investment-programs-monf-stc-filter"
                @update:model-value="onMonfStcFilter"
              />
            </div>
            <div class="col-12">
              <QInput
                v-model="monfForm.note"
                dense
                outlined
                type="textarea"
                autogrow
                label="Заметка"
              />
            </div>
          </div>

          <QTabs
            v-model="generalSubTab"
            dense
            class="text-primary shrink-0 q-mt-sm"
            data-test="investment-programs-monf-general-subtabs"
          >
            <QTab name="aliases" label="Алиасы филиалов" />
            <QTab name="fsh" label="Окна схем" />
          </QTabs>
          <QTabPanels v-model="generalSubTab" animated class="bg-transparent col column">
            <QTabPanel name="aliases" class="q-pa-none column fill-pane no-wrap">
              <div class="text-caption q-mb-xs shrink-0">
                Зона агента
                {{ monfAliasAgKey != null ? monfAliasAgKey : '— (выберите UtPl)' }}
              </div>
              <div class="row q-col-gutter-xs items-end q-mb-xs shrink-0">
                <div class="col-4">
                  <QInput
                    v-model="aliasForm.alias"
                    dense
                    outlined
                    label="Алиас Excel"
                    :disable="monfAliasAgKey == null"
                  />
                </div>
                <div class="col-3">
                  <QInput
                    v-model.number="aliasForm.ogKey"
                    dense
                    outlined
                    type="number"
                    label="ogKey филиала"
                    :disable="monfAliasAgKey == null"
                  />
                </div>
                <div class="col-3">
                  <QInput
                    v-model="aliasForm.note"
                    dense
                    outlined
                    label="Заметка"
                    :disable="monfAliasAgKey == null"
                  />
                </div>
                <div class="col-2">
                  <QBtn
                    unelevated
                    color="primary"
                    no-caps
                    dense
                    class="full-width"
                    label="Добавить"
                    :disable="monfAliasAgKey == null || !aliasForm.alias.trim() || !aliasForm.ogKey"
                    :loading="aliasBusy"
                    data-test="investment-programs-monf-alias-add"
                    @click="onAddAlias"
                  />
                </div>
              </div>
              <FemsqTable
                class="col"
                root-class="col"
                dense
                flat
                bordered
                fill
                row-key="id"
                :rows="monfAliases"
                :columns="aliasColumns"
                :loading="aliasBusy"
                data-test="investment-programs-monf-aliases"
              >
                <template #body-cell-actions="props">
                  <QTd :props="props">
                    <QBtn
                      flat
                      dense
                      round
                      size="sm"
                      icon="delete"
                      color="negative"
                      :disable="aliasBusy"
                      @click="onDeleteAlias(props.row.id)"
                    />
                  </QTd>
                </template>
              </FemsqTable>
            </QTabPanel>

            <QTabPanel name="fsh" class="q-pa-none column fill-pane no-wrap">
              <div class="row q-col-gutter-xs items-end q-mb-xs shrink-0">
                <div class="col-4">
                  <QSelect
                    v-model="shForm.schemeKey"
                    dense
                    outlined
                    emit-value
                    map-options
                    label="Схема (ipgSh)"
                    :options="schemeOptions"
                  />
                </div>
                <div class="col-2">
                  <QInput v-model.number="shForm.num" dense outlined type="number" label="№" />
                </div>
                <div class="col-2">
                  <QInput
                    v-model.number="shForm.startRow"
                    dense
                    outlined
                    type="number"
                    label="Start"
                  />
                </div>
                <div class="col-2">
                  <QInput
                    v-model.number="shForm.endRow"
                    dense
                    outlined
                    type="number"
                    label="End"
                  />
                </div>
                <div class="col-2">
                  <QBtn
                    unelevated
                    color="primary"
                    no-caps
                    dense
                    class="full-width"
                    label="Добавить"
                    :disable="!canAddSh"
                    :loading="shBusy"
                    data-test="investment-programs-monf-sh-add"
                    @click="onAddSh"
                  />
                </div>
                <div class="col-12">
                  <QInput v-model="shForm.note" dense outlined label="Заметка окна" />
                </div>
              </div>
              <FemsqTable
                class="col"
                root-class="col"
                dense
                flat
                bordered
                fill
                row-key="id"
                :rows="shRows"
                :columns="shColumns"
                :loading="shBusy"
                data-test="investment-programs-monf-sh-table"
              >
                <template #body-cell-scheme="props">
                  <QTd :props="props">{{ schemeLabel(props.row.schemeKey) }}</QTd>
                </template>
                <template #body-cell-actions="props">
                  <QTd :props="props">
                    <QBtn
                      flat
                      dense
                      round
                      size="sm"
                      icon="delete"
                      color="negative"
                      :disable="shBusy"
                      @click="onDeleteSh(props.row.id)"
                    />
                  </QTd>
                </template>
              </FemsqTable>
            </QTabPanel>
          </QTabPanels>
        </template>
        <div v-else class="investment-programs-muted q-mt-sm">
          Выберите карточку Monf или создайте новую строку (нужна сессия load).
        </div>
      </QTabPanel>

      <!-- Ход: пайплайн + лог -->
      <QTabPanel name="run" class="q-pa-none column fill-pane no-wrap">
        <div
          class="row items-center q-gutter-xs no-wrap shrink-0 q-mb-xs investment-programs-load-toolbar"
          data-test="investment-programs-monf-toolbar"
        >
          <QBtn
            unelevated
            color="secondary"
            no-caps
            dense
            label="Разобрать"
            :loading="monfStore.parsing"
            :disable="!monfStore.selected || !monfForm.filePath || monfStore.busy"
            data-test="investment-programs-monf-parse"
            @click="onParseMonf"
          />
          <QBtn
            outline
            color="secondary"
            no-caps
            dense
            label="ProgPrep"
            :loading="monfStore.progPrepping"
            :disable="!monfStore.selected || !monfForm.filePath || monfStore.busy"
            data-test="investment-programs-monf-progprep"
            @click="onProgPrepMonf"
          />
          <QBtn
            outline
            color="secondary"
            no-caps
            dense
            label="Проверить"
            :loading="monfStore.applying"
            :disable="!monfStore.selected || monfForm.utPlKey == null || monfStore.busy"
            data-test="investment-programs-monf-apply-dry"
            @click="onApplyMonfDry"
          />
          <QBtn
            unelevated
            color="secondary"
            no-caps
            dense
            label="Применить"
            :loading="monfStore.applying"
            :disable="!monfStore.selected || monfForm.utPlKey == null || monfStore.busy"
            data-test="investment-programs-monf-apply"
            @click="onApplyMonf"
          />
          <QBtn
            outline
            color="primary"
            no-caps
            dense
            label="Сравнить"
            :loading="monfStore.comparing"
            :disable="!monfStore.selected || monfForm.utPlKey == null || monfStore.busy"
            data-test="investment-programs-monf-compare"
            @click="onCompareMonf"
          />
        </div>
        <div
          class="text-caption shrink-0 ellipsis investment-programs-apply-summary"
          :class="monfSummaryToneClass"
          data-test="investment-programs-monf-summary"
        >
          <template v-if="monfStore.parseResult">
            parse: hits={{ monfStore.parseResult.codeHits }} · loaded={{
              monfStore.parseResult.loadedCount
            }}
            · skipped={{ monfStore.parseResult.skippedCount }}
          </template>
          <template v-if="monfStore.progPrepResult">
            <span v-if="monfStore.parseResult"> · </span>
            prep: ROOT={{ monfStore.progPrepResult.rootCount }} · H fixed={{
              monfStore.progPrepResult.hFixed
            }}
            · blocked={{ monfStore.progPrepResult.hBlocked }}
          </template>
          <template v-if="monfStore.applyResult">
            <span v-if="monfStore.parseResult || monfStore.progPrepResult"> · </span>
            apply{{ monfStore.applyResult.dryRun ? ' (dry)' : '' }}:
            {{ monfStore.applyResult.appliedCount }}/{{ monfStore.applyResult.parsedCount }}
            · err={{ monfStore.applyResult.errorCount }}
          </template>
          <template v-if="monfStore.compareResult">
            <span
              v-if="
                monfStore.parseResult || monfStore.progPrepResult || monfStore.applyResult
              "
            >
              ·
            </span>
            compare: T={{ monfStore.compareResult.axisTOkCount }}/{{
              monfStore.compareResult.rowCount
            }}
            · Ex={{ monfStore.compareResult.excelOkCount }} · G-ip={{
              monfStore.compareResult.gipOkCount
            }}
            · PART={{ monfStore.compareResult.partOkCount }}/{{
              monfStore.compareResult.partCount
            }}
          </template>
          <template
            v-if="
              !monfStore.parseResult &&
              !monfStore.progPrepResult &&
              !monfStore.applyResult &&
              !monfStore.compareResult
            "
          >
            Настройте Monf на «Общей», затем запустите шаг пайплайна.
          </template>
        </div>
        <div
          class="col column no-wrap q-mt-xs investment-programs-load-log-wrap"
          data-test="investment-programs-monf-log"
        >
          <div class="text-subtitle2 q-mb-xs shrink-0">Ход загрузки</div>
          <div class="col scroll investment-programs-load-log">
            <div class="audit-log-surface">
              <div
                v-if="monfStore.logHtml"
                class="audit-log-html"
                v-html="monfStore.logHtml"
              />
              <div v-else class="audit-log-empty text-body2">
                Журнал появится после «Разобрать» / ProgPrep / «Проверить» / «Применить» /
                «Сравнить».
              </div>
            </div>
          </div>
        </div>
      </QTabPanel>

      <QTabPanel name="coverage" class="q-pa-md">
        <div class="investment-programs-muted" data-test="investment-programs-monf-coverage-stub">
          Покрытие (Rslt) — §6.11. Заглушка каркаса; реализация после индексов и GraphQL.
        </div>
      </QTabPanel>
    </QTabPanels>
  </div>
</template>

<script setup lang="ts">
/**
 * Вкладка «Загрузка помесячных планов» — раскладка §6.12.
 */
import { computed, onMounted, reactive, ref, watch } from 'vue';
import {
  QBanner,
  QBtn,
  QInput,
  QSelect,
  QTab,
  QTabPanel,
  QTabPanels,
  QTabs,
  QTd,
  useQuasar
} from 'quasar';
import {
  FemsqCardStrip,
  FemsqTable,
  actionsColumn,
  type FemsqTableColumn
} from 'fequlib';

import { useIpgLeavesStore } from '@/stores/ipg-leaves';
import { useImpIpgLoadMonfStore } from '@/stores/imp-ipg-load-monf';
import { useIpgUtPlStore } from '@/stores/ipg-utpl';
import {
  createIpgLdMOgAlias,
  deleteIpgLdMOgAlias,
  fetchIpgLdMOgAliases,
  type IpgLdMOgAliasDto
} from '@/api/ipg-ldm-og-alias-api';
import {
  createImpIpgLoadMonfSh,
  deleteImpIpgLoadMonfSh,
  fetchImpIpgLoadMonfShs,
  type ImpIpgLoadMonfShDto
} from '@/api/imp-ipg-load-monf-api';

const store = useIpgLeavesStore();
const monfStore = useImpIpgLoadMonfStore();
const utPlStore = useIpgUtPlStore();
const $q = useQuasar();

const ldmTab = ref<'general' | 'run' | 'coverage'>('general');
const generalSubTab = ref<'aliases' | 'fsh'>('aliases');

const monfForm = reactive({
  name: '',
  filePath: '',
  sheet: '',
  limColumn: '',
  branchColumn: '',
  quarter: true,
  sumFirst: null as number | null,
  utPlKey: null as number | null,
  note: ''
});

const monfAliases = ref<IpgLdMOgAliasDto[]>([]);
const aliasBusy = ref(false);
const aliasForm = reactive({
  alias: '',
  ogKey: null as number | null,
  note: ''
});

const shRows = ref<ImpIpgLoadMonfShDto[]>([]);
const shBusy = ref(false);
const shForm = reactive({
  schemeKey: 1 as number,
  num: 1,
  startRow: 1,
  endRow: 100,
  note: ''
});

const selectedLoadKey = computed(
  () => monfStore.filterLoadKey ?? store.selectedLoadKey
);

const utPlPlanOptions = computed(() =>
  utPlStore.plans.map((p) => ({
    label: `${p.iuplKey} · ${p.iuplNm || '—'} · ag=${p.iuplAg}`,
    value: p.iuplKey
  }))
);

const schemeOptions = computed(() =>
  store.schemes.map((s) => ({ label: `${s.ipgsKey} · ${s.ipgsNm}`, value: s.ipgsKey }))
);

const monfStcFilterOptions = [
  { label: 'ALL — все stCost', value: 'ALL' },
  { label: 'Тройка 195+172+187', value: 'TRIPLET' }
];

const monfStcFilterPreset = computed(() => {
  const raw = monfStore.selected?.stcFilter;
  if (raw == null || raw === '' || raw === 'ALL') {
    return 'ALL';
  }
  if (raw === 'TRIPLET') {
    return 'TRIPLET';
  }
  return 'ALL';
});

const monfAliasAgKey = computed(() => {
  const utPlKey = monfForm.utPlKey;
  if (utPlKey == null) {
    return null;
  }
  return utPlStore.plans.find((p) => p.iuplKey === utPlKey)?.iuplAg ?? null;
});

const monfSummaryToneClass = computed(() => {
  if (monfStore.applyResult && monfStore.applyResult.errorCount > 0) {
    return 'text-negative';
  }
  if (monfStore.compareResult || monfStore.progPrepResult || monfStore.parseResult) {
    return 'text-positive';
  }
  return 'investment-programs-muted';
});

const canAddSh = computed(
  () =>
    monfStore.selectedId != null &&
    shForm.schemeKey != null &&
    shForm.startRow > 0 &&
    shForm.endRow >= shForm.startRow
);

const aliasColumns: FemsqTableColumn<IpgLdMOgAliasDto>[] = [
  { name: 'alias', label: 'Алиас', field: 'alias', align: 'left' },
  { name: 'ogKey', label: 'ogKey', field: 'ogKey', align: 'right' },
  { name: 'note', label: 'Заметка', field: 'note', align: 'left' },
  actionsColumn<IpgLdMOgAliasDto>()
];

const shColumns: FemsqTableColumn<ImpIpgLoadMonfShDto>[] = [
  { name: 'id', label: 'id', field: 'id', align: 'right' },
  { name: 'scheme', label: 'Схема', field: 'schemeKey', align: 'left' },
  { name: 'num', label: '№', field: 'num', align: 'right' },
  { name: 'startRow', label: 'Start', field: 'startRow', align: 'right' },
  { name: 'endRow', label: 'End', field: 'endRow', align: 'right' },
  { name: 'note', label: 'Заметка', field: 'note', align: 'left' },
  actionsColumn<ImpIpgLoadMonfShDto>()
];

function schemeLabel(schemeKey: number): string {
  const hit = store.schemes.find((s) => s.ipgsKey === schemeKey);
  return hit ? `${hit.ipgsKey} · ${hit.ipgsNm}` : String(schemeKey);
}

function syncMonfForm(): void {
  const row = monfStore.selected;
  if (row == null) {
    monfForm.name = '';
    monfForm.filePath = '';
    monfForm.sheet = '';
    monfForm.limColumn = '';
    monfForm.branchColumn = '';
    monfForm.quarter = true;
    monfForm.sumFirst = null;
    monfForm.utPlKey = null;
    monfForm.note = '';
    monfAliases.value = [];
    shRows.value = [];
    return;
  }
  monfForm.name = row.name ?? '';
  monfForm.filePath = row.filePath ?? '';
  monfForm.sheet = row.sheet ?? '';
  monfForm.limColumn = row.limColumn ?? '';
  monfForm.branchColumn = row.branchColumn ?? '';
  monfForm.quarter = row.quarter !== false;
  monfForm.sumFirst = row.sumFirst ?? null;
  monfForm.utPlKey = row.utPlKey ?? null;
  monfForm.note = row.note ?? '';
  void refreshAliases();
  void refreshSh();
}

async function refreshAliases(): Promise<void> {
  const agKey = monfAliasAgKey.value;
  if (agKey == null) {
    monfAliases.value = [];
    return;
  }
  try {
    monfAliases.value = await fetchIpgLdMOgAliases(agKey);
  } catch (err) {
    monfAliases.value = [];
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка загрузки алиасов'
    });
  }
}

async function refreshSh(): Promise<void> {
  if (monfStore.selectedId == null) {
    shRows.value = [];
    return;
  }
  shBusy.value = true;
  try {
    shRows.value = await fetchImpIpgLoadMonfShs(monfStore.selectedId);
  } catch (err) {
    shRows.value = [];
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка загрузки окон схем'
    });
  } finally {
    shBusy.value = false;
  }
}

async function onRefresh(): Promise<void> {
  if (store.selectedIpgKey == null) {
    return;
  }
  await store.fetchLoads(store.selectedIpgKey);
  await monfStore.loadForIpg(store.selectedIpgKey);
  if (store.selectedLoadKey != null) {
    monfStore.setLoadFilter(store.selectedLoadKey);
  }
  syncMonfForm();
}

function onSelectLoad(id: number | string | null): void {
  const key = id == null ? null : Number(id);
  monfStore.setLoadFilter(key);
  if (key != null) {
    store.selectLoad(key);
  }
  if (
    monfStore.selectedId != null &&
    !monfStore.filteredRows.some((r) => r.id === monfStore.selectedId)
  ) {
    monfStore.select(null);
    syncMonfForm();
  }
}

function onSelectMonf(id: number | string | null): void {
  monfStore.select(id == null ? null : Number(id));
  syncMonfForm();
}

async function openCreateMonf(): Promise<void> {
  const loadKey = selectedLoadKey.value;
  if (loadKey == null) {
    $q.notify({ type: 'warning', message: 'Выберите сессию load' });
    return;
  }
  try {
    const created = await monfStore.create({
      loadKey,
      name: `Monf ${new Date().toISOString().slice(0, 16)}`,
      quarter: true,
      limColumn: 'лимит'
    });
    syncMonfForm();
    ldmTab.value = 'general';
    $q.notify({ type: 'positive', message: `Monf ${created.id} создан` });
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка создания Monf' });
  }
}

async function onSaveMonf(): Promise<void> {
  if (monfStore.selectedId == null) {
    return;
  }
  if (!monfForm.name.trim()) {
    $q.notify({ type: 'warning', message: 'Наименование обязательно' });
    return;
  }
  try {
    await monfStore.update(monfStore.selectedId, {
      name: monfForm.name.trim(),
      filePath: monfForm.filePath || null,
      sheet: monfForm.sheet || null,
      limColumn: monfForm.limColumn || null,
      branchColumn: monfForm.branchColumn || null,
      quarter: monfForm.quarter,
      sumFirst: monfForm.sumFirst,
      utPlKey: monfForm.utPlKey,
      note: monfForm.note || null
    });
    syncMonfForm();
    $q.notify({ type: 'positive', message: 'Monf сохранён' });
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка сохранения Monf' });
  }
}

async function onDeleteMonf(): Promise<void> {
  if (monfStore.selectedId == null) {
    return;
  }
  try {
    const id = monfStore.selectedId;
    await monfStore.remove(id);
    syncMonfForm();
    $q.notify({ type: 'positive', message: `Monf ${id} удалён` });
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка удаления Monf' });
  }
}

async function onMonfStcFilter(value: string | null): Promise<void> {
  if (monfStore.selectedId == null) {
    return;
  }
  try {
    await monfStore.setStcFilter(value === 'ALL' || value == null ? 'ALL' : value);
    $q.notify({ type: 'positive', message: `Фильтр PART: ${value || 'ALL'}` });
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка фильтра PART' });
  }
}

async function onAddAlias(): Promise<void> {
  const agKey = monfAliasAgKey.value;
  if (agKey == null || !aliasForm.alias.trim() || !aliasForm.ogKey) {
    return;
  }
  aliasBusy.value = true;
  try {
    await createIpgLdMOgAlias({
      agKey,
      alias: aliasForm.alias.trim(),
      ogKey: Number(aliasForm.ogKey),
      note: aliasForm.note || null
    });
    aliasForm.alias = '';
    aliasForm.ogKey = null;
    aliasForm.note = '';
    await refreshAliases();
    $q.notify({ type: 'positive', message: 'Алиас добавлен' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка создания алиаса'
    });
  } finally {
    aliasBusy.value = false;
  }
}

async function onDeleteAlias(id: number): Promise<void> {
  aliasBusy.value = true;
  try {
    await deleteIpgLdMOgAlias(id);
    await refreshAliases();
    $q.notify({ type: 'positive', message: 'Алиас удалён' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка удаления алиаса'
    });
  } finally {
    aliasBusy.value = false;
  }
}

async function onAddSh(): Promise<void> {
  if (monfStore.selectedId == null || !canAddSh.value) {
    return;
  }
  shBusy.value = true;
  try {
    await createImpIpgLoadMonfSh({
      monfKey: monfStore.selectedId,
      schemeKey: shForm.schemeKey,
      num: shForm.num,
      startRow: shForm.startRow,
      endRow: shForm.endRow,
      note: shForm.note || null
    });
    await refreshSh();
    $q.notify({ type: 'positive', message: 'Окно схемы добавлено' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка создания окна'
    });
  } finally {
    shBusy.value = false;
  }
}

async function onDeleteSh(id: number): Promise<void> {
  shBusy.value = true;
  try {
    await deleteImpIpgLoadMonfSh(id);
    await refreshSh();
    $q.notify({ type: 'positive', message: 'Окно удалено' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка удаления окна'
    });
  } finally {
    shBusy.value = false;
  }
}

async function saveMonfForm(): Promise<void> {
  if (monfStore.selectedId == null) {
    return;
  }
  await monfStore.update(monfStore.selectedId, {
    name: monfForm.name.trim() || 'Monf',
    filePath: monfForm.filePath || null,
    sheet: monfForm.sheet || null,
    limColumn: monfForm.limColumn || null,
    branchColumn: monfForm.branchColumn || null,
    quarter: monfForm.quarter,
    sumFirst: monfForm.sumFirst,
    utPlKey: monfForm.utPlKey,
    note: monfForm.note || null
  });
}

async function onParseMonf(): Promise<void> {
  if (monfStore.selectedId == null) {
    return;
  }
  if (!monfForm.filePath.trim()) {
    $q.notify({ type: 'warning', message: 'Укажите путь Excel' });
    return;
  }
  try {
    await saveMonfForm();
    const result = await monfStore.parse(monfForm.filePath);
    syncMonfForm();
    if (result) {
      $q.notify({
        type: 'positive',
        message: `Разбор: loaded=${result.loadedCount}, skipped=${result.skippedCount}`
      });
    }
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка разбора Monf' });
  }
}

async function onProgPrepMonf(): Promise<void> {
  if (monfStore.selectedId == null) {
    return;
  }
  if (!monfForm.filePath.trim()) {
    $q.notify({ type: 'warning', message: 'Укажите путь Excel' });
    return;
  }
  try {
    await saveMonfForm();
    const result = await monfStore.progPrep();
    syncMonfForm();
    if (result) {
      $q.notify({
        type: result.hBlocked > 0 || result.problems.length > 0 ? 'warning' : 'positive',
        message: `ProgPrep: ROOT=${result.rootCount}, H fixed=${result.hFixed}, blocked=${result.hBlocked}`
      });
    }
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка ProgPrep Monf' });
  }
}

async function onCompareMonf(): Promise<void> {
  if (monfStore.selectedId == null) {
    return;
  }
  if (monfForm.utPlKey == null) {
    $q.notify({ type: 'warning', message: 'Выберите план UtPl' });
    return;
  }
  try {
    await saveMonfForm();
    const result = await monfStore.compare();
    syncMonfForm();
    if (result) {
      $q.notify({
        type: 'positive',
        message: `Compare: T=${result.axisTOkCount}/${result.rowCount}`
      });
    }
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка compare Monf' });
  }
}

async function onApplyMonfDry(): Promise<void> {
  await runApplyMonf(true);
}

async function onApplyMonf(): Promise<void> {
  await runApplyMonf(false);
}

async function runApplyMonf(dryRun: boolean): Promise<void> {
  if (monfStore.selectedId == null) {
    return;
  }
  if (monfForm.utPlKey == null) {
    $q.notify({ type: 'warning', message: 'Выберите план UtPl' });
    return;
  }
  try {
    await saveMonfForm();
    const result = await monfStore.apply(dryRun);
    syncMonfForm();
    if (result) {
      $q.notify({
        type: result.errorCount > 0 ? 'warning' : 'positive',
        message: `${dryRun ? 'Проверка' : 'Применение'}: ${result.appliedCount}/${result.parsedCount}`
      });
    }
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка apply Monf' });
  }
}

watch(monfAliasAgKey, () => {
  void refreshAliases();
});

watch(
  () => store.selectedIpgKey,
  async (ipgKey) => {
    monfStore.reset();
    syncMonfForm();
    if (ipgKey == null) {
      return;
    }
    if (store.loads.length === 0) {
      await store.fetchLoads(ipgKey);
    }
    if (store.schemes.length === 0) {
      await store.loadSchemes();
    }
    if (utPlStore.plans.length === 0) {
      await utPlStore.loadPlans(ipgKey);
    }
    await monfStore.loadForIpg(ipgKey);
    if (store.selectedLoadKey != null) {
      monfStore.setLoadFilter(store.selectedLoadKey);
    }
    syncMonfForm();
  }
);

onMounted(async () => {
  if (store.schemes.length === 0) {
    await store.loadSchemes();
  }
  if (store.selectedIpgKey != null) {
    if (store.loads.length === 0) {
      await store.fetchLoads(store.selectedIpgKey);
    }
    if (utPlStore.plans.length === 0) {
      await utPlStore.loadPlans(store.selectedIpgKey);
    }
    await monfStore.loadForIpg(store.selectedIpgKey);
    if (store.selectedLoadKey != null && monfStore.filterLoadKey == null) {
      monfStore.setLoadFilter(store.selectedLoadKey);
    }
    syncMonfForm();
  }
});
</script>
