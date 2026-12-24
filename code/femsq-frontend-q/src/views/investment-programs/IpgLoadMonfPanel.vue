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
      <!-- Файл: Параметры | Разбор | Статьи cost | Сверка с ИП | Ход (§6.6.9.14.1) -->
      <QTabPanel name="file" class="q-pa-none column fill-pane no-wrap">
        <QTabs
          v-model="fileInnerTab"
          dense
          class="text-primary shrink-0"
          data-test="investment-programs-monf-file-tabs"
        >
          <QTab
            name="params"
            label="Параметры"
            data-test="investment-programs-monf-tab-params"
          />
          <QTab
            name="parse"
            label="Разбор"
            data-test="investment-programs-monf-tab-parse"
          />
          <QTab
            name="cost"
            label="Статьи cost"
            data-test="investment-programs-monf-tab-cost"
          />
          <QTab
            name="passports"
            :label="passportsTabLabel"
            data-test="investment-programs-monf-tab-passports"
          />
          <QTab name="run" label="Ход" data-test="investment-programs-monf-tab-run" />
        </QTabs>
        <!-- Липкий пайплайн на всём «Файл» (§6.6.9.14.2) -->
        <div
          class="shrink-0 q-px-xs q-pt-xs investment-programs-monf-pipeline"
          data-test="investment-programs-monf-pipeline"
        >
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
              <div class="investment-programs-monf-toolbar__hint">файл ↔ план</div>
            </div>
          </QBtn>
        </div>
          <div
            v-if="pipelinePhaseHint"
            class="text-caption q-mt-xs investment-programs-muted"
            data-test="investment-programs-monf-pipeline-hint"
          >
            {{ pipelinePhaseHint }}
          </div>
        </div>
        <QTabPanels v-model="fileInnerTab" animated class="bg-transparent col column">
      <!-- 1. Параметры: поля + Алиасы/Окна/Заметка (§6.6.9.14) -->
      <QTabPanel name="params" class="q-pa-none column fill-pane no-wrap">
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
                v-model="monfForm.codeColumn"
                dense
                outlined
                label="Колонка кода"
                hint="AF · 32 · или заголовок; пусто = авто"
                data-test="investment-programs-monf-code-column"
              />
            </div>
            <div class="col-2">
              <QInput
                v-model="monfForm.nameColumn"
                dense
                outlined
                label="Колонка имени/stCost"
                hint="AG; пусто = справа от кода"
                data-test="investment-programs-monf-name-column"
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
                label="Фильтр статей"
                :options="monfStcFilterOptions"
                data-test="investment-programs-monf-stc-filter"
                @update:model-value="onMonfStcFilter"
              />
              <div class="text-caption text-grey-8 q-mt-xs" data-test="investment-programs-monf-stc-filter-status">
                {{ monfStcFilterStatus }}
              </div>
            </div>
          </div>

          <QTabs
            v-model="paramsSubTab"
            dense
            class="text-primary shrink-0 q-mt-sm"
            data-test="investment-programs-monf-params-subtabs"
          >
            <QTab name="aliases" label="Алиасы филиалов" />
            <QTab name="fsh" label="Окна схем" />
            <QTab name="note" label="Заметка" data-test="investment-programs-monf-tab-note" />
          </QTabs>
          <QTabPanels v-model="paramsSubTab" animated class="bg-transparent col column">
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
                    label="Начало"
                  />
                </div>
                <div class="col-2">
                  <QInput
                    v-model.number="shForm.endRow"
                    dense
                    outlined
                    type="number"
                    label="Конец"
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

      <!-- 3. Статьи cost (§6.6.9.14) -->
      <QTabPanel
        name="cost"
        class="q-pa-none column fill-pane no-wrap investment-programs-monf-agg"
        data-test="investment-programs-monf-tab-agg"
      >
              <!-- Toolbar: действие + chips + справка -->
              <div
                class="row items-center no-wrap q-gutter-xs q-mb-xs shrink-0"
                data-test="investment-programs-monf-agg-toolbar"
              >
                <div class="text-body2 text-weight-medium">AGG cost</div>
                <QBtn
                  flat
                  dense
                  round
                  size="sm"
                  icon="help_outline"
                  color="grey-7"
                  data-test="investment-programs-monf-agg-help"
                >
                  <QTooltip
                    anchor="bottom middle"
                    self="top middle"
                    :offset="[0, 6]"
                    max-width="360px"
                  >
                    Окна = география декомпозиции лимита по stCost (≥1; без схемы =
                    общий блок). Не путать с «Окна схем». Цикл: окна → фильтр
                    из состава агрегации → «Распознать cost» → ручной выбор
                    в домене → «Подготовить». Если фильтр шире агрегации — ошибка.
                  </QTooltip>
                </QBtn>
                <QBtn
                  unelevated
                  color="secondary"
                  no-caps
                  dense
                  label="Распознать cost"
                  :disable="monfStore.selectedId == null || aggBusy"
                  :loading="monfStore.recognizingAggCost"
                  data-test="investment-programs-monf-agg-recognize"
                  @click="onRecognizeAggCost"
                />
                <div
                  v-if="aggCostSummary"
                  class="row items-center q-gutter-xs"
                  data-test="investment-programs-monf-agg-recognize-summary"
                >
                  <QChip
                    dense
                    size="sm"
                    outline
                    color="primary"
                    :label="`в AGG ${aggCostSummary.inAggCount}`"
                  />
                  <QChip
                    dense
                    size="sm"
                    :outline="aggCostSummary.stampedCount === 0"
                    :color="aggCostSummary.stampedCount > 0 ? 'positive' : 'warning'"
                    :label="`штамп ${aggCostSummary.stampedCount}`"
                  />
                  <QChip
                    dense
                    size="sm"
                    outline
                    :color="aggCostSummary.manualCount > 0 ? 'secondary' : 'grey-7'"
                    :label="`ручных ${aggCostSummary.manualCount}`"
                    data-test="investment-programs-monf-agg-manual-chip"
                  />
                  <QChip
                    dense
                    size="sm"
                    outline
                    :color="aggCostSummary.skippedFilter > 0 ? 'warning' : 'grey-7'"
                    :label="`вне фильтра ${aggCostSummary.skippedFilter}`"
                  />
                  <QChip
                    dense
                    size="sm"
                    outline
                    :color="aggCostSummary.ambiguousCount > 0 ? 'negative' : 'grey-7'"
                    :label="`неоднозн. ${aggCostSummary.ambiguousCount}`"
                  />
                </div>
              </div>

              <QTabs
                v-model="aggInnerTab"
                dense
                class="text-primary shrink-0"
                active-color="primary"
                indicator-color="primary"
                align="left"
                data-test="investment-programs-monf-agg-inner-tabs"
              >
                <QTab
                  name="windows"
                  :label="`Окна (${aggRows.length})`"
                  data-test="investment-programs-monf-agg-inner-windows"
                />
                <QTab
                  name="review"
                  :label="
                    aggCostReviewRows.length > 0
                      ? `Обзор (${aggCostReviewRows.length})`
                      : 'Обзор'
                  "
                  data-test="investment-programs-monf-agg-inner-review"
                />
              </QTabs>

              <QTabPanels
                v-model="aggInnerTab"
                class="col column fill-pane"
                animated
                keep-alive
              >
                <QTabPanel name="windows" class="q-pa-none column fill-pane no-wrap">
                  <div class="row q-col-gutter-xs items-end q-mb-xs shrink-0">
                    <div class="col-3">
                      <QSelect
                        v-model="aggForm.schemeKey"
                        dense
                        outlined
                        emit-value
                        map-options
                        :clearable="canPickAggAgentWide"
                        label="Схема (пусто = в целом по агенту)"
                        :options="aggSchemeOptions"
                        :hint="
                          !canPickAggAgentWide && aggForm.schemeKey == null
                            ? 'Блок «в целом» уже есть — ≤1 на Monf'
                            : occupiedAggSchemeKeys.size > 0
                              ? '≤1 блок на схему / на «в целом»'
                              : undefined
                        "
                        data-test="investment-programs-monf-agg-scheme"
                      />
                    </div>
                    <div class="col-1">
                      <QInput
                        v-model.number="aggForm.num"
                        dense
                        outlined
                        type="number"
                        label="№"
                      />
                    </div>
                    <div class="col-1">
                      <QInput
                        v-model.number="aggForm.startRow"
                        dense
                        outlined
                        type="number"
                        label="Начало"
                        data-test="investment-programs-monf-agg-start"
                      />
                    </div>
                    <div class="col-1">
                      <QInput
                        v-model.number="aggForm.endRow"
                        dense
                        outlined
                        type="number"
                        label="Конец"
                        data-test="investment-programs-monf-agg-end"
                      />
                    </div>
                    <div class="col">
                      <QInput
                        v-model="aggForm.note"
                        dense
                        outlined
                        label="Заметка"
                        data-test="investment-programs-monf-agg-note"
                      />
                    </div>
                    <div class="col-auto">
                      <QBtn
                        unelevated
                        color="primary"
                        no-caps
                        dense
                        :label="aggForm.editId != null ? 'Сохранить' : 'Добавить'"
                        :disable="!canSaveAgg"
                        :loading="aggBusy"
                        data-test="investment-programs-monf-agg-add"
                        @click="onSaveAgg"
                      />
                    </div>
                    <div v-if="aggForm.editId != null" class="col-auto">
                      <QBtn
                        flat
                        dense
                        no-caps
                        label="Отмена"
                        :disable="aggBusy"
                        data-test="investment-programs-monf-agg-cancel"
                        @click="resetAggForm"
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
                    hide-bottom
                    :pagination="{ rowsPerPage: 0 }"
                    row-key="id"
                    :rows="aggRows"
                    :columns="aggColumns"
                    :loading="aggBusy"
                    data-test="investment-programs-monf-agg-table"
                  >
                    <template #body-cell-scheme="props">
                      <QTd :props="props">{{ aggSchemeLabel(props.row.schemeKey) }}</QTd>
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
                          :disable="aggBusy"
                          data-test="investment-programs-monf-agg-edit"
                          @click="onEditAgg(props.row)"
                        />
                        <QBtn
                          flat
                          dense
                          round
                          size="sm"
                          icon="delete"
                          color="negative"
                          :disable="aggBusy"
                          data-test="investment-programs-monf-agg-delete"
                          @click="onDeleteAgg(props.row.id)"
                        />
                      </QTd>
                    </template>
                  </FemsqTable>
                </QTabPanel>

                <QTabPanel
                  name="review"
                  class="q-pa-none column fill-pane no-wrap"
                  data-test="investment-programs-monf-agg-review-zone"
                >
                  <div class="text-caption q-mb-xs shrink-0">
                    Обзор распознавания
                    <span class="text-grey-7"
                      >· имя → домен · сетка B1s · клик — панель · смена узла в домене</span
                    >
                  </div>
                  <FemsqTable
                    v-if="aggCostReviewRows.length > 0"
                    class="col"
                    root-class="col"
                    dense
                    flat
                    bordered
                    fill
                    row-key="reviewKey"
                    :rows="aggCostReviewRows"
                    :columns="aggCostReviewColumns"
                    :loading="monfStore.recognizingAggCost"
                    :pagination="{ rowsPerPage: 0 }"
                    :row-class="aggReviewRowClass"
                    data-test="investment-programs-monf-agg-review-table"
                    @row-click="onAggReviewRowClick"
                  >
                    <template #body-cell-excelRow="props">
                      <QTd
                        :props="props"
                        class="cursor-pointer"
                        :class="{ 'bg-blue-1': isAggReviewRowSelected(props.row) }"
                        :data-test="`investment-programs-monf-agg-review-excel-${props.row.excelRow}`"
                        @click="selectAggReviewRow(props.row)"
                      >
                        {{
                          props.row.excelRow != null && props.row.excelRow < 0
                            ? 'дыра'
                            : props.row.excelRow
                        }}
                      </QTd>
                    </template>
                    <template #body-cell-name="props">
                      <QTd
                        :props="props"
                        class="cursor-pointer"
                        :class="{ 'bg-blue-1': isAggReviewRowSelected(props.row) }"
                        @click="selectAggReviewRow(props.row)"
                      >
                        {{ props.row.name }}
                      </QTd>
                    </template>
                    <template #body-cell-stcKey="props">
                      <QTd
                        :props="props"
                        class="text-right"
                        :class="{ 'bg-blue-1': isAggReviewRowSelected(props.row) }"
                      >
                        {{ props.row.stcKey ?? '—' }}
                      </QTd>
                    </template>
                    <template #body-cell-scheme="props">
                      <QTd
                        :props="props"
                        :class="{ 'bg-blue-1': isAggReviewRowSelected(props.row) }"
                      >
                        {{ aggSchemeLabel(props.row.schemeKey) }}
                      </QTd>
                    </template>
                    <template #body-cell-stcSource="props">
                      <QTd
                        :props="props"
                        :class="{ 'bg-blue-1': isAggReviewRowSelected(props.row) }"
                      >
                        {{ props.row.stcSource === 'MANUAL' ? 'ручной' : 'авто' }}
                      </QTd>
                    </template>
                    <template #body-cell-nameStatus="props">
                      <QTd
                        :props="props"
                        :class="{ 'bg-blue-1': isAggReviewRowSelected(props.row) }"
                      >
                        {{ aggNameStatusLabel(props.row.nameStatus) }}
                      </QTd>
                    </template>
                    <template #body-cell-gridStatus="props">
                      <QTd
                        :props="props"
                        class="cursor-pointer"
                        :class="{ 'bg-blue-1': isAggReviewRowSelected(props.row) }"
                        @click="selectAggReviewRow(props.row)"
                      >
                        {{ aggGridStatusLabel(props.row.gridStatus) }}
                      </QTd>
                    </template>
                    <template #body-cell-domainDepth="props">
                      <QTd
                        :props="props"
                        class="text-right"
                        :class="{ 'bg-blue-1': isAggReviewRowSelected(props.row) }"
                      >
                        {{ props.row.domainDepth ?? '—' }}
                      </QTd>
                    </template>
                  </FemsqTable>
                  <div
                    v-else
                    class="col flex flex-center text-caption text-grey-7 investment-programs-monf-agg__review-empty"
                    data-test="investment-programs-monf-agg-review-empty"
                  >
                    Нет AggRow — нажмите «Распознать cost» (читается Excel ∈ AGG, F5
                    подтянет обзор из БД).
                  </div>
                  <div
                    v-if="selectedAggReviewRow"
                    class="shrink-0 q-pa-sm q-mt-xs rounded-borders bg-grey-2 investment-programs-monf-agg__review-detail"
                    data-test="investment-programs-monf-agg-review-detail"
                  >
                    <div class="text-subtitle2 q-mb-xs">
                      Пункт
                      <span v-if="selectedAggReviewRow.excelRow != null && selectedAggReviewRow.excelRow >= 0">
                        · Excel {{ selectedAggReviewRow.excelRow }}
                      </span>
                      <span v-else-if="selectedAggReviewRow.gridStatus === 'HOLE'"> · дыра scope</span>
                    </div>
                    <div class="text-body2">
                      <div>
                        <span class="text-grey-7">Имя:</span>
                        {{ selectedAggReviewRow.name || '—' }}
                        <span v-if="selectedAggReviewRow.stcKey != null" class="q-ml-sm">
                          · stc {{ selectedAggReviewRow.stcKey }}
                        </span>
                        <span class="q-ml-sm text-grey-7">
                          ·
                          {{
                            selectedAggReviewRow.stcSource === 'MANUAL' ? 'ручной' : 'авто'
                          }}
                        </span>
                      </div>
                      <div>
                        <span class="text-grey-7">Имя→домен:</span>
                        {{ aggNameStatusLabel(selectedAggReviewRow.nameStatus) }}
                        ·
                        <span class="text-grey-7">Сетка:</span>
                        {{ aggGridStatusLabel(selectedAggReviewRow.gridStatus) }}
                      </div>
                      <div>
                        <span class="text-grey-7">Путь домена:</span>
                        {{ selectedAggReviewRow.domainPath || '—' }}
                        <span v-if="selectedAggReviewRow.domainDepth != null" class="q-ml-sm">
                          · глубина {{ selectedAggReviewRow.domainDepth }}
                        </span>
                      </div>
                      <div v-if="selectedAggReviewRow.missingParentKey != null">
                        <span class="text-grey-7">Нет в AGG родителя:</span>
                        {{ selectedAggReviewRow.missingParentName || selectedAggReviewRow.missingParentKey }}
                        ({{ selectedAggReviewRow.missingParentKey }})
                      </div>
                      <div class="q-mt-xs text-weight-medium">
                        {{ selectedAggReviewRow.actionHint || '—' }}
                      </div>
                      <div
                        v-if="
                          selectedAggReviewRow.id != null &&
                          selectedAggReviewRow.excelRow != null &&
                          selectedAggReviewRow.excelRow >= 0
                        "
                        class="row q-gutter-sm q-mt-sm"
                      >
                        <QBtn
                          unelevated
                          color="primary"
                          no-caps
                          dense
                          label="Выбрать в домене…"
                          :loading="aggDomainPickerBusy"
                          data-test="investment-programs-monf-agg-pick-domain"
                          @click="openAggDomainPicker(selectedAggReviewRow)"
                        />
                        <QBtn
                          v-if="selectedAggReviewRow.stcSource === 'MANUAL'"
                          flat
                          dense
                          no-caps
                          color="grey-8"
                          label="Сбросить к авто"
                          :loading="aggDomainPickerBusy"
                          data-test="investment-programs-monf-agg-reset-auto"
                          @click="onResetAggRowToAuto(selectedAggReviewRow)"
                        />
                      </div>
                    </div>
                  </div>
                </QTabPanel>
              </QTabPanels>
      </QTabPanel>

      <!-- 2. Разбор: Промежуточная | На проверку (§6.6.9.14) -->
      <QTabPanel name="parse" class="q-pa-none column fill-pane no-wrap">
        <QTabs
          v-model="parseSubTab"
          dense
          class="text-primary shrink-0"
          data-test="investment-programs-monf-parse-subtabs"
        >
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
        <QTabPanels v-model="parseSubTab" animated class="bg-transparent col column">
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

      <!-- 4. Сверка с ИП: каркас гридов 2+4 (§6.6.9.14.3 → данные в 13.1/13.2) -->
      <QTabPanel
        name="passports"
        class="q-pa-none column fill-pane no-wrap"
        data-test="investment-programs-monf-passports"
      >
        <div
          class="row items-center no-wrap q-gutter-xs q-px-sm q-pt-sm shrink-0"
          data-test="investment-programs-monf-passports-summary"
        >
          <div class="text-caption investment-programs-muted">После «Подготовить»</div>
          <QChip
            dense
            size="sm"
            outline
            :color="passportBasket2Count > 0 ? 'warning' : 'grey-7'"
            :label="`очередь: ${passportBasket2Count}`"
            data-test="investment-programs-monf-passports-badge-2"
          />
          <QChip
            dense
            size="sm"
            outline
            :color="passportBasket4Count > 0 ? 'secondary' : 'grey-7'"
            :label="`вне сверки: ${passportBasket4Count}`"
            data-test="investment-programs-monf-passports-badge-4"
          />
          <QBtnToggle
            v-model="passportSchemeFilter"
            dense
            unelevated
            toggle-color="primary"
            :options="passportSchemeFilterOptions"
            data-test="investment-programs-monf-passports-scheme-filter"
          />
          <QInput
            v-model="passportSearch"
            dense
            outlined
            clearable
            class="col"
            label="Код / имя"
            data-test="investment-programs-monf-passports-search"
          />
        </div>

        <div
          class="col column no-wrap q-px-sm q-pt-xs investment-programs-monf-passports-basket2"
          data-test="investment-programs-monf-passports-basket2"
        >
          <div class="text-body2 text-weight-medium shrink-0">
            Несопоставленные пункты
          </div>
          <div
            class="row items-center no-wrap q-gutter-xs q-mb-xs shrink-0"
            data-test="investment-programs-monf-passports-basket2-toolbar"
          >
            <QBtnToggle
              v-model="passportBasket2View"
              dense
              unelevated
              toggle-color="primary"
              :options="passportBasket2ViewOptions"
              data-test="investment-programs-monf-passports-basket2-view"
            />
            <QSpace />
            <QBtn
              flat
              dense
              no-caps
              color="primary"
              label="Обновить"
              :disable="monfStore.selectedId == null"
              :loading="passportBasketsLoading"
              data-test="investment-programs-monf-passports-refresh"
              @click="onRefreshPassports"
            />
            <QBtn
              outline
              dense
              no-caps
              color="secondary"
              label="Сменить привязку"
              :disable="!passportCanRebind"
              data-test="investment-programs-monf-passports-rebind"
              @click="openPassportRebind"
            >
              <QTooltip>
                {{
                  passportCanRebind
                    ? 'Выбор ROOT-кандидата (локально до accept)'
                    : 'Выберите строку вида A с кандидатами'
                }}
              </QTooltip>
            </QBtn>
            <QBtn
              unelevated
              dense
              no-caps
              color="primary"
              label="Принять lim из ipgPn"
              :disable="!passportCanAcceptLim"
              :loading="passportAcceptLimLoading"
              data-test="investment-programs-monf-passports-accept-lim"
              @click="onAcceptPassportLim"
            >
              <QTooltip>
                {{
                  passportCanAcceptLim
                    ? 'lim←SmTtl · SE месяцы · stamp ipgPn · PART'
                    : 'Нужна строка вида A с привязкой staging'
                }}
              </QTooltip>
            </QBtn>
            <QBtn
              flat
              dense
              no-caps
              color="grey-8"
              label="Открыть в Разборе"
              data-test="investment-programs-monf-passports-open-parse"
              @click="onOpenPassportsInParse"
            />
          </div>
          <div
            v-if="passportSelectedBasket2"
            class="text-caption investment-programs-muted q-mb-xs shrink-0"
            data-test="investment-programs-monf-passports-selection"
          >
            Выбрано: {{ passportSelectedBasket2.code || '—' }}
            · {{ passportSelectedBasket2.ipgPnLabel || passportSelectedBasket2.status }}
            <span v-if="passportSelectedBasket2.stagingLabel">
              · {{ passportSelectedBasket2.stagingLabel }}
            </span>
          </div>
          <div class="col column no-wrap">
            <FemsqTable
              class="col"
              root-class="col"
              dense
              flat
              bordered
              fill
              row-key="rowKey"
              :rows="passportBasket2Rows"
              :columns="passportBasket2Columns"
              :row-class="passportBasket2RowClass"
              data-test="investment-programs-monf-passports-basket2-table"
              @row-click="onPassportBasket2RowClick"
            />
            <div
              v-if="passportBasket2Rows.length === 0"
              class="investment-programs-muted text-caption q-mt-xs shrink-0"
              data-test="investment-programs-monf-passports-basket2-empty"
            >
              Пусто: выполните «Подготовить», затем «Обновить». Accept lim — 6.6.9.13.3.
            </div>
          </div>
        </div>

        <div
          class="col column no-wrap q-px-sm q-pb-sm q-pt-xs investment-programs-monf-passports-basket4"
          data-test="investment-programs-monf-passports-basket4"
        >
          <div class="text-body2 text-weight-medium shrink-0">
            Вне сверки
          </div>
          <div
            class="row items-center no-wrap q-gutter-xs q-mb-xs shrink-0"
            data-test="investment-programs-monf-passports-basket4-toolbar"
          >
            <QBtnToggle
              v-model="passportBasket4RoleFilter"
              dense
              unelevated
              toggle-color="primary"
              :options="passportBasket4RoleOptions"
              data-test="investment-programs-monf-passports-basket4-roles"
            />
          </div>
          <div class="col column no-wrap">
            <FemsqTable
              class="col"
              root-class="col"
              dense
              flat
              bordered
              fill
              row-key="rowKey"
              :rows="passportBasket4Rows"
              :columns="passportBasket4Columns"
              :row-class="passportBasket4RowClass"
              data-test="investment-programs-monf-passports-basket4-table"
              @row-click="onPassportBasket4RowClick"
            />
            <div
              v-if="passportBasket4Rows.length === 0"
              class="investment-programs-muted text-caption q-mt-xs shrink-0"
              data-test="investment-programs-monf-passports-basket4-empty"
            >
              Пусто вне сверки (или фильтр роли / схемы ничего не оставил).
            </div>
          </div>
        </div>

        <QDialog
          v-model="passportRebindOpen"
          persistent
          data-test="investment-programs-monf-passports-rebind-dialog"
        >
          <QCard style="min-width: 28rem; max-width: 40rem">
            <QCardSection class="text-subtitle2">
              Сменить привязку staging
            </QCardSection>
            <QCardSection class="q-pt-none">
              <div class="text-caption q-mb-sm investment-programs-muted">
                {{ passportSelectedBasket2?.ipgPnLabel || passportSelectedBasket2?.code || '—' }}
                · кандидатов {{ passportSelectedBasket2?.candidatesCount ?? 0 }}
              </div>
              <QSelect
                v-model="passportRebindStagingKey"
                dense
                outlined
                emit-value
                map-options
                clearable
                label="ROOT-носитель"
                :options="passportRebindOptions"
                data-test="investment-programs-monf-passports-rebind-select"
              />
            </QCardSection>
            <QCardActions align="right">
              <QBtn
                flat
                no-caps
                label="Отмена"
                data-test="investment-programs-monf-passports-rebind-cancel"
                @click="passportRebindOpen = false"
              />
              <QBtn
                unelevated
                no-caps
                color="primary"
                label="Применить"
                data-test="investment-programs-monf-passports-rebind-apply"
                @click="applyPassportRebind"
              />
            </QCardActions>
          </QCard>
        </QDialog>
      </QTabPanel>

      <!-- 5. Ход: полный лог (тулбар липкий на Файл, §6.6.9.14.2) -->
      <QTabPanel name="run" class="q-pa-none column fill-pane no-wrap">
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



        </QTabPanels>
      </QTabPanel>

      <QTabPanel name="coverage" class="q-pa-none column fill-pane no-wrap">
        <div class="row q-col-gutter-sm items-center q-px-sm q-pt-sm shrink-0">
          <div class="col-auto">
            <QBtn
              dense
              unelevated
              color="primary"
              label="Обновить покрытие"
              :loading="monfStore.covering"
              :disable="monfStore.selectedId == null || monfStore.busy"
              :title="
                monfStore.selectedId == null
                  ? 'Сначала выберите файл Monf в полоске выше'
                  : monfStore.busy
                    ? 'Дождитесь окончания текущей операции Monf'
                    : 'Загрузить покрытие (lazy)'
              "
              data-test="investment-programs-monf-coverage-refresh"
              @click="onCoverageRefresh"
            />
          </div>
          <div
            v-if="monfStore.coverageResult"
            class="col text-caption"
            data-test="investment-programs-monf-coverage-summary"
          >
            пунктов {{ monfStore.coverageResult.rowCount }}
            · покрыто {{ monfStore.coverageResult.coveredCount }}
            · дыр {{ monfStore.coverageResult.missingCount }}
            · совпало {{ monfStore.coverageResult.okCount }}
            · расхождение {{ monfStore.coverageResult.deltaCount }}
            · зачёт {{ monfStore.coverageResult.sitePassCount }}
            · в Excel {{ monfStore.coverageResult.excelRowCount }}
            · зачёт Excel {{ monfStore.coverageResult.excelSitePassCount }}
            · очередь сверки {{ monfStore.coverageResult.excelPassportCount }}
            · схема не определена {{ monfStore.coverageResult.stubSchemePointCount }}
            · схема 4 после плана {{ monfStore.coverageResult.stubAfterPlanCount }}
            · план #{{ monfStore.coverageResult.utPlKey }}
            <template v-if="monfStore.coverageResult.agentTotals">
              · итоги: {{ monfStore.coverageResult.agentTotals.verdictLabel }}
            </template>
          </div>
        </div>
        <div
          v-if="monfStore.coverageResult?.agentTotals?.fileRefused"
          class="text-negative text-caption q-px-sm q-pt-xs shrink-0"
          data-test="investment-programs-monf-coverage-totals-warn"
        >
          {{ monfStore.coverageResult.agentTotals.verdictLabel }}
          <template v-if="monfStore.coverageResult.agentTotals.totalExcelRow != null">
            · строка Excel {{ monfStore.coverageResult.agentTotals.totalExcelRow }}
          </template>
          . План не достоверен, пока блок итогов файла противоречив.
        </div>
        <div
          v-if="monfStore.coverageResult && monfStore.coverageResult.stubAfterPlanCount > 0"
          class="text-negative text-caption q-px-sm q-pt-xs shrink-0"
          data-test="investment-programs-monf-coverage-stub-warn"
        >
          После плана осталась схема 4 («Не определена») у
          {{ monfStore.coverageResult.stubAfterPlanCount }} пункт(ов) с UtPlP — см. подвкладку
          «Агент×схема».
        </div>
        <div
          v-if="monfStore.selectedId == null"
          class="investment-programs-muted q-px-sm q-pt-xs shrink-0"
          data-test="investment-programs-monf-coverage-need-monf"
        >
          Выберите файл Monf в полоске выше (например «LdM smoke 051») — затем «Обновить покрытие».
        </div>
        <div
          v-else-if="!monfStore.coverageResult && !monfStore.covering"
          class="investment-programs-muted q-px-sm q-pt-xs shrink-0"
          data-test="investment-programs-monf-coverage-hint"
        >
          Покрытие: зерно пунктов ИП, сводка агент×схема и итоги агента.
          Загрузка — по кнопке (lazy).
        </div>
        <QTabs
          v-model="coverageSubTab"
          dense
          class="text-primary shrink-0 q-px-sm"
          data-test="investment-programs-monf-coverage-subtabs"
        >
          <QTab
            name="grain"
            label="Зерно"
            data-test="investment-programs-monf-coverage-tab-grain"
          />
          <QTab
            name="agSh"
            label="Агент×схема"
            data-test="investment-programs-monf-coverage-tab-agsh"
          />
          <QTab
            name="totals"
            label="Итоги агента"
            data-test="investment-programs-monf-coverage-tab-totals"
          />
        </QTabs>
        <QTabPanels v-model="coverageSubTab" animated class="bg-transparent col column">
          <QTabPanel name="grain" class="q-pa-sm column fill-pane no-wrap">
            <div class="row items-center q-gutter-md q-mb-sm shrink-0">
              <QToggle
                v-model="coverageExcelOnly"
                dense
                label="Контур Excel"
                data-test="investment-programs-monf-coverage-excel-only"
              />
              <QToggle
                v-model="coverageGrainProblemsOnly"
                dense
                label="Только без зачёта / дыры / расхождение"
                data-test="investment-programs-monf-coverage-grain-problems-only"
              />
            </div>
            <FemsqTable
              v-if="monfStore.coverageResult"
              fill
              class="col"
              dense
              flat
              bordered
              row-key="ipgpKey"
              :rows="coverageVisibleRows"
              :columns="coverageColumns"
              data-test="investment-programs-monf-coverage-table"
            />
          </QTabPanel>
          <QTabPanel name="agSh" class="q-pa-sm column fill-pane no-wrap">
            <div class="row items-center q-mb-sm shrink-0">
              <QToggle
                v-model="coverageAgShProblemsOnly"
                dense
                label="Только схема 4 / дыры / расхождение"
                data-test="investment-programs-monf-coverage-agsh-problems-only"
              />
            </div>
            <FemsqTreeList
              v-if="monfStore.coverageResult"
              fill
              class="col"
              :nodes="coverageAgShTree"
              node-key="key"
              children-key="children"
              leaf-key="leaf"
              :columns="coverageAgShTreeColumns"
              filter-mode="roots-or-descendants"
              expand-on-click
              v-model:expanded-keys="coverageAgShExpandedKeys"
              data-test="investment-programs-monf-coverage-agsh-table"
            >
              <template #empty>Нет строк агент×схема</template>
            </FemsqTreeList>
          </QTabPanel>
          <QTabPanel name="totals" class="q-pa-sm column fill-pane no-wrap">
            <div
              v-if="monfStore.coverageResult?.agentTotals"
              class="text-caption q-mb-sm shrink-0"
              data-test="investment-programs-monf-coverage-totals-summary"
            >
              {{ monfStore.coverageResult.agentTotals.verdictLabel }}
              · фильтр {{ monfStore.coverageResult.agentTotals.filterLabel || '—' }}
              · округление {{ monfStore.coverageResult.agentTotals.qCount }}
              · отказ {{ monfStore.coverageResult.agentTotals.aCount }}
              · нет разбивки {{ monfStore.coverageResult.agentTotals.sCount }}
            </div>
            <div
              v-if="coverageTotalsProblems.length"
              class="investment-programs-monf-coverage-totals-problems text-negative text-caption q-mb-sm"
              data-test="investment-programs-monf-coverage-totals-problems"
            >
              <div v-for="(line, idx) in coverageTotalsProblems" :key="idx">{{ line }}</div>
            </div>
            <QTabs
              v-model="coverageTotalsPane"
              dense
              class="text-primary shrink-0"
              data-test="investment-programs-monf-coverage-totals-panes"
            >
              <QTab
                name="articles"
                label="Статьи"
                data-test="investment-programs-monf-coverage-totals-tab-articles"
              />
              <QTab
                name="months"
                label="Месяцы «Всего»"
                data-test="investment-programs-monf-coverage-totals-tab-months"
              />
            </QTabs>
            <QTabPanels
              v-model="coverageTotalsPane"
              animated
              class="bg-transparent col column"
            >
              <QTabPanel name="articles" class="q-pa-none column fill-pane no-wrap">
                <FemsqTable
                  v-if="monfStore.coverageResult?.agentTotals"
                  fill
                  class="col"
                  dense
                  flat
                  bordered
                  row-key="rowKey"
                  :rows="coverageTotalsRows"
                  :columns="coverageTotalsColumns"
                  data-test="investment-programs-monf-coverage-totals-table"
                />
              </QTabPanel>
              <QTabPanel name="months" class="q-pa-none column fill-pane no-wrap">
                <FemsqTable
                  v-if="monfStore.coverageResult?.agentTotals"
                  fill
                  class="col"
                  dense
                  flat
                  bordered
                  row-key="month"
                  :rows="monfStore.coverageResult.agentTotals.months"
                  :columns="coverageTotalsMonthColumns"
                  data-test="investment-programs-monf-coverage-totals-months"
                />
              </QTabPanel>
            </QTabPanels>
          </QTabPanel>
        </QTabPanels>
      </QTabPanel>

      <QTabPanel name="settings" class="q-pa-none column fill-pane no-wrap">
        <div class="text-caption q-mb-xs shrink-0 q-px-sm q-pt-sm">
          Путь: окна агрегации на «Параметры» → фильтр из состава агрегации текущего файла → «Распознать cost».
          Роли «слагаемое» / «кроме того» ставятся вручную.
          <span v-if="costNetLabel" class="q-ml-sm">Сетка затрат: {{ costNetLabel }}</span>
          <span v-if="monfStore.selectedId != null" class="q-ml-sm">
            Файл #{{ monfStore.selectedId }} · статей агрегации {{ aggCompositionKeys.size }}
          </span>
          <span v-else class="q-ml-sm text-warning">Выберите файл на вкладке «Файл».</span>
        </div>
        <div v-if="aggCompositionError" class="text-negative text-caption q-px-sm q-mb-xs shrink-0">
          {{ aggCompositionError }}
        </div>
        <div class="row q-col-gutter-xs items-end q-mb-xs shrink-0 q-px-sm">
          <div class="col-4">
            <QInput
              v-model="partForm.name"
              dense
              outlined
              label="Наименование фильтра"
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
              :label="partForm.editId != null ? 'Сохранить шапку' : 'Новый фильтр'"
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
          Дерево фильтра
          <span v-if="selectedPart" class="text-weight-regular text-caption">
            · {{ selectedPart.name }} (#{{ selectedPart.id }})
          </span>
        </div>
        <div v-if="selectedPart" class="row q-col-gutter-xs items-center q-mb-xs shrink-0 q-px-sm">
          <QBtn
            dense
            color="primary"
            no-caps
            label="Сохранить фильтр"
            :loading="partBusy"
            data-test="investment-programs-monf-part-save-filter"
            @click="onSavePartFilter"
          />
        </div>
        <div v-if="selectedPart && partTreeSelectedKey != null" class="row q-col-gutter-xs items-end q-mb-xs shrink-0 q-px-sm">
          <div class="col-auto text-caption">stc {{ partTreeSelectedKey }}</div>
          <div class="col-2">
            <QToggle
              :model-value="partDraft[partTreeSelectedKey]?.load === true"
              dense
              label="В фильтре"
              :disable="partBusy || partTreeSelectedKey === 212 || !aggCompositionKeys.has(partTreeSelectedKey)"
              @update:model-value="setPartDraftLoad(partTreeSelectedKey, $event)"
            />
          </div>
          <div class="col-3">
            <QSelect
              :model-value="partDraft[partTreeSelectedKey]?.role ?? null"
              dense
              outlined
              emit-value
              map-options
              clearable
              label="Роль"
              :options="partRoleOptions"
              :disable="partBusy || partTreeSelectedKey === 212 || !aggCompositionKeys.has(partTreeSelectedKey)"
              data-test="investment-programs-monf-part-role"
              @update:model-value="setPartDraftRole(partTreeSelectedKey, $event)"
            />
          </div>
          <div class="col-3 text-caption">
            Предок фильтра: {{ partDraftAncestorLabel(partTreeSelectedKey) }}
          </div>
        </div>
        <div v-if="partFilterErrors.length" class="text-negative text-caption q-px-sm q-mb-xs shrink-0">
          {{ partFilterErrors.join(' · ') }}
        </div>
        <div v-else-if="!selectedPart" class="text-caption text-grey-7 q-px-sm q-mb-xs shrink-0">
          Выберите фильтр в таблице — появится дерево сетки затрат.
        </div>
        <FemsqTreeList
          v-if="selectedPart"
          class="col"
          :nodes="partFilterTree"
          node-key="key"
          children-key="children"
          leaf-key="leaf"
          :columns="partFilterTreeColumns"
          expand-on-click
          fill
          v-model:selected-key="partTreeSelectedKey"
          v-model:expanded-keys="partTreeExpandedKeys"
          data-test="investment-programs-monf-part-filter-tree"
        >
          <template #empty>Нет узлов сетки затрат</template>
        </FemsqTreeList>
      </QTabPanel>
    </QTabPanels>

    <QDialog
      v-model="aggDomainPickerOpen"
      persistent
      data-test="investment-programs-monf-agg-domain-dialog"
    >
      <QCard
        class="column no-wrap investment-programs-monf-agg-domain-card"
        style="min-width: 640px; max-width: 960px; width: 92vw; height: 85vh"
      >
        <QCardSection class="row items-center q-pb-none shrink-0">
          <div class="text-h6 col">Выбор пункта домена</div>
          <QBtn flat round dense icon="close" v-close-popup />
        </QCardSection>
        <QCardSection class="shrink-0">
          <div class="text-body2">
            Строка Excel
            <strong>{{ aggDomainPickerExcelRow ?? '—' }}</strong>
            · «{{ aggDomainPickerFileName || '—' }}»
          </div>
          <div v-if="aggDomainPickerCurrentStc != null" class="text-caption text-grey-7">
            Сейчас: stc {{ aggDomainPickerCurrentStc }}
            <span v-if="aggDomainPickerAutoStc != null">
              · авто {{ aggDomainPickerAutoStc }}
            </span>
          </div>
          <QInput
            v-model="aggDomainPickerFilter"
            dense
            outlined
            clearable
            class="q-mt-sm"
            label="Поиск по имени / stcKey"
            data-test="investment-programs-monf-agg-domain-filter"
          />
        </QCardSection>
        <QCardSection class="col column q-pt-none" style="min-height: 0">
          <div v-if="aggDomainPickerLoading" class="text-grey-7 q-pa-md">Загрузка дерева…</div>
          <FemsqTreeList
            v-else
            class="col"
            style="min-height: 0; height: 100%"
            :nodes="aggDomainPickerTree"
            node-key="key"
            children-key="children"
            leaf-key="leaf"
            :columns="aggDomainPickerColumns"
            expand-on-click
            fill
            v-model:selected-key="aggDomainPickerSelectedKey"
            v-model:expanded-keys="aggDomainPickerExpandedKeys"
            data-test="investment-programs-monf-agg-domain-tree"
          >
            <template #empty>Нет узлов (проверьте сеть затрат)</template>
          </FemsqTreeList>
        </QCardSection>
        <QCardSection
          v-if="aggDomainPickerSelectedNode"
          class="shrink-0 bg-grey-2 investment-programs-monf-agg-domain-names"
          data-test="investment-programs-monf-agg-domain-names"
        >
          <div class="text-subtitle2">
            Выбран: stc {{ aggDomainPickerSelectedNode.stcKey }} ·
            {{ aggDomainPickerSelectedNode.label }}
          </div>
          <div class="text-caption text-grey-8 q-mt-xs">Имена (для распознавания Excel)</div>
          <ul
            v-if="aggDomainPickerSelectedNames.length"
            class="investment-programs-monf-agg-domain-names__list q-mt-xs q-mb-none"
          >
            <li
              v-for="(nm, idx) in aggDomainPickerSelectedNames"
              :key="nm + '-' + idx"
              class="investment-programs-monf-agg-domain-names__item"
            >
              {{ nm }}
            </li>
          </ul>
          <div v-else class="text-caption text-grey-7 q-mt-xs">—</div>
        </QCardSection>
        <QCardActions align="right" class="shrink-0">
          <QBtn flat no-caps label="Отмена" v-close-popup />
          <QBtn
            flat
            no-caps
            color="grey-8"
            label="Сбросить к авто"
            :loading="aggDomainPickerBusy"
            :disable="aggDomainPickerRowId == null"
            data-test="investment-programs-monf-agg-domain-reset"
            @click="onConfirmAggDomainReset"
          />
          <QBtn
            unelevated
            no-caps
            color="primary"
            label="Выбрать"
            :loading="aggDomainPickerBusy"
            :disable="aggDomainPickerSelectedNode == null || aggDomainPickerRowId == null"
            data-test="investment-programs-monf-agg-domain-apply"
            @click="onConfirmAggDomainPick"
          />
        </QCardActions>
      </QCard>
    </QDialog>
  </div>
</template>

<script setup lang="ts">
/**
 * Вкладка «Загрузка помесячных планов» — раскладка §6.13.3 (Файл / Покрытие / Настройки).
 */
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue';
import {
  QBanner,
  QBtn,
  QBtnToggle,
  QCard,
  QCardActions,
  QCardSection,
  QChip,
  QDialog,
  QInput,
  QSelect,
  QSpace,
  QTab,
  QTabPanel,
  QTabPanels,
  QTabs,
  QTd,
  QToggle,
  QTooltip,
  useQuasar
} from 'quasar';
import {
  FemsqCardStrip,
  FemsqTable,
  FemsqTreeList,
  actionsColumn,
  formatMln,
  mlnTreeListColumn,
  type FemsqTableColumn,
  type FemsqTreeKey,
  type FemsqTreeListColumn
} from 'fequlib';

import { useIpgLeavesStore } from '@/stores/ipg-leaves';
import { useImpIpgLoadMonfStore } from '@/stores/imp-ipg-load-monf';
import { useIpgUtPlStore } from '@/stores/ipg-utpl';
import { formatUtPlLookupLabel } from '@/utils/utpl-lookup-label';
import {
  buildCoverageAgShTree,
  coverageAgShRootKeys,
  type CoverageAgShTreeNode
} from '@/utils/coverage-agsh-tree';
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
  fetchMonfCostNet,
  fetchMonfLoadableStCosts,
  parseCustomStcFilter,
  removeIpgLdMStcPartMember,
  saveIpgLdMStcPartMembers,
  serializePartRef,
  updateIpgLdMStcPart,
  validateIpgLdMStcPartMembers,
  type IpgLdMStcPartDto,
  type IpgLdMStcPartMemberInput,
  type MonfCostNetDto,
  type MonfLoadableStcNodeDto
} from '@/api/ipg-ldm-stc-part-api';
import {
  createImpIpgLoadMonfAgg,
  createImpIpgLoadMonfSh,
  deleteImpIpgLoadMonfAgg,
  deleteImpIpgLoadMonfSh,
  fetchImpIpgLoadMonfAggRows,
  fetchImpIpgLoadMonfAggs,
  acceptImpIpgLoadMonfPassportLim,
  fetchImpIpgLoadMonfPassportBaskets,
  fetchImpIpgLoadMonfRowRevs,
  fetchImpIpgLoadMonfRows,
  fetchImpIpgLoadMonfShs,
  fetchMonfAggComposition,
  setImpIpgLoadMonfAggRowStc,
  updateImpIpgLoadMonfAgg,
  updateImpIpgLoadMonfSh,
  type ImpIpgLoadMonfAggDto,
  type ImpIpgLoadMonfAggRowDto,
  type ImpIpgLoadMonfRowDto,
  type ImpIpgLoadMonfRowRevDto,
  type ImpIpgLoadMonfShDto,
  type ImpIpgMonfAggCostReviewRowDto,
  type ImpIpgMonfCoverageAgentTotalsMonthDto,
  type ImpIpgMonfCoverageAgentTotalsRowDto,
  type ImpIpgMonfCoverageRowDto,
  type ImpIpgMonfPassportBasket2RowDto,
  type ImpIpgMonfPassportBasket4RowDto,
  type ImpIpgMonfPassportStagingRefDto,
  type MonfAggCompositionDto
} from '@/api/imp-ipg-load-monf-api';
import { getOrganizationsLookup } from '@/api/organizations-api';
import type { OrganizationLookupDto } from '@/types/files';

const store = useIpgLeavesStore();
const monfStore = useImpIpgLoadMonfStore();
const utPlStore = useIpgUtPlStore();
const $q = useQuasar();

const ldmOuterTab = ref<'file' | 'coverage' | 'settings'>('file');
const fileInnerTab = ref<'params' | 'parse' | 'cost' | 'passports' | 'run'>('params');
const paramsSubTab = ref<'aliases' | 'fsh' | 'note'>('aliases');
const parseSubTab = ref<'staging' | 'review'>('staging');
/** §6.11.6 / §6.11.9.3: подвкладки Покрытие — зерно | агент×схема | итоги агента. */
const coverageSubTab = ref<'grain' | 'agSh' | 'totals'>('grain');
/** Подвкладки «Итоги агента»: статьи года | месяцы «Всего». */
const coverageTotalsPane = ref<'articles' | 'months'>('articles');
/** Фильтр зерна: только без зачёта / дыры / δ. */
/** Приёмка по N_excel (ROOT staging); выкл. — весь N_A. */
const coverageExcelOnly = ref(true);
const coverageGrainProblemsOnly = ref(true);
/** Фильтр GrAgSh: только stub / дыры / δ. */
const coverageAgShProblemsOnly = ref(true);

/** Подсказка липкого тулбара по текущей фазе «Файл» (§6.6.9.14.2). */
const pipelinePhaseHint = computed(() => {
  switch (fileInnerTab.value) {
    case 'params':
      return 'Фаза «Параметры»: настройте Monf, затем «Разобрать».';
    case 'parse':
      return 'Фаза «Разбор»: «Разобрать» → таблицы Промежуточная / На проверку.';
    case 'cost':
      return 'Фаза «Статьи cost»: окна агрегации → фильтр → «Распознать cost», затем «Подготовить».';
    case 'passports':
      return 'Фаза «Сверка с ИП»: после «Подготовить» — сверить стройки с пунктами ИП и принять лимит.';
    case 'run':
      return 'Фаза «Ход»: полный журнал последнего шага; Проверить / Применить / Сравнить.';
    default:
      return '';
  }
});

/** Сырые корзины с бэка (§6.6.9.13.1); фильтры / rebind UI — §6.6.9.13.2. */
const passportBasket2All = ref<ImpIpgMonfPassportBasket2RowDto[]>([]);
const passportBasket4All = ref<ImpIpgMonfPassportBasket4RowDto[]>([]);
const passportBasketsLoading = ref(false);
const passportSelectedBasket2Key = ref<string | null>(null);
const passportSelectedBasket4Key = ref<string | null>(null);
const passportRebindOpen = ref(false);
const passportRebindStagingKey = ref<number | null>(null);
const passportAcceptLimLoading = ref(false);
const passportBasket2Count = computed(() => passportBasket2All.value.length);
const passportBasket4Count = computed(() => passportBasket4All.value.length);
const passportsTabLabel = computed(() => {
  const b2 = passportBasket2Count.value;
  const b4 = passportBasket4Count.value;
  if (b2 === 0 && b4 === 0) {
    return 'Сверка с ИП';
  }
  return `Сверка с ИП · ${b2} · ${b4}`;
});
const passportSchemeFilter = ref<'all' | 'ad' | 'id'>('all');
const passportSchemeFilterOptions = [
  { label: 'Все', value: 'all' },
  { label: 'АД', value: 'ad' },
  { label: 'ИД', value: 'id' }
];
const passportSearch = ref('');
const passportBasket2View = ref<'all' | 'unbound' | 'noIpg'>('all');
const passportBasket2ViewOptions = [
  { label: 'Все', value: 'all' },
  { label: 'Без привязки', value: 'unbound' },
  { label: 'Нет пункта в ИП', value: 'noIpg' }
];
const passportBasket4RoleFilter = ref<'all' | 'PENDING' | 'COST_FILTERED' | 'SKIP'>('all');
const passportBasket4RoleOptions = [
  { label: 'Все', value: 'all' },
  { label: 'PENDING', value: 'PENDING' },
  { label: 'COST_FILTERED', value: 'COST_FILTERED' },
  { label: 'SKIP', value: 'SKIP' }
];

/**
 * АД = Агентская, ИД = Инвестиционная (по имени ipgSh).
 */
function passportMatchesScheme(
  schemeKey: number | null | undefined,
  schemeName: string | null | undefined
): boolean {
  const filter = passportSchemeFilter.value;
  if (filter === 'all') {
    return true;
  }
  let nm = (schemeName ?? '').trim();
  if (!nm && schemeKey != null) {
    nm = store.schemes.find((s) => s.ipgsKey === schemeKey)?.ipgsNm ?? '';
  }
  if (!nm) {
    return false;
  }
  if (filter === 'ad') {
    return /агент/i.test(nm);
  }
  if (filter === 'id') {
    return /инвест/i.test(nm);
  }
  return true;
}

const passportBasket2Rows = computed(() => {
  const q = (passportSearch.value ?? '').trim().toLowerCase();
  const view = passportBasket2View.value;
  return passportBasket2All.value.filter((row) => {
    if (view === 'unbound' && (row.view !== 'A' || row.stagingRowKey != null)) {
      return false;
    }
    if (view === 'noIpg' && row.view !== 'B') {
      return false;
    }
    if (!passportMatchesScheme(row.schemeKey, row.schemeName)) {
      return false;
    }
    if (!q) {
      return true;
    }
    const hay =
      `${row.code ?? ''} ${row.ipgPnLabel ?? ''} ${row.stagingLabel ?? ''} ${row.schemeName ?? ''}`.toLowerCase();
    return hay.includes(q);
  });
});

const passportBasket4Rows = computed(() => {
  const q = (passportSearch.value ?? '').trim().toLowerCase();
  const role = passportBasket4RoleFilter.value;
  return passportBasket4All.value.filter((row) => {
    if (role !== 'all' && row.role !== role) {
      return false;
    }
    if (!passportMatchesScheme(row.schemeKey, row.schemeName)) {
      return false;
    }
    if (!q) {
      return true;
    }
    const hay =
      `${row.code ?? ''} ${row.name ?? ''} ${row.hint ?? ''} ${row.role ?? ''} ${row.schemeName ?? ''}`.toLowerCase();
    return hay.includes(q);
  });
});

const passportSelectedBasket2 = computed(() => {
  const key = passportSelectedBasket2Key.value;
  if (key == null) {
    return null;
  }
  return passportBasket2All.value.find((r) => r.rowKey === key) ?? null;
});

const passportCanRebind = computed(() => {
  const row = passportSelectedBasket2.value;
  return row != null && row.view === 'A' && row.candidatesCount > 0;
});

const passportCanAcceptLim = computed(() => {
  const row = passportSelectedBasket2.value;
  return (
    row != null &&
    row.view === 'A' &&
    row.ipgpKey != null &&
    row.stagingRowKey != null &&
    monfStore.selectedId != null
  );
});

const passportRebindOptions = computed(() => {
  const row = passportSelectedBasket2.value;
  if (row == null) {
    return [];
  }
  return row.candidates.map((c) => ({
    label: c.label,
    value: c.rowKey
  }));
});

const coverageColumns: FemsqTableColumn<ImpIpgMonfCoverageRowDto>[] = [
  {
    name: 'code',
    label: 'Код',
    field: 'code',
    align: 'left',
    style: 'width: 8rem',
    cellOverflow: 'ellipsis'
  },
  {
    name: 'agentName',
    label: 'Агент',
    field: 'agentName',
    align: 'left',
    style: 'width: 10rem',
    cellOverflow: 'ellipsis'
  },
  {
    name: 'schemeName',
    label: 'Схема',
    field: 'schemeName',
    align: 'left',
    style: 'width: 8rem',
    cellOverflow: 'ellipsis',
    format: (v: string | null | undefined) => v || '—'
  },
  {
    name: 'name',
    label: 'Наименование',
    field: 'name',
    align: 'left',
    style: 'width: 14rem',
    cellOverflow: 'wrap'
  },
  {
    name: 'smTtl',
    label: 'Сумма ИП',
    field: 'smTtl',
    align: 'right',
    style: 'width: 6.5rem',
    cellOverflow: 'ellipsis',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'utPlLim',
    label: 'План',
    field: 'utPlLim',
    align: 'right',
    style: 'width: 6.5rem',
    cellOverflow: 'ellipsis',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'sumLm212',
    label: 'Сумма месяцев',
    field: 'sumLm212',
    align: 'right',
    style: 'width: 6.5rem',
    cellOverflow: 'ellipsis',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'sumParts',
    label: 'Сумма статей',
    field: 'sumParts',
    align: 'right',
    style: 'width: 6.5rem',
    cellOverflow: 'ellipsis',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'diffSm',
    label: 'Разница ИП−план',
    field: 'diffSm',
    align: 'right',
    style: 'width: 6.5rem',
    cellOverflow: 'ellipsis',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'axisTOk',
    label: 'Год = месяцы',
    field: 'axisTOk',
    align: 'left',
    style: 'width: 7rem',
    cellOverflow: 'ellipsis',
    format: (v: boolean | null | undefined) => formatAxisFlag(v)
  },
  {
    name: 'axisCOk',
    label: 'Всего = статьи',
    field: 'axisCOk',
    align: 'left',
    style: 'width: 7rem',
    cellOverflow: 'ellipsis',
    format: (v: boolean | null | undefined) => formatAxisFlag(v)
  },
  {
    name: 'sitePass',
    label: 'Зачёт',
    field: 'sitePass',
    align: 'left',
    style: 'width: 4rem',
    cellOverflow: 'ellipsis',
    format: (v: boolean | null | undefined) => (v ? 'да' : 'нет')
  },
  {
    name: 'failClass',
    label: 'Причина',
    field: 'failClass',
    align: 'left',
    style: 'width: 9rem',
    cellOverflow: 'ellipsis',
    format: (v: string | null | undefined) => formatCoverageFailClass(v)
  },
  {
    name: 'inExcel',
    label: 'Excel',
    field: 'inExcel',
    align: 'left',
    style: 'width: 4rem',
    cellOverflow: 'ellipsis',
    format: (v: boolean | null | undefined) => (v ? 'да' : 'нет')
  },
  {
    name: 'status',
    label: 'Сумма',
    field: 'status',
    align: 'left',
    style: 'width: 7rem',
    cellOverflow: 'ellipsis',
    format: (v: string | null | undefined) => formatCoverageMoneyStatus(v)
  },
  {
    name: 'ipgpKey',
    label: 'Пункт ИП',
    field: 'ipgpKey',
    align: 'right',
    style: 'width: 5rem',
    cellOverflow: 'ellipsis',
    filterKind: 'number'
  }
];

const coverageTotalsProblems = computed(
  () => monfStore.coverageResult?.agentTotals?.problemLines ?? []
);

const coverageTotalsRows = computed(() => {
  const rows = monfStore.coverageResult?.agentTotals?.rows ?? [];
  return rows.map((row, idx) => ({
    ...row,
    rowKey: `${row.role}-${row.excelRow ?? 'x'}-${row.stcKey ?? 't'}-${idx}`
  }));
});

const coverageTotalsColumns: FemsqTableColumn<
  ImpIpgMonfCoverageAgentTotalsRowDto & { rowKey: string }
>[] = [
  { name: 'excelRow', label: 'Excel', field: 'excelRow', align: 'right', style: 'width: 4.5rem' },
  {
    name: 'name',
    label: 'Статья',
    field: 'name',
    align: 'left',
    style: 'width: 16rem',
    cellOverflow: 'wrap'
  },
  {
    name: 'fileYear',
    label: 'Файл год',
    field: 'fileYear',
    align: 'right',
    style: 'width: 8.5rem',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'fileMonthSum',
    label: 'Файл сумма месяцев',
    field: 'fileMonthSum',
    align: 'right',
    style: 'width: 8.5rem',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'utPlYear',
    label: 'План год',
    field: 'utPlYear',
    align: 'right',
    style: 'width: 8.5rem',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'ipgPnYear',
    label: 'Сумма ИП год',
    field: 'ipgPnYear',
    align: 'right',
    style: 'width: 8.5rem',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'diffFileUtPl',
    label: 'Разница файл−план',
    field: 'diffFileUtPl',
    align: 'right',
    style: 'width: 8rem',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'yearMonthsDelta',
    label: 'Разница год−месяцы',
    field: 'yearMonthsDelta',
    align: 'right',
    style: 'width: 8rem',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'klass',
    label: 'Сверка',
    field: 'klass',
    align: 'left',
    style: 'width: 8rem',
    format: (v: string | null | undefined) => formatMoneyKlass(v)
  }
];

const coverageTotalsMonthColumns: FemsqTableColumn<ImpIpgMonfCoverageAgentTotalsMonthDto>[] = [
  { name: 'month', label: 'Месяц', field: 'month', align: 'right', style: 'width: 5rem' },
  {
    name: 'file',
    label: 'Файл',
    field: 'file',
    align: 'right',
    style: 'width: 8.5rem',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'utPl',
    label: 'План',
    field: 'utPl',
    align: 'right',
    style: 'width: 8.5rem',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'diff',
    label: 'Разница файл−план',
    field: 'diff',
    align: 'right',
    style: 'width: 8rem',
    valueKind: 'mln',
    filterKind: 'mln',
    format: (v: number | null | undefined) => formatLimCell(v)
  },
  {
    name: 'klass',
    label: 'Сверка',
    field: 'klass',
    align: 'left',
    style: 'width: 8rem',
    format: (v: string | null | undefined) => formatMoneyKlass(v)
  }
];

function formatAxisFlag(v: boolean | null | undefined): string {
  if (v == null) {
    return '—';
  }
  return v ? 'да' : 'нет';
}

/** Класс δ итогов агента: внутренний код остаётся в GraphQL. */
function formatMoneyKlass(v: string | null | undefined): string {
  if (!v) {
    return '—';
  }
  if (v === 'OK') {
    return 'совпало';
  }
  if (v === 'Q') {
    return 'округление';
  }
  if (v === 'A') {
    return 'не сошлось';
  }
  if (v === 'S') {
    return 'нет разбивки';
  }
  return v;
}

/** PASSPORT = очередь сверки с ИП (Sm null); прочие классы — как в taxonomy. */
function formatCoverageFailClass(v: string | null | undefined): string {
  if (!v) {
    return '—';
  }
  if (v === 'PASSPORT' || v === 'SM_NULL') {
    return 'очередь сверки';
  }
  if (v === 'DELTA_OTHER') {
    return 'сумма не сошлась';
  }
  if (v === 'MISS_ALONE') {
    return 'нет плана';
  }
  if (v === 'MISS_SIBLING_PASS') {
    return 'другая схема уже в зачёте';
  }
  if (v === 'GIP') {
    return 'план больше суммы ИП';
  }
  return v;
}

function formatCoverageMoneyStatus(v: string | null | undefined): string {
  if (!v) {
    return '—';
  }
  if (v === 'OK') {
    return 'совпало';
  }
  if (v === 'DELTA') {
    return 'расхождение';
  }
  if (v === 'MISSING') {
    return 'нет плана';
  }
  return v;
}

const coverageVisibleRows = computed(() => {
  let rows = monfStore.coverageResult?.rows ?? [];
  if (coverageExcelOnly.value) {
    rows = rows.filter((r) => r.inExcel);
  }
  if (!coverageGrainProblemsOnly.value) {
    return rows;
  }
  return rows.filter(
    (r) => !r.sitePass || r.status === 'MISSING' || r.status === 'DELTA'
  );
});

/** Колонки дерева «Агент×схема»: nav = агент/схема, числа и млн — типизированный фильтр. */
const coverageAgShTreeColumns: FemsqTreeListColumn<CoverageAgShTreeNode>[] = [
  { name: 'label', label: 'Агент / схема', field: 'label', align: 'left', width: '220px' },
  {
    name: 'schemeName',
    label: 'Схема',
    field: 'schemeName',
    align: 'left',
    width: '120px',
    format: (v: unknown) => (typeof v === 'string' && v.trim() ? v : '')
  },
  {
    name: 'pointCount',
    label: 'Пунктов',
    field: 'pointCount',
    align: 'right',
    width: '96px',
    filterKind: 'number'
  },
  {
    name: 'coveredCount',
    label: 'Покрыто',
    field: 'coveredCount',
    align: 'right',
    width: '96px',
    filterKind: 'number'
  },
  {
    name: 'missingCount',
    label: 'Дыр',
    field: 'missingCount',
    align: 'right',
    width: '96px',
    filterKind: 'number'
  },
  {
    name: 'sitePassCount',
    label: 'Зачёт',
    field: 'sitePassCount',
    align: 'right',
    width: '96px',
    filterKind: 'number'
  },
  mlnTreeListColumn<CoverageAgShTreeNode>({
    name: 'sumSmTtl',
    label: 'Сумма ИП',
    field: 'sumSmTtl',
    width: '140px',
    format: (v: unknown) => formatLimCell(typeof v === 'number' ? v : null)
  }),
  mlnTreeListColumn<CoverageAgShTreeNode>({
    name: 'sumUtPlLim',
    label: 'Сумма плана',
    field: 'sumUtPlLim',
    width: '140px',
    format: (v: unknown) => formatLimCell(typeof v === 'number' ? v : null)
  }),
  mlnTreeListColumn<CoverageAgShTreeNode>({
    name: 'diffSm',
    label: 'Разница',
    field: 'diffSm',
    width: '140px',
    format: (v: unknown) => formatLimCell(typeof v === 'number' ? v : null)
  }),
  {
    name: 'stubScheme',
    label: 'Схема не определена',
    field: 'stubScheme',
    align: 'left',
    width: '96px',
    format: (v: unknown) => (v ? 'да' : '')
  },
  {
    name: 'stubAfterPlan',
    label: 'Схема 4 после плана',
    field: 'stubAfterPlan',
    align: 'left',
    width: '96px',
    format: (v: unknown) => (v ? 'да' : '')
  }
];

/** Раскрытые агенты дерева покрытия (по умолчанию все корни). */
const coverageAgShExpandedKeys = ref<FemsqTreeKey[]>([]);

const coverageAgShTree = computed((): CoverageAgShTreeNode[] =>
  buildCoverageAgShTree(monfStore.coverageResult?.agShRows, coverageAgShProblemsOnly.value)
);

watch(
  coverageAgShTree,
  (roots) => {
    coverageAgShExpandedKeys.value = coverageAgShRootKeys(roots);
  },
  { immediate: true }
);

/**
 * Lazy-загрузка покрытия §6.11 / §6.11.6.
 */
async function onCoverageRefresh(): Promise<void> {
  try {
    await monfStore.loadCoverage();
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : String(err)
    });
  }
}

const passportBasket2Columns: FemsqTableColumn<ImpIpgMonfPassportBasket2RowDto>[] = [
  { name: 'code', label: 'Код', field: 'code', align: 'left', style: 'width: 8rem' },
  {
    name: 'schemeName',
    label: 'Схема',
    field: 'schemeName',
    align: 'left',
    style: 'width: 7rem',
    format: (v: string | null) => v || '—'
  },
  { name: 'ipgPnLabel', label: 'Пункт ИП', field: 'ipgPnLabel', align: 'left' },
  {
    name: 'smTtl',
    label: 'Сумма ИП',
    field: 'smTtl',
    align: 'right',
    format: (v: number | null) => formatLimCell(v)
  },
  { name: 'stagingLabel', label: 'Привязка staging', field: 'stagingLabel', align: 'left' },
  {
    name: 'limExcel',
    label: 'План Excel',
    field: 'limExcel',
    align: 'right',
    format: (v: number | null) => formatLimCell(v)
  },
  {
    name: 'delta',
    label: 'Разница Excel−ИП',
    field: 'delta',
    align: 'right',
    format: (v: number | null) => formatLimCell(v)
  },
  {
    name: 'candidatesCount',
    label: 'Канд.',
    field: 'candidatesCount',
    align: 'right',
    style: 'width: 4rem'
  },
  { name: 'status', label: 'Статус', field: 'status', align: 'left', style: 'width: 8rem' }
];

const passportBasket4Columns: FemsqTableColumn<ImpIpgMonfPassportBasket4RowDto>[] = [
  {
    name: 'excelRow',
    label: 'Excel',
    field: 'excelRow',
    align: 'right',
    style: 'width: 5rem'
  },
  {
    name: 'schemeName',
    label: 'Схема',
    field: 'schemeName',
    align: 'left',
    style: 'width: 7rem',
    format: (v: string | null) => v || '—'
  },
  { name: 'role', label: 'Роль', field: 'role', align: 'left', style: 'width: 8rem' },
  { name: 'code', label: 'Код', field: 'code', align: 'left', style: 'width: 8rem' },
  { name: 'name', label: 'Имя', field: 'name', align: 'left' },
  {
    name: 'limYear',
    label: 'Lim',
    field: 'limYear',
    align: 'right',
    format: (v: number | null) => formatLimCell(v)
  },
  {
    name: 'stcKey',
    label: 'stc',
    field: 'stcKey',
    align: 'right',
    style: 'width: 4rem'
  },
  { name: 'hint', label: 'Подсказка', field: 'hint', align: 'left' }
];

/**
 * Статус очереди после локального rebind.
 */
function passportBindStatus(
  staging: ImpIpgMonfPassportStagingRefDto | null,
  smTtl: number | null
): { limExcel: number | null; delta: number | null; status: string } {
  if (staging == null) {
    return { limExcel: null, delta: null, status: 'нет привязки' };
  }
  const lim = staging.limYear;
  if (lim == null || smTtl == null) {
    return { limExcel: lim, delta: null, status: 'ок к accept' };
  }
  const delta = lim - smTtl;
  return {
    limExcel: lim,
    delta,
    status: Math.abs(delta) < 1e-12 ? 'ок к accept' : 'δ≠0'
  };
}

/**
 * Загрузить корзины 2/4 с бэка (§6.6.9.13.1).
 */
async function onRefreshPassports(): Promise<void> {
  const monfKey = monfStore.selectedId;
  if (monfKey == null) {
    passportBasket2All.value = [];
    passportBasket4All.value = [];
    passportSelectedBasket2Key.value = null;
    passportSelectedBasket4Key.value = null;
    return;
  }
  passportBasketsLoading.value = true;
  try {
    const data = await fetchImpIpgLoadMonfPassportBaskets(monfKey);
    passportBasket2All.value = data.basket2 ?? [];
    passportBasket4All.value = data.basket4 ?? [];
    if (
      passportSelectedBasket2Key.value != null &&
      !passportBasket2All.value.some((r) => r.rowKey === passportSelectedBasket2Key.value)
    ) {
      passportSelectedBasket2Key.value = null;
    }
    if (
      passportSelectedBasket4Key.value != null &&
      !passportBasket4All.value.some((r) => r.rowKey === passportSelectedBasket4Key.value)
    ) {
      passportSelectedBasket4Key.value = null;
    }
  } catch (error) {
    $q.notify({
      type: 'negative',
      message: error instanceof Error ? error.message : String(error)
    });
  } finally {
    passportBasketsLoading.value = false;
  }
}

/**
 * Перейти в фазу «Разбор» (навигация; при выборе — excel row в подсказке).
 */
function onOpenPassportsInParse(): void {
  fileInnerTab.value = 'parse';
  parseSubTab.value = 'staging';
  const b2 = passportSelectedBasket2.value;
  const b4 = passportBasket4All.value.find(
    (r) => r.rowKey === passportSelectedBasket4Key.value
  );
  const excel =
    b2?.stagingExcelRow ?? b4?.excelRow ?? null;
  if (excel != null) {
    $q.notify({
      type: 'info',
      message: `Разбор: ориентир Excel row ${excel}`
    });
  }
}

/**
 * Выделение строки корзины 2.
 */
function onPassportBasket2RowClick(
  _evt: Event,
  row: ImpIpgMonfPassportBasket2RowDto
): void {
  passportSelectedBasket2Key.value = row.rowKey;
  passportSelectedBasket4Key.value = null;
}

/**
 * Выделение строки корзины 4.
 */
function onPassportBasket4RowClick(
  _evt: Event,
  row: ImpIpgMonfPassportBasket4RowDto
): void {
  passportSelectedBasket4Key.value = row.rowKey;
  passportSelectedBasket2Key.value = null;
}

/**
 * CSS выделения строк корзин.
 */
function passportBasket2RowClass(row: ImpIpgMonfPassportBasket2RowDto): string {
  return row.rowKey === passportSelectedBasket2Key.value ? 'bg-blue-1' : '';
}

/**
 * CSS выделения строк корзины 4.
 */
function passportBasket4RowClass(row: ImpIpgMonfPassportBasket4RowDto): string {
  return row.rowKey === passportSelectedBasket4Key.value ? 'bg-blue-1' : '';
}

/**
 * Открыть диалог смены привязки.
 */
function openPassportRebind(): void {
  const row = passportSelectedBasket2.value;
  if (row == null || !passportCanRebind.value) {
    return;
  }
  passportRebindStagingKey.value = row.stagingRowKey;
  passportRebindOpen.value = true;
}

/**
 * Принять lim из ipgPn (SmTtl) + SE + stamp (§6.6.9.13.3).
 */
async function onAcceptPassportLim(): Promise<void> {
  const monfKey = monfStore.selectedId;
  const row = passportSelectedBasket2.value;
  if (
    monfKey == null ||
    row == null ||
    row.view !== 'A' ||
    row.ipgpKey == null ||
    row.stagingRowKey == null
  ) {
    return;
  }
  passportAcceptLimLoading.value = true;
  try {
    const result = await acceptImpIpgLoadMonfPassportLim(
      monfKey,
      row.ipgpKey,
      row.stagingRowKey
    );
    passportBasket2All.value = result.baskets?.basket2 ?? [];
    passportBasket4All.value = result.baskets?.basket4 ?? [];
    passportSelectedBasket2Key.value = null;
    await refreshStagingTables();
    $q.notify({
      type: result.blocked ? 'warning' : 'positive',
      message: result.message
    });
  } catch (error) {
    $q.notify({
      type: 'negative',
      message: error instanceof Error ? error.message : String(error)
    });
  } finally {
    passportAcceptLimLoading.value = false;
  }
}

/**
 * Применить локальный rebind (до accept 13.3).
 */
function applyPassportRebind(): void {
  const key = passportSelectedBasket2Key.value;
  if (key == null) {
    passportRebindOpen.value = false;
    return;
  }
  const idx = passportBasket2All.value.findIndex((r) => r.rowKey === key);
  if (idx < 0) {
    passportRebindOpen.value = false;
    return;
  }
  const row = passportBasket2All.value[idx];
  const candKey = passportRebindStagingKey.value;
  const staging =
    candKey == null
      ? null
      : (row.candidates.find((c) => c.rowKey === candKey) ?? null);
  const bind = passportBindStatus(staging, row.smTtl);
  const next: ImpIpgMonfPassportBasket2RowDto = {
    ...row,
    stagingRowKey: staging?.rowKey ?? null,
    stagingExcelRow: staging?.excelRow ?? null,
    stagingShKey: staging?.shKey ?? null,
    stagingLabel: staging?.label ?? null,
    limExcel: bind.limExcel,
    delta: bind.delta,
    status: bind.status
  };
  const copy = passportBasket2All.value.slice();
  copy[idx] = next;
  passportBasket2All.value = copy;
  passportRebindOpen.value = false;
  $q.notify({
    type: 'positive',
    message: staging
      ? `Привязка: ${staging.label} · ${bind.status}`
      : 'Привязка снята'
  });
}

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
  codeColumn: '',
  nameColumn: '',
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

const aggRows = ref<ImpIpgLoadMonfAggDto[]>([]);
/** Persist AggRow (обзор F5 / после recognize), §6.6.9.5f. */
const aggCostRows = ref<ImpIpgLoadMonfAggRowDto[]>([]);
const aggBusy = ref(false);
/** Внутренние вкладки AGG: окна vs обзор распознавания. */
const aggInnerTab = ref<'windows' | 'review'>('windows');
/** Выбранная строка обзора (панель детали). */
const selectedAggReviewKey = ref<string | null>(null);
const aggForm = reactive({
  editId: null as number | null,
  schemeKey: null as number | null,
  num: 1,
  startRow: 1,
  endRow: 1,
  note: ''
});

/** Строка обзора cost с ключом для FemsqTable + insight. */
type AggCostReviewViewRow = ImpIpgMonfAggCostReviewRowDto & {
  reviewKey: string;
  id?: number | null;
  stcSource?: string | null;
  stcAutoKey?: number | null;
  domainPath?: string | null;
  domainDepth?: number | null;
  missingParentKey?: number | null;
  missingParentName?: string | null;
  actionHint?: string | null;
};

/** Узел дерева выбора домена (модалки). */
type AggDomainPickerNode = {
  key: number;
  stcKey: number;
  label: string;
  names: string[];
  parentKey: number | null;
  leaf?: boolean;
  children?: AggDomainPickerNode[];
};

/**
 * Обзор из AggRow (БД) + синтетика WARN_FILTER из последнего recognize.
 */
const aggCostReviewRows = computed<AggCostReviewViewRow[]>(() => {
  const byAggKey = new Map(aggRows.value.map((w) => [w.id, w]));
  const out: AggCostReviewViewRow[] = aggCostRows.value.map((row) => {
    const window = byAggKey.get(row.aggKey);
    return {
      excelRow: row.excelRow,
      name: row.name,
      stcKey: row.stcKey,
      role: row.role ?? (row.stcKey != null ? 'COST' : null),
      nameStatus: row.nameStatus,
      gridStatus: row.gridStatus,
      aggNum: window?.num ?? null,
      schemeKey: window?.schemeKey ?? null,
      id: row.id,
      stcSource: row.stcSource ?? 'AUTO',
      stcAutoKey: row.stcAutoKey,
      domainPath: row.domainPath,
      domainDepth: row.domainDepth,
      missingParentKey: row.missingParentKey,
      missingParentName: row.missingParentName,
      actionHint: row.actionHint,
      // excelRow стабилен; id меняется после setAggRowStc (clear+insert).
      reviewKey: aggReviewKeyForExcel(row.excelRow)
    };
  });
  const holeKeys = new Set(
    out.filter((r) => r.gridStatus === 'HOLE' && r.stcKey != null).map((r) => r.stcKey as number)
  );
  const recognize = monfStore.aggCostRecognizeResult;
  if (recognize != null) {
    for (const row of recognize.rows) {
      if (row.nameStatus !== 'WARN_FILTER') {
        continue;
      }
      if (row.stcKey != null && holeKeys.has(row.stcKey)) {
        continue;
      }
      out.push({
        ...row,
        id: null,
        stcSource: 'AUTO',
        gridStatus: row.gridStatus === 'MISSING' ? 'HOLE' : row.gridStatus,
        reviewKey: `w-${row.stcKey ?? 'x'}-${row.nameStatus}`
      });
    }
  }
  return out;
});

const selectedAggReviewRow = computed(() => {
  const key = selectedAggReviewKey.value;
  if (key == null) {
    return null;
  }
  return aggCostReviewRows.value.find((r) => r.reviewKey === key) ?? null;
});

/**
 * Стабильный ключ строки обзора (не зависит от PK после clear+insert).
 */
function aggReviewKeyForExcel(excelRow: number): string {
  return `ex-${excelRow}`;
}

/**
 * Выделить строку обзора.
 */
function selectAggReviewRow(row: AggCostReviewViewRow): void {
  selectedAggReviewKey.value = row.reviewKey;
}

/**
 * Выделить строку по excelRow и прокрутить к ней (после модалки / F5).
 */
async function focusAggReviewByExcelRow(excelRow: number | null | undefined): Promise<void> {
  if (excelRow == null) {
    selectedAggReviewKey.value = null;
    return;
  }
  const found = aggCostReviewRows.value.find((r) => r.excelRow === excelRow);
  selectedAggReviewKey.value = found?.reviewKey ?? aggReviewKeyForExcel(excelRow);
  await nextTick();
  const el = document.querySelector(
    `[data-test="investment-programs-monf-agg-review-excel-${excelRow}"]`
  );
  if (el instanceof HTMLElement) {
    el.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
  }
}

/**
 * Клик по строке обзора AGG.
 */
function onAggReviewRowClick(_evt: Event, row: AggCostReviewViewRow): void {
  selectAggReviewRow(row);
}

/**
 * Подсветка выбранной строки обзора (QTable row-class + ячейки).
 */
function isAggReviewRowSelected(row: AggCostReviewViewRow): boolean {
  return selectedAggReviewKey.value === row.reviewKey;
}

/**
 * Класс строки обзора для QTable.
 */
function aggReviewRowClass(row: AggCostReviewViewRow): string {
  return isAggReviewRowSelected(row)
    ? 'bg-blue-1 investment-programs-monf-agg__review-row--selected'
    : '';
}

/** Сводка chips: из AggRow (F5) или последнего recognize. */
const aggCostSummary = computed(() => {
  const rows = aggCostRows.value;
  if (rows.length > 0) {
    const costRows = rows.filter((r) => r.excelRow >= 0 && r.role !== 'TOTAL');
    return {
      inAggCount: costRows.length,
      stampedCount: costRows.filter((r) => r.stcKey != null).length,
      manualCount: costRows.filter((r) => r.stcSource === 'MANUAL').length,
      skippedFilter: costRows.filter((r) => r.nameStatus === 'FILTERED').length,
      ambiguousCount: costRows.filter((r) => r.nameStatus === 'AMBIGUOUS').length
    };
  }
  const result = monfStore.aggCostRecognizeResult;
  if (result == null) {
    return null;
  }
  return {
    inAggCount: result.inAggCount,
    stampedCount: result.stampedCount,
    manualCount: 0,
    skippedFilter: result.skippedFilter,
    ambiguousCount: result.ambiguousCount
  };
});

const aggDomainPickerOpen = ref(false);
const aggDomainPickerBusy = ref(false);
const aggDomainPickerLoading = ref(false);
const aggDomainPickerFilter = ref('');
const aggDomainPickerRowId = ref<number | null>(null);
const aggDomainPickerExcelRow = ref<number | null>(null);
const aggDomainPickerFileName = ref('');
const aggDomainPickerCurrentStc = ref<number | null>(null);
const aggDomainPickerAutoStc = ref<number | null>(null);
const aggDomainPickerSelectedKey = ref<FemsqTreeKey | null>(null);
/** Развёрнутые узлы — путь к текущему/выбранному stc. */
const aggDomainPickerExpandedKeys = ref<FemsqTreeKey[]>([]);
const aggDomainPickerFlat = ref<MonfLoadableStcNodeDto[]>([]);

/** Узкая data-колонка stc справа (lib min=96px перебиваем CSS). */
const AGG_DOMAIN_STC_COL_PX = 56;

/**
 * Дерево модалки: nav = Пункт (без ellipsis в lib), data = stc узкая справа;
 * имена — списком под деревом (алфавит). Без H-scroll.
 */
const aggDomainPickerColumns: FemsqTreeListColumn<AggDomainPickerNode>[] = [
  { name: 'label', label: 'Пункт', field: 'label', align: 'left' },
  {
    name: 'stcKey',
    label: 'stc',
    field: 'stcKey',
    align: 'right',
    width: `${AGG_DOMAIN_STC_COL_PX}px`
  }
];

/**
 * Дерево домена с фильтром по имени / ключу.
 */
const aggDomainPickerTree = computed(() => {
  const q = aggDomainPickerFilter.value.trim().toLowerCase();
  const flat = aggDomainPickerFlat.value;
  if (!q) {
    return buildAggDomainPickerTree(flat);
  }
  const matched = new Set<number>();
  for (const n of flat) {
    const hay = [
      String(n.stcKey),
      n.name ?? '',
      ...(n.names ?? [])
    ]
      .join(' ')
      .toLowerCase();
    if (hay.includes(q)) {
      matched.add(n.stcKey);
      let p = n.parentKey ?? null;
      const guard = new Set<number>();
      while (p != null && guard.add(p)) {
        matched.add(p);
        const parent = flat.find((x) => x.stcKey === p);
        p = parent?.parentKey ?? null;
      }
    }
  }
  return buildAggDomainPickerTree(flat.filter((n) => matched.has(n.stcKey)));
});

const aggDomainPickerSelectedNode = computed(() => {
  const key = aggDomainPickerSelectedKey.value;
  if (key == null) {
    return null;
  }
  return findAggDomainPickerNode(aggDomainPickerTree.value, key);
});

/** Имена выбранного узла по алфавиту (ru, без учёта регистра). */
const aggDomainPickerSelectedNames = computed(() => {
  const names = aggDomainPickerSelectedNode.value?.names ?? [];
  return sortAggDomainNames(names);
});

/**
 * Сортировка имён узла для отображения в модалке.
 */
function sortAggDomainNames(names: readonly string[]): string[] {
  return [...names].sort((a, b) =>
    a.localeCompare(b, 'ru', { sensitivity: 'base', numeric: true })
  );
}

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
const costNet = ref<MonfCostNetDto | null>(null);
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

interface PartDraftNode {
  load: boolean;
  role: string | null;
}

interface PartFilterTreeNode {
  key: number;
  stcKey: number;
  label: string;
  loadLabel: string;
  roleLabel: string;
  parentLabel: string;
  parentKey: number | null;
  children?: PartFilterTreeNode[];
  leaf?: boolean;
}

const partDraft = reactive<Record<number, PartDraftNode>>({});
const costNetLabel = computed(() => {
  const net = costNet.value;
  if (net == null) {
    return '';
  }
  return `${net.stnName} (${net.stnKey})`;
});
const partTreeSelectedKey = ref<number | null>(null);
const partTreeExpandedKeys = ref<number[]>([212]);
const partFilterErrors = ref<string[]>([]);
const aggComposition = ref<MonfAggCompositionDto | null>(null);
const aggCompositionError = ref('');
const aggCompositionKeys = computed(() => new Set(aggComposition.value?.stcKeys ?? []));
const partRoleOptions = [
  { label: 'слагаемое', value: 'SUM' },
  { label: 'кроме того', value: 'INCLUSIVE' }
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
  const base = [{ label: 'Все статьи, без сверки суммы', value: 'ALL' }];
  const named = stcParts.value.map((p) => ({
    label: `${p.name}${p.checkEnabled ? ' · сверка' : ' · без ролей'}`,
    value: `PART:${p.id}`
  }));
  const raw = monfStore.selected?.stcFilter;
  if (raw === 'TRIPLET') {
    return [...base, { label: 'Тройка 195+172+187 (устар.)', value: 'TRIPLET' }, ...named];
  }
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
  if (raw.startsWith('PART:')) {
    return raw;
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

const monfStcFilterStatus = computed(() => {
  const raw = monfStore.selected?.stcFilter;
  if (raw == null || raw === '' || raw === 'ALL') {
    return 'сверка суммы выключена';
  }
  if (raw === 'TRIPLET') {
    return 'сверка: 212 = 195+172+187';
  }
  if (raw.startsWith('PART:')) {
    const id = Number(raw.slice('PART:'.length));
    const part = stcParts.value.find((p) => p.id === id);
    if (part?.checkEnabled) {
      return formatFilterCheckStatus(part);
    }
    return 'сверка суммы выключена (фильтр без ролей)';
  }
  if (raw.startsWith('CUSTOM:')) {
    return 'сверка суммы выключена (плоский список без ролей)';
  }
  return 'сверка суммы выключена';
});

const partFilterTreeColumns: FemsqTreeListColumn<PartFilterTreeNode>[] = [
  { name: 'label', label: 'Статья', field: 'label', align: 'left' },
  { name: 'loadLabel', label: 'В фильтре', field: 'loadLabel', align: 'left' },
  { name: 'roleLabel', label: 'Роль', field: 'roleLabel', align: 'left' },
  { name: 'parentLabel', label: 'Предок фильтра', field: 'parentLabel', align: 'right' }
];

const partFilterTree = computed(() => buildPartFilterTree());

const partColumns: FemsqTableColumn<IpgLdMStcPartDto>[] = [
  { name: 'name', label: 'Фильтр', field: 'name', align: 'left' },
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
      message: err instanceof Error ? err.message : 'Ошибка загрузки фильтров'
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

/**
 * Боевая cost-net для подписи редактора фильтра.
 */
/**
 * Состав агрегации текущего файла — дерево фильтра только из этих статей.
 */
async function refreshAggComposition(): Promise<void> {
  const id = monfStore.selectedId;
  if (id == null) {
    aggComposition.value = null;
    aggCompositionError.value = 'Выберите файл и задайте окна агрегации.';
    return;
  }
  try {
    aggComposition.value = await fetchMonfAggComposition(id);
    aggCompositionError.value = '';
  } catch (err) {
    aggComposition.value = null;
    aggCompositionError.value = err instanceof Error ? err.message : 'Ошибка состава агрегации';
  }
}

async function refreshCostNet(): Promise<void> {
  try {
    costNet.value = await fetchMonfCostNet();
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка загрузки сетки затрат'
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
  if (
    monfStore.compareResult?.agentTotals &&
    monfStore.compareResult.agentTotals.verdict !== 'MATCHED'
  ) {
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
      `Итог: сверка лимит файла ${cmp.excelOkCount}/${cmp.rowCount}` +
      (cmp.partCount > 0 ? `, статьи фильтра ${cmp.partOkCount}/${cmp.partCount}` : '') +
      (cmp.monthAxisChecked > 0
        ? `, месяцы статей ${cmp.monthAxisOkCount}/${cmp.monthAxisChecked}`
        : '') +
      (cmp.agentTotals?.verdictLabel
        ? `, ${cmp.agentTotals.verdictLabel}`
        : '')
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

/**
 * Занятые schemeKey AGG-окон текущего Monf (кроме редактируемого).
 * Ключ {@code 'null'} = блок «в целом по агенту».
 */
const occupiedAggSchemeKeys = computed(() => {
  const out = new Set<string>();
  for (const row of aggRows.value) {
    if (aggForm.editId != null && row.id === aggForm.editId) {
      continue;
    }
    out.add(row.schemeKey == null ? 'null' : String(row.schemeKey));
  }
  return out;
});

/** Опции схемы AGG: свободные + текущая при правке; пусто = «в целом». */
const aggSchemeOptions = computed(() => {
  const occupied = occupiedAggSchemeKeys.value;
  const current =
    aggForm.editId != null
      ? aggForm.schemeKey == null
        ? 'null'
        : String(aggForm.schemeKey)
      : null;
  return schemeOptions.value.filter((opt) => {
    const key = String(opt.value);
    return !occupied.has(key) || key === current;
  });
});

/** Можно ли оставить/выбрать «в целом по агенту» (scheme = null). */
const canPickAggAgentWide = computed(() => {
  const occupied = occupiedAggSchemeKeys.value;
  if (!occupied.has('null')) {
    return true;
  }
  return aggForm.editId != null && aggForm.schemeKey == null;
});

const canSaveAgg = computed(() => {
  if (monfStore.selectedId == null) {
    return false;
  }
  if (!(aggForm.startRow > 0 && aggForm.endRow >= aggForm.startRow)) {
    return false;
  }
  const key = aggForm.schemeKey == null ? 'null' : String(aggForm.schemeKey);
  if (occupiedAggSchemeKeys.value.has(key)) {
    return false;
  }
  if (aggForm.schemeKey == null && !canPickAggAgentWide.value) {
    return false;
  }
  return true;
});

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
  {
    name: 'role',
    label: 'Роль',
    field: 'role',
    align: 'left',
    style: 'width: 6rem',
    format: (v: string | null) => stagingRoleLabel(v)
  },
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
  { name: 'startRow', label: 'Начало', field: 'startRow', align: 'right' },
  { name: 'endRow', label: 'Конец', field: 'endRow', align: 'right' },
  { name: 'note', label: 'Заметка', field: 'note', align: 'left' },
  actionsColumn<ImpIpgLoadMonfShDto>()
];

const aggColumns: FemsqTableColumn<ImpIpgLoadMonfAggDto>[] = [
  { name: 'id', label: 'id', field: 'id', align: 'right' },
  { name: 'scheme', label: 'Схема', field: 'schemeKey', align: 'left' },
  { name: 'num', label: '№', field: 'num', align: 'right' },
  { name: 'startRow', label: 'Начало', field: 'startRow', align: 'right' },
  { name: 'endRow', label: 'Конец', field: 'endRow', align: 'right' },
  { name: 'note', label: 'Заметка', field: 'note', align: 'left' },
  actionsColumn<ImpIpgLoadMonfAggDto>()
];

const aggCostReviewColumns: FemsqTableColumn<AggCostReviewViewRow>[] = [
  { name: 'excelRow', label: 'Excel', field: 'excelRow', align: 'right' },
  { name: 'name', label: 'Имя файла', field: 'name', align: 'left' },
  { name: 'stcKey', label: 'stcKey', field: 'stcKey', align: 'right' },
  { name: 'stcSource', label: 'Источник', field: 'stcSource', align: 'left' },
  { name: 'nameStatus', label: 'Имя→домен', field: 'nameStatus', align: 'left' },
  { name: 'gridStatus', label: 'Сетка', field: 'gridStatus', align: 'left' },
  { name: 'domainDepth', label: 'Глуб.', field: 'domainDepth', align: 'right' },
  { name: 'aggNum', label: 'AGG №', field: 'aggNum', align: 'right' },
  { name: 'scheme', label: 'Схема', field: 'schemeKey', align: 'left' },
  {
    name: 'role',
    label: 'Роль',
    field: 'role',
    align: 'left',
    format: (v: string | null) => stagingRoleLabel(v)
  }
];

/**
 * Подпись статуса имени → домен.
 */
function aggNameStatusLabel(status: string): string {
  switch (status) {
    case 'OK':
      return '✅ опознано';
    case 'NONE':
      return '❌ нет в пуле';
    case 'AMBIGUOUS':
      return '⚠ неоднозначно';
    case 'FILTERED':
      return '⊘ вне фильтра';
    case 'WARN_FILTER':
      return '⚠ фильтр без AGG';
    default:
      return status;
  }
}

/**
 * Подпись статуса сетки B1s (русификация таксономии).
 */
function aggGridStatusLabel(status: string): string {
  switch (status) {
    case 'MATCH':
    case 'OK':
      return '✓ путь соответствует';
    case 'SHALLOWER':
      return '↑ ближе (нет родителя в AGG)';
    case 'DEEPER':
      return '↓ дальше по ветви';
    case 'SIDE':
      return '↔ вне ветви опознанных';
    case 'HOLE':
    case 'MISSING':
      return '○ нет в файле (дыра)';
    case 'DUP':
      return '⧉ дубль stcKey';
    case 'PENDING':
      return '· сетка не считалась (имя)';
    default:
      return status;
  }
}

/**
 * Подпись роли staging (PENDING/ROOT/COST/…).
 */
function stagingRoleLabel(role: string | null | undefined): string {
  if (role == null || role === '') {
    return '—';
  }
  switch (role) {
    case 'PENDING':
      return 'ожидает';
    case 'ROOT':
      return 'стройка';
    case 'COST':
      return 'cost';
    case 'TOTAL':
      return 'всего';
    case 'DETAIL':
      return 'детализация';
    case 'SKIP':
      return 'пропуск';
    default:
      return role;
  }
}

function schemeLabel(schemeKey: number): string {
  const hit = store.schemes.find((s) => s.ipgsKey === schemeKey);
  return hit ? `${hit.ipgsKey} · ${hit.ipgsNm}` : String(schemeKey);
}

/** Подпись схемы AGG: пусто = общий блок. */
function aggSchemeLabel(schemeKey: number | null | undefined): string {
  if (schemeKey == null) {
    return '— общий';
  }
  return schemeLabel(schemeKey);
}

function syncMonfForm(): void {
  const row = monfStore.selected;
  if (row == null) {
    monfForm.name = '';
    monfForm.filePath = '';
    monfForm.sheet = '';
    monfForm.limColumn = '';
    monfForm.branchColumn = '';
    monfForm.codeColumn = '';
    monfForm.nameColumn = '';
    monfForm.quarter = true;
    monfForm.sumFirst = null;
    monfForm.utPlKey = null;
    monfForm.note = '';
    monfAliases.value = [];
    shRows.value = [];
    aggRows.value = [];
    aggCostRows.value = [];
    stagingRows.value = [];
    reviewRows.value = [];
    return;
  }
  monfForm.name = row.name ?? '';
  monfForm.filePath = row.filePath ?? '';
  monfForm.sheet = row.sheet ?? '';
  monfForm.limColumn = row.limColumn ?? '';
  monfForm.branchColumn = row.branchColumn ?? '';
  monfForm.codeColumn = row.codeColumn ?? '';
  monfForm.nameColumn = row.nameColumn ?? '';
  monfForm.quarter = row.quarter !== false;
  monfForm.sumFirst = row.sumFirst ?? null;
  monfForm.utPlKey = row.utPlKey ?? null;
  monfForm.note = row.note ?? '';
  void refreshAliases();
  void refreshSh();
  void refreshAgg();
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

async function refreshAgg(): Promise<void> {
  if (monfStore.selectedId == null) {
    aggRows.value = [];
    aggCostRows.value = [];
    return;
  }
  aggBusy.value = true;
  try {
    const monfKey = monfStore.selectedId;
    const [windows, costRows] = await Promise.all([
      fetchImpIpgLoadMonfAggs(monfKey),
      fetchImpIpgLoadMonfAggRows({ monfKey })
    ]);
    aggRows.value = windows;
    aggCostRows.value = costRows;
    if (costRows.length > 0 && aggInnerTab.value === 'windows') {
      // F5 с уже распознанным cost — сразу показать обзор.
      // Не форсируем tab, если оператор на «Окнах».
    }
  } catch (err) {
    aggRows.value = [];
    aggCostRows.value = [];
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка загрузки AGG / AggRow'
    });
  } finally {
    aggBusy.value = false;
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
  void refreshStcParts();
  void refreshStcNodes();
  void refreshCostNet();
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
    fileInnerTab.value = 'params';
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
      codeColumn: monfForm.codeColumn || null,
      nameColumn: monfForm.nameColumn || null,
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
    stcFilter = Number.isFinite(id) && id > 0 ? serializePartRef(id) : 'ALL';
  }
  try {
    await monfStore.setStcFilter(stcFilter);
    $q.notify({ type: 'positive', message: `Фильтр статей: ${stcFilter}` });
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка фильтра PART' });
  }
}

/**
 * Создать / сохранить шапку фильтра PART (без состава).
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
      $q.notify({ type: 'positive', message: 'Шапка фильтра сохранена' });
      selectedPartId.value = partForm.editId;
    } else {
      const created = await createIpgLdMStcPart(input);
      $q.notify({ type: 'positive', message: `Фильтр «${created.name}» создан` });
      selectedPartId.value = created.id;
    }
    resetPartForm();
    await refreshStcParts();
    memberStcOptions.value = buildMemberStcOptions();
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка сохранения фильтра'
    });
  } finally {
    partBusy.value = false;
  }
}

/**
 * Редактировать шапку фильтра в форме.
 */
function onEditPart(row: IpgLdMStcPartDto): void {
  partForm.editId = row.id;
  partForm.name = row.name;
  partForm.note = row.note ?? '';
  selectedPartId.value = row.id;
}

/**
 * Добавить stcKey в выбранный фильтр.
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
 * Убрать stcKey из выбранного фильтра.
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
 * Удалить фильтр PART.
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
    $q.notify({ type: 'positive', message: 'Фильтр удалён' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка удаления фильтра'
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

/**
 * Сброс формы AGG (создание; по умолчанию общий блок).
 */
function resetAggForm(): void {
  aggForm.editId = null;
  aggForm.schemeKey = null;
  aggForm.num = (aggRows.value.reduce((m, r) => Math.max(m, r.num), 0) || 0) + 1;
  aggForm.startRow = 1;
  aggForm.endRow = 1;
  aggForm.note = '';
}

/**
 * Заполнить форму для правки AGG.
 */
function onEditAgg(row: ImpIpgLoadMonfAggDto): void {
  aggForm.editId = row.id;
  aggForm.schemeKey = row.schemeKey ?? null;
  aggForm.num = row.num;
  aggForm.startRow = row.startRow;
  aggForm.endRow = row.endRow;
  aggForm.note = row.note ?? '';
}

/**
 * Создать или обновить AGG-окно.
 */
async function onSaveAgg(): Promise<void> {
  if (monfStore.selectedId == null || !canSaveAgg.value) {
    return;
  }
  aggBusy.value = true;
  try {
    const input = {
      schemeKey: aggForm.schemeKey,
      num: aggForm.num,
      startRow: aggForm.startRow,
      endRow: aggForm.endRow,
      note: aggForm.note || null
    };
    if (aggForm.editId != null) {
      await updateImpIpgLoadMonfAgg(aggForm.editId, input);
      $q.notify({ type: 'positive', message: 'AGG-окно сохранено' });
    } else {
      await createImpIpgLoadMonfAgg({
        monfKey: monfStore.selectedId,
        ...input
      });
      $q.notify({ type: 'positive', message: 'AGG-окно добавлено' });
    }
    resetAggForm();
    await refreshAgg();
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка сохранения AGG'
    });
  } finally {
    aggBusy.value = false;
  }
}

async function onDeleteAgg(id: number): Promise<void> {
  aggBusy.value = true;
  try {
    await deleteImpIpgLoadMonfAgg(id);
    if (aggForm.editId === id) {
      resetAggForm();
    }
    await refreshAgg();
    $q.notify({ type: 'positive', message: 'AGG-окно удалено' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка удаления AGG'
    });
  } finally {
    aggBusy.value = false;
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
    codeColumn: monfForm.codeColumn || null,
    nameColumn: monfForm.nameColumn || null,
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
          ` · фаза «Разбор» · Промежуточная / На проверку`
      });
      fileInnerTab.value = 'parse';
      parseSubTab.value = 'staging';
    }
  } catch {
    $q.notify({ type: 'negative', message: monfStore.error || 'Ошибка разбора Monf' });
  }
}

/**
 * UX C: итеративное распознавание cost ∈ AGG (B0+B1).
 */
async function onRecognizeAggCost(): Promise<void> {
  if (monfStore.selectedId == null) {
    return;
  }
  try {
    const result = await monfStore.recognizeAggCost();
    await Promise.all([refreshAgg(), refreshStagingTables()]);
    aggInnerTab.value = 'review';
    if (result) {
      $q.notify({
        type:
          result.stampedCount === 0 || result.ambiguousCount > 0 || result.problems.length > 0
            ? 'warning'
            : 'positive',
        message: `Cost: штамп ${result.stampedCount}/${result.inAggCount} в AGG · неоднозн. ${result.ambiguousCount}`
      });
    }
  } catch {
    $q.notify({
      type: 'negative',
      message: monfStore.error || 'Ошибка распознавания cost'
    });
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
  const dataRows = aggCostRows.value.filter((r) => r.excelRow >= 0);
  const stamped = dataRows.filter((r) => r.stcKey != null).length;
  const manual = dataRows.filter((r) => r.stcSource === 'MANUAL').length;
  const unresolved = dataRows.filter(
    (r) => r.nameStatus === 'NONE' || r.nameStatus === 'AMBIGUOUS'
  ).length;
  const softGrid = dataRows.filter(
    (r) =>
      r.gridStatus === 'SHALLOWER' ||
      r.gridStatus === 'DEEPER' ||
      r.gridStatus === 'DUP' ||
      r.gridStatus === 'SIDE'
  ).length;
  if (dataRows.length > 0) {
    const ok = await new Promise<boolean>((resolve) => {
      $q.dialog({
        title: 'Подготовить — принять сопоставление?',
        message:
          `Текущий обзор AggRow будет входом ProgPrep (ответственность оператора).\n` +
          `Штамп ${stamped}/${dataRows.length}, ручных ${manual}` +
          (unresolved > 0 ? `, нераспознанных ${unresolved}` : '') +
          (softGrid > 0 ? `, сетка≠MATCH ${softGrid}` : '') +
          `.\nПродолжить?`,
        cancel: { flat: true, label: 'Отмена', noCaps: true },
        ok: { unelevated: true, label: 'Подготовить', color: 'primary', noCaps: true },
        persistent: true
      })
        .onOk(() => resolve(true))
        .onCancel(() => resolve(false))
        .onDismiss(() => resolve(false));
    });
    if (!ok) {
      return;
    }
  } else {
    const lastRecognize = monfStore.aggCostRecognizeResult;
    if (
      lastRecognize != null &&
      lastRecognize.inAggCount > 0 &&
      lastRecognize.stampedCount === 0
    ) {
      $q.notify({
        type: 'warning',
        message:
          'Последнее «Распознать cost» дало 0 штампов — подготовка продолжится с soft WARN'
      });
    }
  }
  try {
    await saveMonfForm();
    const result = await monfStore.progPrep();
    syncMonfForm();
    await refreshStagingTables();
    await onRefreshPassports();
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

/**
 * Открыть модалку выбора пункта домена для строки обзора.
 */
async function openAggDomainPicker(row: AggCostReviewViewRow): Promise<void> {
  if (row.id == null || row.excelRow == null || row.excelRow < 0) {
    return;
  }
  aggDomainPickerRowId.value = row.id;
  aggDomainPickerExcelRow.value = row.excelRow;
  aggDomainPickerFileName.value = row.name ?? '';
  aggDomainPickerCurrentStc.value = row.stcKey ?? null;
  aggDomainPickerAutoStc.value = row.stcAutoKey ?? null;
  aggDomainPickerSelectedKey.value = row.stcKey ?? null;
  aggDomainPickerFilter.value = '';
  aggDomainPickerExpandedKeys.value = [];
  aggDomainPickerOpen.value = true;
  aggDomainPickerLoading.value = true;
  try {
    aggDomainPickerFlat.value = await fetchMonfLoadableStCosts();
    aggDomainPickerExpandedKeys.value = buildAggDomainExpandPath(
      aggDomainPickerFlat.value,
      row.stcKey ?? null
    );
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Не удалось загрузить дерево затрат'
    });
    aggDomainPickerOpen.value = false;
  } finally {
    aggDomainPickerLoading.value = false;
  }
}

/**
 * Применить выбранный узел домена.
 */
async function onConfirmAggDomainPick(): Promise<void> {
  const id = aggDomainPickerRowId.value;
  const node = aggDomainPickerSelectedNode.value;
  if (id == null || node == null) {
    return;
  }
  const excelRow = aggDomainPickerExcelRow.value;
  aggDomainPickerBusy.value = true;
  try {
    await setImpIpgLoadMonfAggRowStc({ id, stcKey: node.stcKey, resetToAuto: false });
    await refreshAgg();
    aggDomainPickerOpen.value = false;
    await focusAggReviewByExcelRow(excelRow);
    $q.notify({ type: 'positive', message: `Строка → stc ${node.stcKey} (ручной)` });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка выбора домена'
    });
  } finally {
    aggDomainPickerBusy.value = false;
  }
}

/**
 * Сброс к авто из модалки.
 */
async function onConfirmAggDomainReset(): Promise<void> {
  const id = aggDomainPickerRowId.value;
  if (id == null) {
    return;
  }
  await applyAggRowResetToAuto(id, aggDomainPickerExcelRow.value);
  aggDomainPickerOpen.value = false;
}

/**
 * Сброс к авто из панели детали.
 */
async function onResetAggRowToAuto(row: AggCostReviewViewRow): Promise<void> {
  if (row.id == null) {
    return;
  }
  await applyAggRowResetToAuto(row.id, row.excelRow);
}

/**
 * Сброс AggRow к авто-штампу по имени.
 */
async function applyAggRowResetToAuto(
  id: number,
  excelRow: number | null | undefined
): Promise<void> {
  aggDomainPickerBusy.value = true;
  try {
    await setImpIpgLoadMonfAggRowStc({ id, resetToAuto: true });
    await refreshAgg();
    await focusAggReviewByExcelRow(excelRow);
    $q.notify({ type: 'positive', message: 'Сброшено к авто-распознаванию' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка сброса'
    });
  } finally {
    aggDomainPickerBusy.value = false;
  }
}

/**
 * Ключи предков (и сам узел) для авто-раскрытия пути в модалке.
 */
function buildAggDomainExpandPath(
  flat: MonfLoadableStcNodeDto[],
  stcKey: number | null
): FemsqTreeKey[] {
  if (stcKey == null) {
    const roots = flat.filter((n) => n.parentKey == null).map((n) => n.stcKey);
    return roots.length > 0 ? roots : [];
  }
  const byKey = new Map(flat.map((n) => [n.stcKey, n]));
  const path: FemsqTreeKey[] = [];
  let cur: number | null = stcKey;
  const guard = new Set<number>();
  while (cur != null && guard.add(cur)) {
    path.push(cur);
    cur = byKey.get(cur)?.parentKey ?? null;
  }
  return path.reverse();
}

function roleLabelRu(role: string | null | undefined): string {
  if (role === 'SUM') {
    return 'слагаемое';
  }
  if (role === 'INCLUSIVE') {
    return 'кроме того';
  }
  return 'нет';
}

function ensurePartDraft(stcKey: number): PartDraftNode {
  if (partDraft[stcKey] == null) {
    partDraft[stcKey] = { load: false, role: null };
  }
  return partDraft[stcKey];
}

function syncPartDraftFromSelected(): void {
  for (const key of Object.keys(partDraft)) {
    delete partDraft[Number(key)];
  }
  partFilterErrors.value = [];
  const part = selectedPart.value;
  if (part == null) {
    return;
  }
  const members = part.members ?? [];
  if (members.length > 0) {
    for (const m of members) {
      partDraft[m.stcKey] = {
        load: true,
        role: m.role ?? null
      };
    }
    return;
  }
  for (const stc of part.stcKeys ?? []) {
    partDraft[stc] = { load: true, role: null };
  }
}

watch(selectedPartId, () => {
  syncPartDraftFromSelected();
});

watch(stcParts, () => {
  syncPartDraftFromSelected();
});

watch(
  () => [ldmOuterTab.value, monfStore.selectedId] as const,
  ([tab]) => {
    if (tab === 'settings') {
      void refreshAggComposition();
    }
  }
);

function setPartDraftLoad(stcKey: number, load: boolean): void {
  if (stcKey !== 212 && load && !aggCompositionKeys.value.has(stcKey)) {
    return;
  }
  const node = ensurePartDraft(stcKey);
  node.load = load;
  if (!load) {
    node.role = null;
  }
}

function setPartDraftRole(stcKey: number, role: string | null): void {
  const node = ensurePartDraft(stcKey);
  node.role = role;
  if (role) {
    node.load = true;
  }
}

/**
 * Родители cost-net по плоскому списку узлов (DAG: несколько родителей).
 */
function costNetParents(): Map<number, Set<number>> {
  const parents = new Map<number, Set<number>>();
  for (const n of stcNodes.value) {
    if (n.parentKey == null) {
      continue;
    }
    const set = parents.get(n.stcKey) ?? new Set<number>();
    set.add(n.parentKey);
    parents.set(n.stcKey, set);
  }
  return parents;
}

/**
 * Ближайшие предки фильтра; пустое множество — узел вне «Всего».
 */
function nearestFilterAncestors(
  node: number,
  filter: Set<number>,
  parents: Map<number, Set<number>>,
  memo: Map<number, Set<number>>,
  walking: Set<number>
): Set<number> {
  const cached = memo.get(node);
  if (cached != null) {
    return cached;
  }
  if (walking.has(node)) {
    return new Set<number>();
  }
  walking.add(node);
  const found = new Set<number>();
  for (const parent of parents.get(node) ?? []) {
    if (filter.has(parent)) {
      found.add(parent);
    } else {
      for (const a of nearestFilterAncestors(parent, filter, parents, memo, walking)) {
        found.add(a);
      }
    }
  }
  walking.delete(node);
  memo.set(node, found);
  return found;
}

/**
 * Снимает предка, если в наборе уже есть более близкий потомок этого предка.
 */
function closestFilterAncestors(
  nearest: Set<number>,
  parents: Map<number, Set<number>>
): Set<number> {
  if (nearest.size <= 1) {
    return nearest;
  }
  const keep = new Set<number>();
  for (const candidate of nearest) {
    let dominated = false;
    for (const other of nearest) {
      if (candidate !== other && isCostAncestor(candidate, other, parents)) {
        dominated = true;
        break;
      }
    }
    if (!dominated) {
      keep.add(candidate);
    }
  }
  return keep;
}

function isCostAncestor(
  ancestor: number,
  node: number,
  parents: Map<number, Set<number>>,
  seen: Set<number> = new Set()
): boolean {
  if (ancestor === node || seen.has(node)) {
    return false;
  }
  seen.add(node);
  const ps = parents.get(node);
  if (ps == null) {
    return false;
  }
  if (ps.has(ancestor)) {
    return true;
  }
  for (const parent of ps) {
    if (isCostAncestor(ancestor, parent, parents, seen)) {
      return true;
    }
  }
  return false;
}

function filterDraftKeys(): Set<number> {
  const keys = new Set<number>([212]);
  for (const [raw, node] of Object.entries(partDraft)) {
    if (node.load) {
      keys.add(Number(raw));
    }
  }
  return keys;
}

/**
 * Вычисленный предок статьи в текущем черновике фильтра.
 */
function collapsedAncestor(stcKey: number): number | null {
  if (stcKey === 212 || partDraft[stcKey]?.load !== true) {
    return null;
  }
  const parents = costNetParents();
  const nearest = closestFilterAncestors(
    nearestFilterAncestors(stcKey, filterDraftKeys(), parents, new Map(), new Set()),
    parents
  );
  if (nearest.size !== 1) {
    return null;
  }
  return [...nearest][0] ?? null;
}

function partDraftAncestorLabel(stcKey: number | null): string {
  if (stcKey == null || stcKey === 212) {
    return '—';
  }
  const parent = collapsedAncestor(stcKey);
  return parent == null ? '—' : String(parent);
}

/**
 * Статус сверки на Параметрах: закрытые узлы фильтра.
 */
function formatFilterCheckStatus(part: IpgLdMStcPartDto): string {
  const byParent = new Map<number, number[]>();
  for (const m of part.members ?? []) {
    if (m.role !== 'SUM') {
      continue;
    }
    const parent = m.parentStc ?? 212;
    const list = byParent.get(parent) ?? [];
    list.push(m.stcKey);
    byParent.set(parent, list);
  }
  const chunks = [...byParent.entries()]
    .sort((a, b) => a[0] - b[0])
    .map(([parent, keys]) => `${parent} = ${keys.sort((x, y) => x - y).join('+')}`);
  return chunks.length > 0 ? `сверка: ${chunks.join(' · ')}` : 'сверка суммы включена';
}

function draftMembers(): IpgLdMStcPartMemberInput[] {
  const out: IpgLdMStcPartMemberInput[] = [];
  for (const [raw, node] of Object.entries(partDraft)) {
    const stcKey = Number(raw);
    if (!node.load || stcKey === 212) {
      continue;
    }
    out.push({
      stcKey,
      role: node.role,
      parentStc: null
    });
  }
  return out;
}

async function onSavePartFilter(): Promise<void> {
  if (selectedPartId.value == null) {
    return;
  }
  partBusy.value = true;
  partFilterErrors.value = [];
  try {
    const members = draftMembers();
    const extra = members
      .map((m) => m.stcKey)
      .filter((k) => !aggCompositionKeys.value.has(k));
    if (extra.length > 0) {
      partFilterErrors.value = [
        `Фильтр шире агрегации файла: ключи ${extra.join(', ')}. Распознание не проводится`
      ];
      $q.notify({ type: 'negative', message: 'Фильтр шире агрегации файла' });
      return;
    }
    const check = await validateIpgLdMStcPartMembers(members);
    if (!check.ok) {
      partFilterErrors.value = check.errors ?? [];
      $q.notify({ type: 'negative', message: 'Фильтр не сохранён: ошибка сетки' });
      return;
    }
    await saveIpgLdMStcPartMembers(selectedPartId.value, false, members);
    await refreshStcParts();
    $q.notify({ type: 'positive', message: 'Фильтр сложения сохранён' });
  } catch (err) {
    $q.notify({
      type: 'negative',
      message: err instanceof Error ? err.message : 'Ошибка сохранения фильтра'
    });
  } finally {
    partBusy.value = false;
  }
}

function underTotalKeys(): Set<number> {
  const children = new Map<number, number[]>();
  for (const n of stcNodes.value) {
    if (n.parentKey == null) {
      continue;
    }
    const list = children.get(n.parentKey) ?? [];
    list.push(n.stcKey);
    children.set(n.parentKey, list);
  }
  const out = new Set<number>();
  const walk = (key: number): void => {
    if (out.has(key)) {
      return;
    }
    out.add(key);
    for (const c of children.get(key) ?? []) {
      walk(c);
    }
  };
  walk(212);
  return out;
}

/**
 * Состав агрегации + путь до 212. Без состава дерево пустое, кроме корня.
 */
function aggFilterVisibleKeys(): Set<number> {
  const visible = new Set<number>([212]);
  const parentOf = new Map<number, number | null>();
  for (const n of stcNodes.value) {
    parentOf.set(n.stcKey, n.parentKey ?? null);
  }
  for (const key of aggCompositionKeys.value) {
    let cur: number | null = key;
    const seen = new Set<number>();
    while (cur != null && !seen.has(cur)) {
      seen.add(cur);
      visible.add(cur);
      if (cur === 212) {
        break;
      }
      cur = parentOf.get(cur) ?? null;
    }
  }
  return visible;
}

function buildPartFilterTree(): PartFilterTreeNode[] {
  const under = underTotalKeys();
  const allow = aggFilterVisibleKeys();
  const byKey = new Map<number, PartFilterTreeNode>();
  const src = stcNodes.value.filter(
    (n) => (under.has(n.stcKey) || n.stcKey === 212) && allow.has(n.stcKey)
  );
  const nodes = src.length > 0 ? src : stcNodes.value.filter((n) => allow.has(n.stcKey));
  for (const n of nodes) {
    const draft = partDraft[n.stcKey];
    const name = n.name?.trim() || `stc ${n.stcKey}`;
    byKey.set(n.stcKey, {
      key: n.stcKey,
      stcKey: n.stcKey,
      label: `${n.stcKey} · ${name}`,
      loadLabel: n.stcKey === 212 ? 'корень' : draft?.load ? 'да' : 'нет',
      roleLabel: n.stcKey === 212 ? 'корень' : roleLabelRu(draft?.role),
      parentLabel: n.stcKey === 212 ? '—' : partDraftAncestorLabel(n.stcKey),
      parentKey: n.parentKey ?? null,
      children: []
    });
  }
  if (!byKey.has(212)) {
    byKey.set(212, {
      key: 212,
      stcKey: 212,
      label: '212 · Всего',
      loadLabel: 'корень',
      roleLabel: 'корень',
      parentLabel: '—',
      parentKey: null,
      children: []
    });
  }
  const parentOf = new Map<number, number | null>();
  for (const n of stcNodes.value) {
    parentOf.set(n.stcKey, n.parentKey ?? null);
  }
  const roots: PartFilterTreeNode[] = [];
  for (const node of byKey.values()) {
    let p = node.parentKey;
    const seen = new Set<number>();
    while (p != null && !byKey.has(p) && !seen.has(p)) {
      seen.add(p);
      p = parentOf.get(p) ?? null;
    }
    const parent = p != null ? byKey.get(p) : null;
    if (parent != null && node.stcKey !== 212) {
      parent.children = parent.children ?? [];
      parent.children.push(node);
    } else if (node.stcKey === 212) {
      roots.push(node);
    } else {
      const root = byKey.get(212);
      if (root != null) {
        root.children = root.children ?? [];
        root.children.push(node);
      }
    }
  }
  const markLeaf = (node: PartFilterTreeNode): void => {
    if (!node.children || node.children.length === 0) {
      node.leaf = true;
      delete node.children;
      return;
    }
    node.leaf = false;
    for (const c of node.children) {
      markLeaf(c);
    }
  };
  for (const r of roots) {
    markLeaf(r);
  }
  return roots;
}

/**
 * Плоский monfLoadable → дерево для FemsqTreeList.
 */
function buildAggDomainPickerTree(flat: MonfLoadableStcNodeDto[]): AggDomainPickerNode[] {
  const byKey = new Map<number, AggDomainPickerNode>();
  for (const n of flat) {
    const names = sortAggDomainNames((n.names ?? []).filter((s) => s && s.trim()));
    const primary = n.name?.trim() || names[0] || `stc ${n.stcKey}`;
    byKey.set(n.stcKey, {
      key: n.stcKey,
      stcKey: n.stcKey,
      label: primary,
      names: names.length > 0 ? names : [primary],
      parentKey: n.parentKey ?? null,
      children: []
    });
  }
  const roots: AggDomainPickerNode[] = [];
  for (const node of byKey.values()) {
    const parent = node.parentKey != null ? byKey.get(node.parentKey) : null;
    if (parent != null) {
      parent.children = parent.children ?? [];
      parent.children.push(node);
    } else {
      roots.push(node);
    }
  }
  const markLeaf = (node: AggDomainPickerNode): void => {
    if (!node.children || node.children.length === 0) {
      node.leaf = true;
      delete node.children;
      return;
    }
    node.leaf = false;
    for (const c of node.children) {
      markLeaf(c);
    }
  };
  for (const r of roots) {
    markLeaf(r);
  }
  return roots;
}

/**
 * Поиск узла в дереве выбора домена.
 */
function findAggDomainPickerNode(
  nodes: AggDomainPickerNode[],
  key: FemsqTreeKey
): AggDomainPickerNode | null {
  for (const n of nodes) {
    if (n.key === key) {
      return n;
    }
    if (n.children?.length) {
      const found = findAggDomainPickerNode(n.children, key);
      if (found != null) {
        return found;
      }
    }
  }
  return null;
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
  void refreshCostNet();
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
.investment-programs-monf-pipeline {
  border-bottom: 1px solid rgba(127, 127, 127, 0.25);
  padding-bottom: 6px;
  margin-bottom: 2px;
}

/* §6.11.9.3.3: список отказов не сжимает таблицы итогов. */
.investment-programs-monf-coverage-totals-problems {
  flex: 0 0 auto;
  max-height: 8.5rem;
  overflow: auto;
}

/* Сверка с ИП §6.6.9.14.3: ~60% очередь / ~40% аудит. */
.investment-programs-monf-passports-basket2 {
  flex: 3 1 0;
  min-height: 0;
  border-bottom: 1px solid rgba(127, 127, 127, 0.2);
}

.investment-programs-monf-passports-basket4 {
  flex: 2 1 0;
  min-height: 0;
}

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

/* AGG cost: обзор на отдельной внутренней вкладке (§6.6.9.5a UX). */
.investment-programs-monf-agg__review-empty {
  border: 1px dashed rgba(127, 127, 127, 0.35);
  border-radius: 4px;
  padding: 12px;
  min-height: 8rem;
}

:deep(.investment-programs-monf-agg__review-row--selected) {
  outline: 1px solid rgba(25, 118, 210, 0.45);
}

.investment-programs-monf-agg-domain-names__list {
  list-style: none;
  padding: 0;
  margin: 0;
  max-height: 8.5rem;
  overflow: auto;
}

.investment-programs-monf-agg-domain-names__item {
  padding: 0.15rem 0;
  line-height: 1.35;
  word-break: break-word;
  border-bottom: 1px solid rgba(127, 127, 127, 0.18);
}

.investment-programs-monf-agg-domain-names__item:last-child {
  border-bottom: none;
}

/*
 * Пункт = nav (растягивается); stc = узкая data справа.
 * Lib data min=96px → перебиваем, иначе H-scroll.
 */
.investment-programs-monf-agg-domain-card :deep(.femsq-tree-list) {
  --fequlib-tree-list-data-min-width: 56px;
}

.investment-programs-monf-agg-domain-card :deep(.femsq-tree-list__scroll) {
  overflow-x: hidden;
}

.investment-programs-monf-agg-domain-card :deep(.femsq-tree-list__line) {
  width: 100%;
  min-width: 0 !important;
}

.investment-programs-monf-agg-domain-card :deep(.femsq-tree-list__nav) {
  flex: 1 1 auto !important;
  width: auto !important;
  max-width: none;
  min-width: 0;
}

.investment-programs-monf-agg-domain-card :deep(.femsq-tree-list__nav-label) {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.investment-programs-monf-agg-domain-card :deep(.femsq-tree-list__resize--zone) {
  display: none;
}

.investment-programs-monf-agg-domain-card :deep(.femsq-tree-list__data) {
  flex: 0 0 56px !important;
  width: 56px !important;
  min-width: 56px !important;
  max-width: 56px;
  grid-template-columns: 56px !important;
}

.investment-programs-monf-agg-domain-card :deep(.femsq-tree-list__data .femsq-tree-list__cell) {
  width: 56px !important;
  min-width: 0 !important;
  max-width: 56px;
  padding-inline: 2px 4px;
  box-sizing: border-box;
  font-variant-numeric: tabular-nums;
}

.investment-programs-monf-agg-domain-card :deep(.femsq-tree-list__data .femsq-tree-list__resize) {
  display: none;
}
</style>
