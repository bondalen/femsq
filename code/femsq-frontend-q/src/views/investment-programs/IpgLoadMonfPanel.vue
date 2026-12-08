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
      v-model="ldmOuterTab"
      dense
      class="text-primary shrink-0"
      data-test="investment-programs-monf-outer-tabs"
    >
      <QTab name="file" label="Файл" data-test="investment-programs-monf-tab-file" />
      <QTab name="coverage" label="Покрытие" data-test="investment-programs-monf-tab-coverage" />
      <QTab name="settings" label="Настройки" data-test="investment-programs-monf-tab-settings" />
    </QTabs>

    <QTabPanels v-model="ldmOuterTab" animated class="bg-transparent col column">
      <!-- Файл: Общая | Ход -->
      <QTabPanel name="file" class="q-pa-none column fill-pane no-wrap">
        <QTabs
          v-model="fileInnerTab"
          dense
          class="text-primary shrink-0"
          data-test="investment-programs-monf-file-tabs"
        >
          <QTab name="general" label="Общая" data-test="investment-programs-monf-tab-general" />
          <QTab name="run" label="Ход" data-test="investment-programs-monf-tab-run" />
          <QTab
            name="staging"
            label="Промежуточная"
            data-test="investment-programs-monf-tab-staging"
          />
          <QTab
            name="review"
            label="На проверку"
            data-test="investment-programs-monf-tab-review"
          />
        </QTabs>
        <QTabPanels v-model="fileInnerTab" animated class="bg-transparent col column">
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
          </div>

          <QTabs
            v-model="generalSubTab"
            dense
            class="text-primary shrink-0 q-mt-sm"
            data-test="investment-programs-monf-general-subtabs"
          >
            <QTab name="aliases" label="Алиасы филиалов" />
            <QTab name="fsh" label="Окна схем" />
            <QTab name="note" label="Заметка" data-test="investment-programs-monf-tab-note" />
          </QTabs>
          <QTabPanels v-model="generalSubTab" animated class="bg-transparent col column">
            <QTabPanel name="aliases" class="q-pa-none column fill-pane no-wrap">
              <div class="text-caption q-mb-xs shrink-0">
                Зона агента
                {{ monfAliasAgKey != null ? monfAliasAgKey : '— (выберите UtPl)' }}
              </div>
              <div class="row q-col-gutter-xs items-end q-mb-xs shrink-0">
                <div class="col-3">
                  <QInput
                    v-model="aliasForm.alias"
                    dense
                    outlined
                    label="Алиас Excel"
                    :disable="monfAliasAgKey == null"
                    data-test="investment-programs-monf-alias-text"
                  />
                </div>
                <div class="col-4">
                  <QSelect
                    v-model="aliasForm.ogKey"
                    dense
                    outlined
                    emit-value
                    map-options
                    use-input
                    fill-input
                    hide-selected
                    clearable
                    input-debounce="200"
                    label="Филиал (og)"
                    :options="ogFilterOptions"
                    :disable="monfAliasAgKey == null"
                    data-test="investment-programs-monf-alias-og"
                    @filter="onFilterOgOptions"
                  />
                </div>
                <div class="col-2">
                  <QInput
                    v-model="aliasForm.note"
                    dense
                    outlined
                    label="Заметка"
                    :disable="monfAliasAgKey == null"
                    data-test="investment-programs-monf-alias-note"
                  />
                </div>
                <div class="col-auto">
                  <QBtn
                    unelevated
                    color="primary"
                    no-caps
                    dense
                    :label="aliasForm.editId != null ? 'Сохранить' : 'Добавить'"
                    :disable="monfAliasAgKey == null || !aliasForm.alias.trim() || !aliasForm.ogKey"
                    :loading="aliasBusy"
                    data-test="investment-programs-monf-alias-save"
                    @click="onSaveAlias"
                  />
                </div>
                <div v-if="aliasForm.editId != null" class="col-auto">
                  <QBtn
                    flat
                    no-caps
                    dense
                    label="Отмена"
                    :disable="aliasBusy"
                    data-test="investment-programs-monf-alias-cancel"
                    @click="resetAliasForm"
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
                      icon="edit"
                      color="primary"
                      :disable="aliasBusy"
                      data-test="investment-programs-monf-alias-edit"
                      @click="onEditAlias(props.row)"
                    />
                    <QBtn
                      flat
                      dense
                      round
                      size="sm"
                      icon="delete"
                      color="negative"
                      :disable="aliasBusy"
                      data-test="investment-programs-monf-alias-delete"
                      @click="onDeleteAlias(props.row.id)"
                    />
                  </QTd>
                </template>
              </FemsqTable>
            </QTabPanel>

            <QTabPanel name="note" class="q-pa-none column fill-pane no-wrap">
              <QInput
                v-model="monfForm.note"
                class="col"
                dense
                outlined
                type="textarea"
                autogrow
                label="Заметка файла Monf"
                data-test="investment-programs-monf-note"
              />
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
                    data-test="investment-programs-monf-sh-scheme"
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
                <div class="col-auto">
                  <QBtn
                    unelevated
                    color="primary"
                    no-caps
                    dense
                    :label="shForm.editId != null ? 'Сохранить' : 'Добавить'"
                    :disable="!canSaveSh"
                    :loading="shBusy"
                    data-test="investment-programs-monf-sh-add"
                    @click="onSaveSh"
                  />
                </div>
                <div v-if="shForm.editId != null" class="col-auto">
                  <QBtn
                    flat
                    dense
                    no-caps
                    label="Отмена"
                    :disable="shBusy"
                    data-test="investment-programs-monf-sh-cancel"
                    @click="resetShForm"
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
                      icon="edit"
                      color="primary"
                      :disable="shBusy"
                      data-test="investment-programs-monf-sh-edit"
                      @click="onEditSh(props.row)"
                    />
                    <QBtn
                      flat
                      dense
                      round
                      size="sm"
                      icon="delete"
                      color="negative"
                      :disable="shBusy"
                      data-test="investment-programs-monf-sh-delete"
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

      <!-- Ход: контекст → пайплайн → лог последнего шага -->
      <QTabPanel name="run" class="q-pa-none column fill-pane no-wrap">
        <div
          class="row items-center no-wrap q-mb-xs shrink-0 investment-programs-monf-run-meta"
          data-test="investment-programs-monf-run-meta"
        >
          <div
            class="col ellipsis text-body2 investment-programs-apply-summary"
            data-test="investment-programs-monf-run-header"
            :title="monfRunHeader"
          >
            {{ monfRunHeader }}
          </div>
          <div
            class="col-auto q-ml-sm text-body2 text-right investment-programs-apply-summary"
            :class="monfSummaryToneClass"
            data-test="investment-programs-monf-summary"
          >
            {{ monfRunFooter }}
          </div>
        </div>
        <div
          class="row items-stretch q-gutter-xs no-wrap shrink-0 q-mb-xs full-width investment-programs-load-toolbar investment-programs-monf-toolbar"
          data-test="investment-programs-monf-toolbar"
        >
          <QBtn
            class="col investment-programs-monf-toolbar__stage"
            unelevated
            color="secondary"
            no-caps
            :loading="monfStore.parsing"
            :disable="!monfStore.selected || !monfForm.filePath || monfStore.busy"
            data-test="investment-programs-monf-parse"
            @click="onParseMonf"
          >
            <div class="column items-center justify-center no-wrap">
              <div class="text-weight-medium">Разобрать</div>
              <div class="investment-programs-monf-toolbar__hint">Excel → Row / RowRev</div>
            </div>
          </QBtn>
          <QBtn
            class="col investment-programs-monf-toolbar__stage"
            outline
            color="secondary"
            no-caps
            :loading="monfStore.progPrepping"
            :disable="!monfStore.selected || !monfForm.filePath || monfStore.busy"
            data-test="investment-programs-monf-progprep"
            @click="onProgPrepMonf"
          >
            <div class="column items-center justify-center no-wrap">
              <div class="text-weight-medium">Подготовить</div>
              <div class="investment-programs-monf-toolbar__hint">коды, суммы, ROOT</div>
            </div>
          </QBtn>
          <div
            class="col column no-wrap investment-programs-monf-toolbar__write"
            data-test="investment-programs-monf-write-stack"
          >
            <QBtn
              class="col investment-programs-monf-toolbar__write-btn"
              outline
              color="secondary"
              no-caps
              dense
              :loading="monfStore.applying"
              :disable="!monfStore.selected || monfForm.utPlKey == null || monfStore.busy"
              data-test="investment-programs-monf-apply-dry"
              @click="onApplyMonfDry"
            >
              <span class="text-weight-medium ellipsis">Проверить · без записи</span>
            </QBtn>
            <QBtn
              class="col investment-programs-monf-toolbar__write-btn investment-programs-monf-toolbar__apply"
              unelevated
              no-caps
              dense
              :loading="monfStore.applying"
              :disable="!monfStore.selected || monfForm.utPlKey == null || monfStore.busy"
              data-test="investment-programs-monf-apply"
              @click="onApplyMonf"
            >
              <span class="text-weight-medium ellipsis">Применить · запись в план</span>
            </QBtn>
          </div>
          <QBtn
            class="col investment-programs-monf-toolbar__stage"
            outline
            color="primary"
            no-caps
            :loading="monfStore.comparing"
            :disable="!monfStore.selected || monfForm.utPlKey == null || monfStore.busy"
            data-test="investment-programs-monf-compare"
            @click="onCompareMonf"
          >
            <div class="column items-center justify-center no-wrap">
              <div class="text-weight-medium">Сравнить</div>
              <div class="investment-programs-monf-toolbar__hint">Excel ↔ UtPl</div>
            </div>
          </QBtn>
        </div>
        <div
          class="col column no-wrap investment-programs-load-log-wrap"
          data-test="investment-programs-monf-log"
        >
          <div class="col scroll investment-programs-load-log">
            <div class="audit-log-surface">
              <div
                v-if="monfStore.logHtml"
                class="audit-log-html"
                v-html="monfStore.logHtml"
              />
              <div v-else class="audit-log-empty text-body2">
                Журнал появится после нажатия этапа. Каждый этап заменяет журнал целиком.
              </div>
            </div>
          </div>
        </div>
      </QTabPanel>

      <QTabPanel name="staging" class="q-pa-none column fill-pane no-wrap">
        <div class="text-caption q-px-sm q-pt-sm shrink-0">
          Основной staging после «Разобрать» (MASK / DETAIL, lim≠0). Excel-строка · код · имя · lim.
        </div>
        <div class="col column no-wrap q-pa-sm">
          <FemsqTable
            class="col"
            root-class="col"
            dense
            flat
            bordered
            fill
            row-key="id"
            :rows="stagingRows"
            :columns="stagingColumns"
            data-test="investment-programs-monf-staging-table"
          />
        </div>
      </QTabPanel>

      <QTabPanel name="review" class="q-pa-none column fill-pane no-wrap">
        <div class="text-caption q-px-sm q-pt-sm shrink-0">
          Хвост «на проверку» (не MASK, lim≠0). Не идёт в «Подготовить» / MERGE.
        </div>
        <div class="col column no-wrap q-pa-sm">
          <FemsqTable
            class="col"
            root-class="col"
            dense
            flat
            bordered
            fill
            row-key="id"
            :rows="reviewRows"
            :columns="reviewColumns"
            data-test="investment-programs-monf-review-table"
          />
        </div>
      </QTabPanel>

        </QTabPanels>
      </QTabPanel>

      <QTabPanel name="coverage" class="q-pa-md">
        <div class="investment-programs-muted" data-test="investment-programs-monf-coverage-stub">
          Покрытие (Rslt) — §6.11. Заглушка каркаса; реализация после индексов и GraphQL.
        </div>
      </QTabPanel>

      <QTabPanel name="settings" class="q-pa-none column fill-pane no-wrap">
        <div class="text-caption q-mb-xs shrink-0 q-px-sm q-pt-sm">
          Справочник PART: сначала профиль (шапка), затем состав stCost у выбранного профиля.
        </div>
        <div class="row q-col-gutter-xs items-end q-mb-xs shrink-0 q-px-sm">
          <div class="col-4">
            <QInput
              v-model="partForm.name"
              dense
              outlined
              label="Наименование профиля"
              data-test="investment-programs-monf-part-name"
            />
          </div>
          <div class="col-4">
            <QInput
              v-model="partForm.note"
              dense
              outlined
              label="Заметка"
              data-test="investment-programs-monf-part-note"
            />
          </div>
          <div class="col-auto">
            <QBtn
              dense
              unelevated
              color="primary"
              no-caps
              :label="partForm.editId != null ? 'Сохранить шапку' : 'Новый профиль'"
              :loading="partBusy"
              :disable="!partForm.name.trim()"
              data-test="investment-programs-monf-part-save"
              @click="onSavePartHeader"
            />
            <QBtn
              v-if="partForm.editId != null"
              dense
              flat
              no-caps
              class="q-ml-xs"
              label="Отмена"
              :disable="partBusy"
              data-test="investment-programs-monf-part-cancel"
              @click="resetPartForm"
            />
          </div>
        </div>
        <FemsqTable
          class="shrink-0"
          style="max-height: 220px"
          dense
          flat
          bordered
          row-key="id"
          :rows="stcParts"
          :columns="partColumns"
          :loading="partBusy"
          selection="single"
          v-model:selected="selectedPartRows"
          data-test="investment-programs-monf-part-table"
        >
          <template #body-cell-actions="props">
            <QTd :props="props" auto-width>
              <QBtn
                dense
                flat
                round
                icon="edit"
                size="sm"
                :disable="partBusy"
                data-test="investment-programs-monf-part-edit"
                @click="onEditPart(props.row)"
              />
              <QBtn
                dense
                flat
                round
                icon="delete"
                size="sm"
                color="negative"
                :disable="partBusy"
                data-test="investment-programs-monf-part-delete"
                @click="onDeletePart(props.row.id)"
              />
            </QTd>
          </template>
        </FemsqTable>

        <div class="text-subtitle2 q-mt-sm q-px-sm shrink-0">
          Состав
          <span v-if="selectedPart" class="text-weight-regular text-caption">
            · {{ selectedPart.name }} (#{{ selectedPart.id }})
          </span>
        </div>
        <div v-if="selectedPart" class="row q-col-gutter-xs items-end q-mb-xs shrink-0 q-px-sm">
          <div class="col-7">
            <QSelect
              v-model="memberStcKey"
              dense
              outlined
              emit-value
              map-options
              clearable
              use-input
              fill-input
              hide-selected
              input-debounce="200"
              label="stCost в состав"
              :options="memberStcOptions"
              data-test="investment-programs-monf-part-stc"
              @filter="onFilterMemberStc"
            />
          </div>
          <div class="col-auto">
            <QBtn
              dense
              outline
              color="primary"
              no-caps
              label="В состав"
              :loading="partBusy"
              :disable="memberStcKey == null"
              data-test="investment-programs-monf-part-add-member"
              @click="onAddPartMember"
            />
          </div>
        </div>
        <div v-else class="text-caption text-grey-7 q-px-sm q-mb-xs shrink-0">
          Выберите профиль в таблице — появится состав stCost.
        </div>
        <FemsqTable
          v-if="selectedPart"
          class="col"
          dense
          flat
          bordered
          row-key="stcKey"
          :rows="selectedPartMembers"
          :columns="partMemberColumns"
          :loading="partBusy"
          data-test="investment-programs-monf-part-members-table"
        >
          <template #body-cell-actions="props">
            <QTd :props="props" auto-width>
              <QBtn
                dense
                flat
                round
                icon="delete"
                size="sm"
                color="negative"
                :disable="partBusy"
                :data-test="`investment-programs-monf-part-remove-member-${props.row.stcKey}`"
                @click="onRemovePartMember(props.row.stcKey)"
              />
            </QTd>
          </template>
        </FemsqTable>
      </QTabPanel>
    </QTabPanels>
  </div>
</template>

<script setup lang="ts">
/**
 * Вкладка «Загрузка помесячных планов» — раскладка §6.13.3 (Файл / Покрытие / Настройки).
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
  formatMln,
  type FemsqTableColumn
} from 'fequlib';

import { useIpgLeavesStore } from '@/stores/ipg-leaves';
import { useImpIpgLoadMonfStore } from '@/stores/imp-ipg-load-monf';
import { useIpgUtPlStore } from '@/stores/ipg-utpl';
import { formatUtPlLookupLabel } from '@/utils/utpl-lookup-label';
import {
  createIpgLdMOgAlias,
  deleteIpgLdMOgAlias,
  fetchIpgLdMOgAliases,
  updateIpgLdMOgAlias,
  type IpgLdMOgAliasDto
} from '@/api/ipg-ldm-og-alias-api';
import {
  addIpgLdMStcPartMember,
  createIpgLdMStcPart,
  deleteIpgLdMStcPart,
  fetchIpgLdMStcParts,
  fetchMonfLoadableStCosts,
  parseCustomStcFilter,
  removeIpgLdMStcPartMember,
  serializePartStcFilter,
  updateIpgLdMStcPart,
  type IpgLdMStcPartDto,
  type MonfLoadableStcNodeDto
} from '@/api/ipg-ldm-stc-part-api';
import {
  createImpIpgLoadMonfSh,
  deleteImpIpgLoadMonfSh,
  fetchImpIpgLoadMonfRowRevs,
  fetchImpIpgLoadMonfRows,
  fetchImpIpgLoadMonfShs,
  updateImpIpgLoadMonfSh,
  type ImpIpgLoadMonfRowDto,
  type ImpIpgLoadMonfRowRevDto,
  type ImpIpgLoadMonfShDto
} from '@/api/imp-ipg-load-monf-api';
import { getOrganizationsLookup } from '@/api/organizations-api';
import type { OrganizationLookupDto } from '@/types/files';

const store = useIpgLeavesStore();
const monfStore = useImpIpgLoadMonfStore();
const utPlStore = useIpgUtPlStore();
const $q = useQuasar();

const ldmOuterTab = ref<'file' | 'coverage' | 'settings'>('file');
const fileInnerTab = ref<'general' | 'run' | 'staging' | 'review'>('general');
const generalSubTab = ref<'aliases' | 'fsh' | 'note'>('aliases');
const stagingRows = ref<ImpIpgLoadMonfRowDto[]>([]);
const reviewRows = ref<ImpIpgLoadMonfRowRevDto[]>([]);

/** Справочник организаций для лукапа филиала (§6.13.2). */
const orgLookups = ref<OrganizationLookupDto[]>([]);
const ogFilterOptions = ref<{ label: string; value: number }[]>([]);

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
  editId: null as number | null,
  alias: '',
  ogKey: null as number | null,
  note: ''
});

const shRows = ref<ImpIpgLoadMonfShDto[]>([]);
const shBusy = ref(false);
const shForm = reactive({
  editId: null as number | null,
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
    label: formatUtPlLookupLabel(p),
    value: p.iuplKey
  }))
);

const schemeOptions = computed(() =>
  store.schemes.map((s) => ({ label: `${s.ipgsKey} · ${s.ipgsNm}`, value: s.ipgsKey }))
);

const stcParts = ref<IpgLdMStcPartDto[]>([]);
const stcNodes = ref<MonfLoadableStcNodeDto[]>([]);
const partBusy = ref(false);
const partForm = reactive({
  editId: null as number | null,
  name: '',
  note: ''
});
const selectedPartId = ref<number | null>(null);
const memberStcKey = ref<number | null>(null);
const memberStcOptions = ref<{ label: string; value: number }[]>([]);

/** Строка состава для таблицы members. */
interface PartMemberRow {
  stcKey: number;
  label: string;
}

const selectedPart = computed(() =>
  selectedPartId.value == null
    ? null
    : stcParts.value.find((p) => p.id === selectedPartId.value) ?? null
);

const selectedPartRows = computed({
  get: () => {
    const id = selectedPartId.value;
    if (id == null) {
      return [] as IpgLdMStcPartDto[];
    }
    return stcParts.value.filter((p) => p.id === id);
  },
  set: (rows: IpgLdMStcPartDto[]) => {
    selectedPartId.value = rows[0]?.id ?? null;
    memberStcKey.value = null;
  }
});

const selectedPartMembers = computed<PartMemberRow[]>(() => {
  const part = selectedPart.value;
  if (part == null) {
    return [];
  }
  return part.stcKeys.map((stcKey) => {
    const node = stcNodes.value.find((n) => n.stcKey === stcKey);
    return {
      stcKey,
      label: node
        ? `${stcKey}${node.name ? ` · ${node.name}` : ''}${node.triplet ? ' ★' : ''}`
        : String(stcKey)
    };
  });
});

const partMemberColumns: FemsqTableColumn<PartMemberRow>[] = [
  { name: 'stcKey', label: 'stcKey', field: 'stcKey', align: 'right' },
  { name: 'label', label: 'Узел', field: 'label', align: 'left' },
  actionsColumn<PartMemberRow>()
];

/**
 * Опции stCost для фильтра QSelect состава.
 */
function buildMemberStcOptions(): { label: string; value: number }[] {
  const taken = new Set(selectedPart.value?.stcKeys ?? []);
  return stcNodes.value
    .filter((n) => !taken.has(n.stcKey))
    .map((n) => ({
      label: `${n.stcKey}${n.name ? ` · ${n.name}` : ''}${n.triplet ? ' ★' : ''}`,
      value: n.stcKey
    }));
}

/**
 * Фильтр QSelect состава.
 */
function onFilterMemberStc(val: string, update: (fn: () => void) => void): void {
  update(() => {
    const q = (val || '').trim().toLowerCase();
    const all = buildMemberStcOptions();
    memberStcOptions.value = q
      ? all.filter((o) => o.label.toLowerCase().includes(q))
      : all;
  });
}

const monfStcFilterOptions = computed(() => {
  const base = [
    { label: 'ALL — все stCost', value: 'ALL' },
    { label: 'Тройка 195+172+187', value: 'TRIPLET' }
  ];
  const named = stcParts.value.map((p) => ({
    label: `${p.name} (${p.stcKeys.length ? p.stcKeys.join(',') : 'пусто'})`,
    value: `PART:${p.id}`
  }));
  return [...base, ...named];
});

const monfStcFilterPreset = computed(() => {
  const raw = monfStore.selected?.stcFilter;
  if (raw == null || raw === '' || raw === 'ALL') {
    return 'ALL';
  }
  if (raw === 'TRIPLET') {
    return 'TRIPLET';
  }
  if (raw.startsWith('CUSTOM:')) {
    const keys = parseCustomStcFilter(raw);
    const hit = stcParts.value.find((p) => sameStcKeys(p.stcKeys, keys));
    if (hit) {
      return `PART:${hit.id}`;
    }
  }
  return 'ALL';
});

const partColumns: FemsqTableColumn<IpgLdMStcPartDto>[] = [
  { name: 'name', label: 'Профиль', field: 'name', align: 'left' },
  {
    name: 'count',
    label: '#stCost',
    field: (row) => row.stcKeys?.length ?? 0,
    align: 'right'
  },
  {
    name: 'stcKeys',
    label: 'stCost',
    field: 'stcKeys',
    align: 'left',
    format: (val: unknown) => {
      const keys = val as number[] | null | undefined;
      return keys && keys.length ? keys.join(', ') : '—';
    }
  },
  { name: 'note', label: 'Заметка', field: 'note', align: 'left' },
  actionsColumn<IpgLdMStcPartDto>()
];

/**
 * Сравнение наборов stcKey без учёта порядка.
 */
function sameStcKeys(a: number[], b: number[]): boolean {
  if (a.length !== b.length) {
    return false;
  }
  const sa = [...a].sort((x, y) => x - y);
  const sb = [...b].sort((x, y) => x - y);
  return sa.every((v, i) => v === sb[i]);
}

/**
 * Сброс формы шапки PART.
 */
function resetPartForm(): void {
  partForm.editId = null;
  partForm.name = '';
  partForm.note = '';
}

/**
 * Загрузка справочника PART + узлов stCost.
 */
async function refreshStcParts(): Promise<void> {
  try {
    stcParts.value = await fetchIpgLdMStcParts();
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка загрузки профилей PART'
    });
  }
}

/**
 * Загрузка узлов cost-сети для multi-select.
 */
async function refreshStcNodes(): Promise<void> {
  try {
    stcNodes.value = await fetchMonfLoadableStCosts();
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка загрузки stCost'
    });
  }
}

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

/** Шапка прогона над логом (без тех. кодов). */
const monfRunHeader = computed(() => {
  const name = (monfForm.name || monfStore.selected?.name || 'файл').trim();
  const planRow = utPlStore.plans.find((p) => p.iuplKey === monfForm.utPlKey);
  const plan =
    monfForm.utPlKey == null
      ? 'план не выбран'
      : planRow
        ? formatUtPlLookupLabel(planRow)
        : `план #${monfForm.utPlKey}`;
  return `Загрузка · ${name} · ${plan}`;
});

/** Итог только последнего шага (журнал тоже только от него). */
const monfRunFooter = computed(() => {
  const parse = monfStore.parseResult;
  if (parse) {
    return `Итог: разобрано ${parse.loadedCount} (из ${parse.codeHits})`;
  }
  const prep = monfStore.progPrepResult;
  if (prep) {
    return (
      `Итог: подготовлено строек ${prep.rootCount}` +
      (prep.hFixed > 0 ? `, сумм±${prep.hFixed}` : '') +
      (prep.hBlocked > 0 ? `, блок ${prep.hBlocked}` : '')
    );
  }
  const apply = monfStore.applyResult;
  if (apply) {
    return (
      `Итог: ` +
      (apply.dryRun ? 'проверка ' : 'записано ') +
      `${apply.appliedCount}/${apply.parsedCount}` +
      (apply.errorCount > 0 ? `, ошибок ${apply.errorCount}` : '')
    );
  }
  const cmp = monfStore.compareResult;
  if (cmp) {
    return (
      `Итог: сверка лимит ${cmp.excelOkCount}/${cmp.rowCount}` +
      (cmp.partCount > 0 ? `, PART ${cmp.partOkCount}/${cmp.partCount}` : '')
    );
  }
  return 'Итог: —';
});

const canSaveSh = computed(
  () =>
    monfStore.selectedId != null &&
    shForm.schemeKey != null &&
    shForm.startRow > 0 &&
    shForm.endRow >= shForm.startRow
);

const aliasColumns: FemsqTableColumn<IpgLdMOgAliasDto>[] = [
  { name: 'alias', label: 'Алиас', field: 'alias', align: 'left' },
  {
    name: 'ogKey',
    label: 'Филиал',
    field: 'ogKey',
    align: 'left',
    format: (val: unknown) => formatOgLookupLabel(val as number)
  },
  { name: 'note', label: 'Заметка', field: 'note', align: 'left' },
  actionsColumn<IpgLdMOgAliasDto>()
];

/**
 * Подпись организации: `ogKey · ogNm`.
 */
function formatOgLookupLabel(ogKey: number | null | undefined): string {
  if (ogKey == null) {
    return '—';
  }
  const hit = orgLookups.value.find((o) => o.ogKey === ogKey);
  return hit ? `${hit.ogKey} · ${hit.ogNm}` : String(ogKey);
}

/**
 * Опции QSelect филиала (полный список), сортировка по имени.
 */
function buildOgOptions(): { label: string; value: number }[] {
  return [...orgLookups.value]
    .sort((a, b) => a.ogNm.localeCompare(b.ogNm, 'ru', { sensitivity: 'base' }))
    .map((o) => ({
      label: `${o.ogKey} · ${o.ogNm}`,
      value: o.ogKey
    }));
}

/**
 * Фильтр QSelect филиала по подстроке.
 */
function onFilterOgOptions(
  val: string,
  update: (fn: () => void) => void
): void {
  update(() => {
    const q = (val ?? '').trim().toLowerCase();
    const all = buildOgOptions();
    ogFilterOptions.value = q
      ? all.filter((o) => o.label.toLowerCase().includes(q))
      : all;
  });
}

/**
 * Загрузка справочника организаций (один раз).
 */
async function ensureOrgLookups(): Promise<void> {
  if (orgLookups.value.length > 0) {
    return;
  }
  try {
    orgLookups.value = await getOrganizationsLookup();
    ogFilterOptions.value = buildOgOptions();
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка справочника организаций'
    });
  }
}

function formatLimCell(value: number | null | undefined): string {
  if (value == null || Number.isNaN(value)) {
    return '—';
  }
  return formatMln(value);
}

const stagingColumns: FemsqTableColumn<ImpIpgLoadMonfRowDto>[] = [
  { name: 'excelRow', label: 'Excel', field: 'excelRow', align: 'right', style: 'width: 5rem' },
  { name: 'code', label: 'Код', field: 'code', align: 'left' },
  { name: 'name', label: 'Имя', field: 'name', align: 'left' },
  {
    name: 'limYear',
    label: 'Lim',
    field: 'limYear',
    align: 'right',
    format: (v: number | null) => formatLimCell(v)
  },
  { name: 'role', label: 'Роль', field: 'role', align: 'left', style: 'width: 6rem' },
  { name: 'shKey', label: 'Sh', field: 'shKey', align: 'right', style: 'width: 4rem' }
];

const reviewColumns: FemsqTableColumn<ImpIpgLoadMonfRowRevDto>[] = [
  { name: 'excelRow', label: 'Excel', field: 'excelRow', align: 'right', style: 'width: 5rem' },
  { name: 'code', label: 'Код', field: 'code', align: 'left' },
  { name: 'name', label: 'Имя', field: 'name', align: 'left' },
  {
    name: 'limYear',
    label: 'Lim',
    field: 'limYear',
    align: 'right',
    format: (v: number | null) => formatLimCell(v)
  },
  { name: 'reason', label: 'Причина', field: 'reason', align: 'left', style: 'width: 8rem' },
  { name: 'shKey', label: 'Sh', field: 'shKey', align: 'right', style: 'width: 4rem' }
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
    stagingRows.value = [];
    reviewRows.value = [];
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
  void refreshStagingTables();
}

/** Загрузить Row + RowRev для вкладок после Parse. */
async function refreshStagingTables(): Promise<void> {
  if (monfStore.selectedId == null) {
    stagingRows.value = [];
    reviewRows.value = [];
    return;
  }
  try {
    const [main, rev] = await Promise.all([
      fetchImpIpgLoadMonfRows(monfStore.selectedId),
      fetchImpIpgLoadMonfRowRevs(monfStore.selectedId)
    ]);
    stagingRows.value = main;
    reviewRows.value = rev;
  } catch (err) {
    stagingRows.value = [];
    reviewRows.value = [];
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка загрузки staging'
    });
  }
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
    ldmOuterTab.value = 'file';
    fileInnerTab.value = 'general';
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
  let stcFilter = 'ALL';
  if (value === 'TRIPLET') {
    stcFilter = 'TRIPLET';
  } else if (value != null && value.startsWith('PART:')) {
    const id = Number(value.slice('PART:'.length));
    const part = stcParts.value.find((p) => p.id === id);
    stcFilter = part ? serializePartStcFilter(part.stcKeys) : 'ALL';
  }
  try {
    await monfStore.setStcFilter(stcFilter);
    $q.notify({ type: 'positive', message: `Фильтр PART: ${stcFilter}` });
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка фильтра PART' });
  }
}

/**
 * Создать / сохранить шапку профиля PART (без состава).
 */
async function onSavePartHeader(): Promise<void> {
  if (!partForm.name.trim()) {
    return;
  }
  partBusy.value = true;
  try {
    const input = {
      name: partForm.name.trim(),
      note: partForm.note || null
    };
    if (partForm.editId != null) {
      await updateIpgLdMStcPart(partForm.editId, input);
      $q.notify({ type: 'positive', message: 'Шапка профиля сохранена' });
      selectedPartId.value = partForm.editId;
    } else {
      const created = await createIpgLdMStcPart(input);
      $q.notify({ type: 'positive', message: `Профиль «${created.name}» создан` });
      selectedPartId.value = created.id;
    }
    resetPartForm();
    await refreshStcParts();
    memberStcOptions.value = buildMemberStcOptions();
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка сохранения профиля PART'
    });
  } finally {
    partBusy.value = false;
  }
}

/**
 * Редактировать шапку профиля в форме.
 */
function onEditPart(row: IpgLdMStcPartDto): void {
  partForm.editId = row.id;
  partForm.name = row.name;
  partForm.note = row.note ?? '';
  selectedPartId.value = row.id;
}

/**
 * Добавить stcKey в выбранный профиль.
 */
async function onAddPartMember(): Promise<void> {
  if (selectedPartId.value == null || memberStcKey.value == null) {
    return;
  }
  partBusy.value = true;
  try {
    await addIpgLdMStcPartMember(selectedPartId.value, memberStcKey.value);
    memberStcKey.value = null;
    await refreshStcParts();
    memberStcOptions.value = buildMemberStcOptions();
    $q.notify({ type: 'positive', message: 'stCost добавлен в состав' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка добавления stCost'
    });
  } finally {
    partBusy.value = false;
  }
}

/**
 * Убрать stcKey из выбранного профиля.
 */
async function onRemovePartMember(stcKey: number): Promise<void> {
  if (selectedPartId.value == null) {
    return;
  }
  partBusy.value = true;
  try {
    await removeIpgLdMStcPartMember(selectedPartId.value, stcKey);
    await refreshStcParts();
    memberStcOptions.value = buildMemberStcOptions();
    $q.notify({ type: 'positive', message: `stCost ${stcKey} убран` });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка удаления stCost'
    });
  } finally {
    partBusy.value = false;
  }
}

/**
 * Удалить профиль PART.
 */
async function onDeletePart(id: number): Promise<void> {
  partBusy.value = true;
  try {
    await deleteIpgLdMStcPart(id);
    if (partForm.editId === id) {
      resetPartForm();
    }
    if (selectedPartId.value === id) {
      selectedPartId.value = null;
    }
    await refreshStcParts();
    $q.notify({ type: 'positive', message: 'Профиль PART удалён' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка удаления профиля PART'
    });
  } finally {
    partBusy.value = false;
  }
}

/**
 * Сброс формы алиаса (создание).
 */
function resetAliasForm(): void {
  aliasForm.editId = null;
  aliasForm.alias = '';
  aliasForm.ogKey = null;
  aliasForm.note = '';
}

/**
 * Заполнить форму для правки строки.
 */
function onEditAlias(row: IpgLdMOgAliasDto): void {
  aliasForm.editId = row.id;
  aliasForm.alias = row.alias;
  aliasForm.ogKey = row.ogKey;
  aliasForm.note = row.note ?? '';
}

/**
 * Создать или обновить алиас (GraphQL create / update).
 */
async function onSaveAlias(): Promise<void> {
  const agKey = monfAliasAgKey.value;
  if (agKey == null || !aliasForm.alias.trim() || !aliasForm.ogKey) {
    return;
  }
  aliasBusy.value = true;
  try {
    const input = {
      alias: aliasForm.alias.trim(),
      ogKey: Number(aliasForm.ogKey),
      note: aliasForm.note || null
    };
    if (aliasForm.editId != null) {
      await updateIpgLdMOgAlias(aliasForm.editId, input);
      $q.notify({ type: 'positive', message: 'Алиас сохранён' });
    } else {
      await createIpgLdMOgAlias({ agKey, ...input });
      $q.notify({ type: 'positive', message: 'Алиас добавлен' });
    }
    resetAliasForm();
    await refreshAliases();
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка сохранения алиаса'
    });
  } finally {
    aliasBusy.value = false;
  }
}

async function onDeleteAlias(id: number): Promise<void> {
  aliasBusy.value = true;
  try {
    await deleteIpgLdMOgAlias(id);
    if (aliasForm.editId === id) {
      resetAliasForm();
    }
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

/**
 * Сброс формы окна схем (создание).
 */
function resetShForm(): void {
  shForm.editId = null;
  shForm.schemeKey = 1;
  shForm.num = (shRows.value.reduce((m, r) => Math.max(m, r.num), 0) || 0) + 1;
  shForm.startRow = 1;
  shForm.endRow = 100;
  shForm.note = '';
}

/**
 * Заполнить форму для правки окна схем.
 */
function onEditSh(row: ImpIpgLoadMonfShDto): void {
  shForm.editId = row.id;
  shForm.schemeKey = row.schemeKey;
  shForm.num = row.num;
  shForm.startRow = row.startRow;
  shForm.endRow = row.endRow;
  shForm.note = row.note ?? '';
}

/**
 * Создать или обновить окно схем (GraphQL create / update).
 */
async function onSaveSh(): Promise<void> {
  if (monfStore.selectedId == null || !canSaveSh.value) {
    return;
  }
  shBusy.value = true;
  try {
    const input = {
      schemeKey: shForm.schemeKey,
      num: shForm.num,
      startRow: shForm.startRow,
      endRow: shForm.endRow,
      note: shForm.note || null
    };
    if (shForm.editId != null) {
      await updateImpIpgLoadMonfSh(shForm.editId, input);
      $q.notify({ type: 'positive', message: 'Окно схемы сохранено' });
    } else {
      await createImpIpgLoadMonfSh({
        monfKey: monfStore.selectedId,
        ...input
      });
      $q.notify({ type: 'positive', message: 'Окно схемы добавлено' });
    }
    resetShForm();
    await refreshSh();
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка сохранения окна'
    });
  } finally {
    shBusy.value = false;
  }
}

async function onDeleteSh(id: number): Promise<void> {
  shBusy.value = true;
  try {
    await deleteImpIpgLoadMonfSh(id);
    if (shForm.editId === id) {
      resetShForm();
    }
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
    await refreshStagingTables();
    if (result) {
      $q.notify({
        type: 'positive',
        message:
          `Разбор: Row=${result.loadedCount}, отсев≈${result.skippedCount}` +
          ` · вкладки «Промежуточная» / «На проверку»`
      });
      fileInnerTab.value = 'staging';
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
        message: `Подготовка: строек ${result.rootCount}, сумм±${result.hFixed}, блок ${result.hBlocked}`
      });
    }
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка подготовки Monf' });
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
  await ensureOrgLookups();
  void refreshStcParts();
  void refreshStcNodes();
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

<style scoped>
.investment-programs-monf-run-meta {
  min-height: 1.5rem;
  gap: 8px;
}

/* Четыре слота на всю ширину вкладки; подпись + краткая подсказка. */
.investment-programs-monf-toolbar {
  --monf-stage-h: 48px;
  width: 100%;
  min-height: var(--monf-stage-h);
  align-items: stretch;
}

.investment-programs-monf-toolbar__stage {
  flex: 1 1 0;
  min-width: 0;
  min-height: var(--monf-stage-h);
  height: var(--monf-stage-h);
  padding: 2px 8px;
}

.investment-programs-monf-toolbar__write {
  flex: 1 1 0;
  min-width: 0;
  min-height: var(--monf-stage-h);
  height: var(--monf-stage-h);
  gap: 2px;
}

.investment-programs-monf-toolbar__write-btn {
  min-height: 0;
  height: calc((var(--monf-stage-h) - 2px) / 2);
  padding: 0 6px;
  font-size: 0.78rem;
  line-height: 1.15;
}

/* Приглушённый warning для тёмной темы (не сплошной Quasar warning). */
.investment-programs-monf-toolbar__apply {
  background: rgba(242, 192, 55, 0.28) !important;
  color: rgb(242, 210, 120) !important;
  border: 1px solid rgba(242, 192, 55, 0.55);
}

.investment-programs-monf-toolbar__apply:hover:not(.disabled) {
  background: rgba(242, 192, 55, 0.4) !important;
}

.investment-programs-monf-toolbar__hint {
  font-size: 0.68rem;
  line-height: 1.1;
  opacity: 0.85;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}
</style>
