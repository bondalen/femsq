<template>
  <div class="column fill-pane no-wrap q-pa-sm" data-test="investment-programs-plans-panel">
    <!-- Верх: FemsqTable планов -->
    <div class="row items-center q-gutter-sm shrink-0 q-mb-xs">
      <div class="text-subtitle2">Планы (UtPl)</div>
      <QSpace />
      <QBadge
        v-if="utPlStore.grid"
        :color="utPlStore.grid.gAggOk ? 'positive' : 'negative'"
        :label="utPlStore.grid.gAggOk ? 'G-agg OK' : 'G-agg FAIL'"
      />
      <QBtn
        dense
        flat
        no-caps
        icon="refresh"
        label="Обновить"
        :loading="utPlStore.loading || groupsBusy"
        data-test="investment-programs-plans-refresh"
        @click="onRefresh"
      />
      <QBtn
        dense
        unelevated
        color="primary"
        no-caps
        label="Новый план"
        data-test="investment-programs-plans-create"
        @click="createUtPlOpen = true"
      />
    </div>

    <QSplitter
      v-model="plansSplit"
      horizontal
      :limits="[18, 82]"
      class="plans-splitter col"
      separator-class="plans-split-sep"
      data-test="investment-programs-plans-splitter"
    >
      <template #before>
        <div class="plans-table-pane column fill-pane no-wrap">
          <FemsqTable
            class="plans-table col"
            dense
            flat
            bordered
            fill
            row-key="iuplKey"
            :rows="utPlStore.plans"
            :columns="planColumns"
            :loading="utPlStore.loading"
            selection="single"
            v-model:selected="selectedPlanRows"
            data-test="investment-programs-plans-table"
            @row-click="onPlanRowClick"
          />
        </div>
      </template>

      <template #after>
        <div class="plans-detail-pane column fill-pane no-wrap">
          <!-- §6.13 решение A: подвкладки Лимиты | Группы -->
          <QTabs
            v-model="plansSubTab"
            dense
            class="text-primary shrink-0"
            data-test="investment-programs-plans-subtabs"
          >
            <QTab name="limits" label="Лимиты" data-test="investment-programs-plans-tab-limits" />
            <QTab name="groups" label="Группы" data-test="investment-programs-plans-tab-groups" />
          </QTabs>
          <QTabPanels v-model="plansSubTab" animated class="bg-transparent col column q-pt-xs">
            <QTabPanel name="limits" class="q-pa-none column fill-pane no-wrap">
              <div class="row q-col-gutter-sm items-end shrink-0">
                <div class="col-7">
                  <QSelect
                    :model-value="utPlStore.selectedIpgpKey"
                    dense
                    outlined
                    emit-value
                    map-options
                    clearable
                    :options="utPlPointOptions"
                    label="Пункт ИП (для LmMn)"
                    data-test="investment-programs-plans-point"
                    @update:model-value="onSelectUtPlPoint"
                  />
                </div>
                <div v-if="utPlStore.error" class="col-12 text-negative text-body2">
                  {{ utPlStore.error }}
                </div>
                <div v-if="utPlStore.grid" class="col-12 text-caption text-grey-7">
                  UtPlP={{ utPlStore.grid.plPnKey }} · limYear(212)={{
                    formatMlnOrDash(utPlStore.grid.limYear)
                  }}
                </div>
              </div>

              <div v-if="utPlStore.grid" class="q-mt-xs col scroll">
                <table class="utpl-lmmn-table" data-test="investment-programs-plans-grid">
                  <thead>
                    <tr>
                      <th>М</th>
                      <th>212</th>
                      <th>195</th>
                      <th>172</th>
                      <th>187</th>
                      <th>agg</th>
                      <th></th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="row in utPlEditRows" :key="row.month">
                      <td>{{ row.month }}</td>
                      <td><FemsqMoneyInput v-model="row.lim212" unit="mln" /></td>
                      <td><FemsqMoneyInput v-model="row.lim195" unit="mln" /></td>
                      <td><FemsqMoneyInput v-model="row.lim172" unit="mln" /></td>
                      <td><FemsqMoneyInput v-model="row.lim187" unit="mln" /></td>
                      <td class="text-caption">{{ row.aggCode }}</td>
                      <td>
                        <QBtn
                          dense
                          flat
                          no-caps
                          color="primary"
                          label="Сохранить"
                          :loading="utPlStore.mutating"
                          :data-test="`investment-programs-plans-save-m${row.month}`"
                          @click="onSaveUtPlMonth(row)"
                        />
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>
              <div v-else class="investment-programs-muted text-caption q-mt-xs shrink-0">
                Выберите план в таблице и пункт — откроется грид месяц × stCost.
              </div>
            </QTabPanel>

            <QTabPanel name="groups" class="q-pa-none column fill-pane no-wrap">
              <div class="row items-center q-gutter-xs shrink-0">
                <div class="text-subtitle2">Группы планов</div>
                <QSpace />
                <QInput
                  v-model="groupForm.name"
                  dense
                  outlined
                  label="Новая группа"
                  style="min-width: 220px"
                  data-test="investment-programs-groups-name"
                />
                <QBtn
                  dense
                  unelevated
                  color="primary"
                  no-caps
                  label="Добавить"
                  :loading="groupsBusy"
                  :disable="!groupForm.name.trim() || ipgKey == null"
                  data-test="investment-programs-groups-add"
                  @click="onCreateGroup"
                />
              </div>
              <div class="row q-col-gutter-xs items-end q-mt-xs shrink-0">
                <div class="col-5">
                  <QSelect
                    v-model="memberForm.groupKey"
                    dense
                    outlined
                    emit-value
                    map-options
                    clearable
                    :options="groupSelectOptions"
                    label="Группа"
                    data-test="investment-programs-groups-target"
                  />
                </div>
                <div class="col-5">
                  <QSelect
                    v-model="memberForm.plKey"
                    dense
                    outlined
                    emit-value
                    map-options
                    clearable
                    :options="utPlPlanOptions"
                    label="План в группу"
                    data-test="investment-programs-groups-plan"
                  />
                </div>
                <div class="col-2">
                  <QBtn
                    dense
                    outline
                    color="primary"
                    no-caps
                    class="full-width"
                    label="В состав"
                    :loading="groupsBusy"
                    :disable="memberForm.groupKey == null || memberForm.plKey == null"
                    data-test="investment-programs-groups-add-member"
                    @click="onAddMember"
                  />
                </div>
              </div>

              <div v-if="selectedGroupActions" class="row q-gutter-xs q-mt-xs shrink-0">
                <QBtn
                  v-if="selectedGroupActions.type === 'group'"
                  dense
                  outline
                  color="negative"
                  no-caps
                  label="Удалить группу"
                  :loading="groupsBusy"
                  data-test="investment-programs-groups-delete"
                  @click="onDeleteGroup(selectedGroupActions.groupKey)"
                />
                <QBtn
                  v-else
                  dense
                  outline
                  color="negative"
                  no-caps
                  label="Убрать из группы"
                  :loading="groupsBusy"
                  data-test="investment-programs-groups-remove-member"
                  @click="onRemoveMember(selectedGroupActions.memberKey)"
                />
              </div>

              <FemsqTreeList
                class="col q-mt-xs"
                fill
                title="Группа → планы"
                :nodes="groupTreeNodes"
                node-key="key"
                children-key="children"
                leaf-key="leaf"
                :columns="groupTreeColumns"
                :show-filter="false"
                :show-column-filters="false"
                expand-on-click
                v-model:selected-key="selectedGroupNodeKey"
                data-test="investment-programs-groups-tree"
              >
                <template #empty>Нет групп для этой ИП</template>
              </FemsqTreeList>
            </QTabPanel>
          </QTabPanels>
        </div>
      </template>
    </QSplitter>

    <QDialog v-model="createUtPlOpen" persistent @show="onCreateUtPlDialogShow">
      <QCard style="min-width: 420px; max-width: 520px">
        <QCardSection class="text-h6">Новый план агента</QCardSection>
        <QCardSection class="row q-col-gutter-sm">
          <div class="col-12">
            <div class="text-caption text-grey-7 q-mb-xs">Агент</div>
            <QInput
              v-model="agentFilter"
              dense
              outlined
              clearable
              label="Фильтр агента"
              class="q-mb-xs"
              data-test="investment-programs-plans-create-agent-filter"
            />
            <QList
              bordered
              dense
              class="scroll"
              style="max-height: 220px"
              data-test="investment-programs-plans-create-agent-list"
            >
              <QItem v-if="agentsLoading">
                <QItemSection class="text-grey-7">Загрузка агентов…</QItemSection>
              </QItem>
              <template v-else>
                <QItem
                  v-for="opt in filteredAgentOptions"
                  :key="opt.value"
                  tag="label"
                  clickable
                  dense
                >
                  <QItemSection side top>
                    <QCheckbox
                      :model-value="createUtPlForm.agKey === opt.value"
                      dense
                      :data-test="`investment-programs-plans-create-agent-${opt.value}`"
                      @update:model-value="(v) => onToggleCreateAgent(opt.value, v)"
                    />
                  </QItemSection>
                  <QItemSection>
                    <QItemLabel>{{ opt.label }}</QItemLabel>
                  </QItemSection>
                </QItem>
                <QItem v-if="filteredAgentOptions.length === 0">
                  <QItemSection class="text-grey-7">Нет агентов</QItemSection>
                </QItem>
              </template>
            </QList>
          </div>
          <div class="col-6">
            <QInput
              v-model="createUtPlForm.date"
              dense
              outlined
              type="date"
              label="Дата плана"
              data-test="investment-programs-plans-create-date"
            />
          </div>
          <div class="col-12">
            <QInput
              v-model="createUtPlForm.name"
              dense
              outlined
              label="Наименование"
              data-test="investment-programs-plans-create-name"
            />
          </div>
        </QCardSection>
        <QCardActions align="right">
          <QBtn flat no-caps label="Отмена" v-close-popup :disable="utPlStore.mutating" />
          <QBtn
            color="primary"
            unelevated
            no-caps
            label="Создать"
            :loading="utPlStore.mutating"
            :disable="createUtPlForm.agKey == null"
            data-test="investment-programs-plans-create-submit"
            @click="submitCreateUtPl"
          />
        </QCardActions>
      </QCard>
    </QDialog>
  </div>
</template>

<script setup lang="ts">
/**
 * Вкладка «Планы»: FemsqTable UtPl; подвкладки Лимиты | Группы (§6.13 решение A).
 */
import { computed, reactive, ref, watch } from 'vue';
import {
  QBadge,
  QBtn,
  QCard,
  QCardActions,
  QCardSection,
  QCheckbox,
  QDialog,
  QInput,
  QItem,
  QItemLabel,
  QItemSection,
  QList,
  QSelect,
  QSpace,
  QSplitter,
  QTab,
  QTabPanel,
  QTabPanels,
  QTabs,
  useQuasar
} from 'quasar';
import {
  FemsqTable,
  FemsqTreeList,
  formatMlnOrDash,
  type FemsqTableColumn,
  type FemsqTreeKey,
  type FemsqTreeListColumn
} from 'fequlib';

import FemsqMoneyInput from '@/components/FemsqMoneyInput.vue';
import { getOgAgCsLookups } from '@/api/construction-sites-api';
import {
  addIpgUtPlGrMember,
  createIpgUtPlGr,
  deleteIpgUtPlGr,
  fetchIpgUtPlGrByIpg,
  removeIpgUtPlGrMember,
  type IpgUtPlGrDto
} from '@/api/ipg-utpl-gr-api';
import type { IpgUtPlDto } from '@/api/ipg-utpl-api';
import { useIpgLeavesStore } from '@/stores/ipg-leaves';
import { useIpgUtPlStore } from '@/stores/ipg-utpl';
import { formatUtPlLookupLabel } from '@/utils/utpl-lookup-label';

/** Узел дерева групп (группа → планы). */
interface PlanGroupTreeNode {
  key: string;
  kind: 'folder' | 'record';
  label: string;
  groupKey?: number;
  memberKey?: number;
  plKey?: number;
  leaf?: boolean;
  children?: PlanGroupTreeNode[];
}

const store = useIpgLeavesStore();
const utPlStore = useIpgUtPlStore();
const $q = useQuasar();

const ipgKey = computed(() => store.selectedIpgKey);

/** Доля высоты верхней панели (таблица планов), %. */
const plansSplit = ref(38);

/** Подвкладка под таблицей планов: лимиты LmMn | группы. */
const plansSubTab = ref<'limits' | 'groups'>('limits');

const createUtPlOpen = ref(false);
const createUtPlForm = reactive({
  agKey: null as number | null,
  date: '' as string,
  name: ''
});
const agentFilter = ref('');
const agentOptions = ref<{ label: string; value: number }[]>([]);
const agentsLoading = ref(false);

/** Отфильтрованный список агентов для чекбоксов. */
const filteredAgentOptions = computed(() => {
  const q = agentFilter.value.trim().toLowerCase();
  if (!q) {
    return agentOptions.value;
  }
  return agentOptions.value.filter((o) => o.label.toLowerCase().includes(q));
});

const groups = ref<IpgUtPlGrDto[]>([]);
const groupsBusy = ref(false);
const groupForm = reactive({ name: '' });
const memberForm = reactive({
  groupKey: null as number | null,
  plKey: null as number | null
});
const selectedGroupNodeKey = ref<FemsqTreeKey | null>(null);

const utPlEditRows = ref<
  {
    month: number;
    lim212: number | null;
    lim195: number | null;
    lim172: number | null;
    lim187: number | null;
    aggCode: string;
  }[]
>([]);

const planColumns: FemsqTableColumn<IpgUtPlDto>[] = [
  {
    name: 'label',
    label: 'План',
    field: (row) => formatUtPlLookupLabel(row),
    align: 'left'
  },
  { name: 'iuplKey', label: '#', field: 'iuplKey', align: 'right' },
  { name: 'iuplAg', label: 'ag', field: 'iuplAg', align: 'right' },
  {
    name: 'iuplDate',
    label: 'Дата',
    field: (row) => row.iuplDate ?? '—',
    align: 'left'
  }
];

const groupTreeColumns: FemsqTreeListColumn<PlanGroupTreeNode>[] = [
  { name: 'label', label: 'Группа / план', field: 'label', align: 'left' }
];

const selectedGroupActions = computed(() => {
  const key = selectedGroupNodeKey.value;
  if (key == null || typeof key !== 'string') {
    return null;
  }
  if (key.startsWith('g:')) {
    const groupKey = Number(key.slice(2));
    return Number.isFinite(groupKey) ? { type: 'group' as const, groupKey } : null;
  }
  if (key.startsWith('m:')) {
    const memberKey = Number(key.slice(2));
    return Number.isFinite(memberKey) ? { type: 'member' as const, memberKey } : null;
  }
  return null;
});

const selectedPlanRows = computed({
  get: () => {
    const key = utPlStore.selectedPlKey;
    if (key == null) {
      return [] as IpgUtPlDto[];
    }
    return utPlStore.plans.filter((p) => p.iuplKey === key);
  },
  set: (rows: IpgUtPlDto[]) => {
    void onSelectUtPl(rows[0]?.iuplKey ?? null);
  }
});

const utPlPlanOptions = computed(() =>
  utPlStore.plans.map((p) => ({
    label: formatUtPlLookupLabel(p),
    value: p.iuplKey
  }))
);

const utPlPointOptions = computed(() =>
  store.points.map((p) => ({
    label: `${p.ipgpKey} · №${p.ipgpNum ?? '—'} · ${p.cstAgPnCode || p.cstAgPnCstName || '—'}`,
    value: p.ipgpKey
  }))
);

const groupSelectOptions = computed(() =>
  groups.value.map((g) => ({
    label: `${g.id} · ${g.name}`,
    value: g.id
  }))
);

const groupTreeNodes = computed<PlanGroupTreeNode[]>(() =>
  groups.value.map((g) => ({
    key: `g:${g.id}`,
    kind: 'folder' as const,
    label: `${g.name} (${g.members.length})`,
    groupKey: g.id,
    leaf: false,
    children: g.members.map((m) => ({
      key: `m:${m.id}`,
      kind: 'record' as const,
      label: m.plan ? formatUtPlLookupLabel(m.plan) : `план #${m.plKey}`,
      groupKey: g.id,
      memberKey: m.id,
      plKey: m.plKey,
      leaf: true
    }))
  }))
);

/**
 * Синхронизация строк редактора LmMn.
 */
function syncUtPlEditRows(): void {
  const months = utPlStore.grid?.months ?? [];
  utPlEditRows.value = months.map((m) => ({
    month: m.month,
    lim212: m.lim212,
    lim195: m.lim195,
    lim172: m.lim172,
    lim187: m.lim187,
    aggCode: m.aggCode
  }));
}

/**
 * Загрузка групп ИП.
 */
async function refreshGroups(): Promise<void> {
  if (ipgKey.value == null) {
    groups.value = [];
    return;
  }
  groupsBusy.value = true;
  try {
    groups.value = await fetchIpgUtPlGrByIpg(ipgKey.value);
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка загрузки групп'
    });
  } finally {
    groupsBusy.value = false;
  }
}

/**
 * Обновить планы + группы + грид.
 */
async function onRefresh(): Promise<void> {
  if (ipgKey.value == null) {
    return;
  }
  await utPlStore.loadPlans(ipgKey.value);
  await refreshGroups();
  if (utPlStore.selectedPlKey != null && utPlStore.selectedIpgpKey != null) {
    await utPlStore.loadGrid();
  }
}

/**
 * Клик по строке плана.
 */
async function onPlanRowClick(_evt: Event, row: IpgUtPlDto): Promise<void> {
  await onSelectUtPl(row.iuplKey);
}

async function onSelectUtPl(plKey: number | null): Promise<void> {
  utPlStore.selectPlan(plKey);
  if (plKey != null && utPlStore.selectedIpgpKey != null) {
    await utPlStore.loadGrid();
  }
}

async function onSelectUtPlPoint(ipgpKey: number | null): Promise<void> {
  await utPlStore.selectPoint(ipgpKey);
}

async function onSaveUtPlMonth(row: {
  month: number;
  lim212: number | null;
  lim195: number | null;
  lim172: number | null;
  lim187: number | null;
  aggCode: string;
}): Promise<void> {
  const ok = await utPlStore.saveMonth({
    plPnKey: utPlStore.grid?.plPnKey ?? 0,
    month: row.month,
    lim212: row.lim212,
    lim195: row.lim195,
    lim172: row.lim172,
    lim187: row.lim187,
    aggCode: row.aggCode
  });
  if (ok) {
    $q.notify({ type: 'positive', message: `Месяц ${row.month} сохранён` });
  } else if (utPlStore.error) {
    $q.notify({ type: 'negative', message: utPlStore.error });
  }
}

/**
 * Сегодняшняя дата в формате input[type=date].
 */
function todayIsoDate(): string {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

/**
 * Открытие диалога: подгрузить агентов, дата по умолчанию — сегодня.
 */
async function onCreateUtPlDialogShow(): Promise<void> {
  createUtPlForm.agKey = null;
  createUtPlForm.name = '';
  createUtPlForm.date = todayIsoDate();
  agentFilter.value = '';
  if (agentOptions.value.length > 0) {
    return;
  }
  agentsLoading.value = true;
  try {
    const rows = await getOgAgCsLookups();
    agentOptions.value = rows
      .map((r) => ({
        label: `${r.ogaKey} · ${r.ogaNm}`,
        value: r.ogaKey
      }))
      .sort((a, b) => a.label.localeCompare(b.label, 'ru'));
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка загрузки агентов'
    });
  } finally {
    agentsLoading.value = false;
  }
}

/**
 * Эксклюзивный чекбокс агента в диалоге создания.
 */
function onToggleCreateAgent(agKey: number, checked: boolean | undefined): void {
  createUtPlForm.agKey = checked ? agKey : null;
}

async function submitCreateUtPl(): Promise<void> {
  if (ipgKey.value == null || createUtPlForm.agKey == null) {
    $q.notify({ type: 'warning', message: 'Нужны ИП и агент' });
    return;
  }
  if (!createUtPlForm.date.trim()) {
    $q.notify({ type: 'warning', message: 'Укажите дату плана' });
    return;
  }
  const created = await utPlStore.createPlan({
    ipgKey: ipgKey.value,
    agKey: createUtPlForm.agKey,
    name: createUtPlForm.name.trim() || null,
    date: createUtPlForm.date.trim()
  });
  if (created) {
    createUtPlOpen.value = false;
    createUtPlForm.name = '';
    createUtPlForm.agKey = null;
    createUtPlForm.date = '';
    $q.notify({ type: 'positive', message: `План ${created.iuplKey} создан` });
  } else if (utPlStore.error) {
    $q.notify({ type: 'negative', message: utPlStore.error });
  }
}

async function onCreateGroup(): Promise<void> {
  if (ipgKey.value == null || !groupForm.name.trim()) {
    return;
  }
  groupsBusy.value = true;
  try {
    await createIpgUtPlGr(ipgKey.value, groupForm.name.trim());
    groupForm.name = '';
    await refreshGroups();
    $q.notify({ type: 'positive', message: 'Группа создана' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка создания группы'
    });
  } finally {
    groupsBusy.value = false;
  }
}

async function onDeleteGroup(groupKey: number): Promise<void> {
  groupsBusy.value = true;
  try {
    await deleteIpgUtPlGr(groupKey);
    if (memberForm.groupKey === groupKey) {
      memberForm.groupKey = null;
    }
    await refreshGroups();
    $q.notify({ type: 'positive', message: 'Группа удалена' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка удаления группы'
    });
  } finally {
    groupsBusy.value = false;
  }
}

async function onAddMember(): Promise<void> {
  if (memberForm.groupKey == null || memberForm.plKey == null) {
    return;
  }
  groupsBusy.value = true;
  try {
    await addIpgUtPlGrMember(memberForm.groupKey, memberForm.plKey);
    memberForm.plKey = null;
    await refreshGroups();
    $q.notify({ type: 'positive', message: 'План добавлен в группу' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка добавления в группу'
    });
  } finally {
    groupsBusy.value = false;
  }
}

async function onRemoveMember(memberKey: number): Promise<void> {
  groupsBusy.value = true;
  try {
    await removeIpgUtPlGrMember(memberKey);
    await refreshGroups();
    $q.notify({ type: 'positive', message: 'План убран из группы' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка удаления из группы'
    });
  } finally {
    groupsBusy.value = false;
  }
}

watch(
  () => utPlStore.grid,
  () => syncUtPlEditRows()
);

watch(
  ipgKey,
  async (key) => {
    if (key != null) {
      if (utPlStore.plans.length === 0) {
        await utPlStore.loadPlans(key);
      }
      await refreshGroups();
    } else {
      groups.value = [];
    }
  },
  { immediate: true }
);

watch(selectedGroupNodeKey, async (key) => {
  if (key == null || typeof key !== 'string') {
    return;
  }
  if (key.startsWith('m:')) {
    const node = groupTreeNodes.value
      .flatMap((g) => g.children ?? [])
      .find((n) => n.key === key);
    if (node?.plKey != null) {
      await onSelectUtPl(node.plKey);
    }
  }
});
</script>

<style scoped>
.plans-splitter {
  width: 100%;
  min-height: 0;
}

.plans-splitter :deep(> .q-splitter__panel) {
  overflow: hidden;
  width: 100%;
}

.plans-table-pane,
.plans-detail-pane {
  display: flex;
  flex-direction: column;
  flex-wrap: nowrap;
  box-sizing: border-box;
  height: 100%;
  min-height: 0;
  width: 100%;
  overflow: hidden;
}

.plans-table {
  flex: 1 1 auto;
  min-height: 0;
  height: 0;
}

.plans-splitter :deep(.q-splitter__separator) {
  height: 5px;
  background: transparent;
}

.plans-splitter :deep(.q-splitter__separator-area) {
  height: 5px;
  background: color-mix(in srgb, var(--q-primary) 35%, var(--femsq-border, #666));
  border-radius: 2px;
  opacity: 0.85;
}

.plans-splitter :deep(.q-splitter__separator-area:hover) {
  opacity: 1;
  background: var(--q-primary);
}

.utpl-lmmn-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}
.utpl-lmmn-table th,
.utpl-lmmn-table td {
  border: 1px solid #ddd;
  padding: 2px 4px;
  text-align: right;
}
.utpl-lmmn-table th:first-child,
.utpl-lmmn-table td:first-child {
  text-align: center;
}
:deep(.q-tab-panels) {
  flex: 1 1 auto;
  min-height: 0;
}
:deep(.q-tab-panel) {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}
</style>
