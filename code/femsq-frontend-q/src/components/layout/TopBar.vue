<template>
  <QToolbar class="q-px-md femsq-top-bar" data-test="top-bar">
    <div class="femsq-brand" data-test="top-bar-brand">
      FEMSQ<span v-if="appVersion" class="femsq-brand-version">: {{ appVersion }}</span>
    </div>

    <QSpace />

    <nav v-if="!isXs" class="femsq-nav" aria-label="Основная навигация">
      <button
        type="button"
        class="femsq-nav-item"
        :class="{ 'femsq-nav-item--active': activeView === 'organizations' }"
        :disabled="!organizationsEnabled"
        data-test="nav-organizations"
        @click="handleNavigate('organizations')"
      >
        Организации
      </button>
      <QBtn
        flat
        dense
        no-caps
        class="femsq-nav-item femsq-nav-item--btn"
        :class="{
          'femsq-nav-item--active':
            activeView === 'construction-sites' || activeView === 'construction-sites-by-code'
        }"
        :disable="!constructionSitesEnabled"
        label="Стройки"
        icon-right="expand_more"
        data-test="nav-construction-sites"
      >
        <QMenu anchor="bottom right" self="top right">
          <QList dense style="min-width: 160px" role="menu">
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'construction-sites'"
              data-test="nav-construction-sites-list"
              @click="handleNavigate('construction-sites')"
            >
              <QItemSection>Стройки (cst)</QItemSection>
            </QItem>
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'construction-sites-by-code'"
              data-test="nav-construction-sites-by-code"
              @click="handleNavigate('construction-sites-by-code')"
            >
              <QItemSection>САК (cstAgPn)</QItemSection>
            </QItem>
          </QList>
        </QMenu>
      </QBtn>
      <button
        type="button"
        class="femsq-nav-item"
        :class="{ 'femsq-nav-item--active': activeView === 'contracts' }"
        :disabled="!contractsEnabled"
        data-test="nav-contracts"
        @click="handleNavigate('contracts')"
      >
        Договоры
      </button>
      <button
        type="button"
        class="femsq-nav-item"
        :class="{ 'femsq-nav-item--active': activeView === 'reports' }"
        :disabled="!reportsEnabled"
        data-test="nav-reports"
        @click="handleNavigate('reports')"
      >
        Отчёты
      </button>
      <QBtn
        flat
        dense
        no-caps
        class="femsq-nav-item femsq-nav-item--btn"
        :class="{
          'femsq-nav-item--active':
            activeView === 'investment-chains' ||
            activeView === 'investment-structure' ||
            activeView === 'cost-structure' ||
            activeView === 'investment-programs'
        }"
        :disable="!investmentChainsEnabled"
        label="Инвестиции"
        icon-right="expand_more"
        data-test="nav-investments"
      >
        <QMenu anchor="bottom right" self="top right">
          <QList dense style="min-width: 200px" role="menu">
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'investment-structure'"
              data-test="nav-investment-structure"
              @click="handleNavigate('investment-structure')"
            >
              <QItemSection>Структура ИПГ</QItemSection>
            </QItem>
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'cost-structure'"
              data-test="nav-cost-structure"
              @click="handleNavigate('cost-structure')"
            >
              <QItemSection>Структура затрат</QItemSection>
            </QItem>
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'investment-programs'"
              data-test="nav-investment-programs"
              @click="handleNavigate('investment-programs')"
            >
              <QItemSection>Инвестпрограммы</QItemSection>
            </QItem>
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'investment-chains'"
              data-test="nav-investment-chains"
              @click="handleNavigate('investment-chains')"
            >
              <QItemSection>Цепочки</QItemSection>
            </QItem>
          </QList>
        </QMenu>
      </QBtn>
      <QBtn
        flat
        dense
        no-caps
        class="femsq-nav-item femsq-nav-item--btn"
        :class="{
          'femsq-nav-item--active': activeView === 'audits' || activeView === 'ra-periods'
        }"
        label="Ревизии"
        icon-right="expand_more"
        data-test="nav-audits"
      >
        <QMenu anchor="bottom right" self="top right">
          <QList dense style="min-width: 200px" role="menu">
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'audits'"
              data-test="nav-audits-list"
              @click="handleNavigate('audits')"
            >
              <QItemSection>Ход ревизий</QItemSection>
            </QItem>
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'ra-periods'"
              data-test="nav-ra-periods"
              @click="handleNavigate('ra-periods')"
            >
              <QItemSection>Периоды RA</QItemSection>
            </QItem>
          </QList>
        </QMenu>
      </QBtn>

      <QBtn
        flat
        dense
        no-caps
        class="femsq-nav-item femsq-nav-item--btn"
        :class="{
          'femsq-nav-item--active':
            activeView === 'sudz-portfolio' ||
            activeView === 'sudz-debts' ||
            activeView === 'sudz-dbt-canon' ||
            activeView === 'sudz-dbt-upl' ||
            activeView === 'sudz-pmt-upl' ||
            activeView === 'sudz-brief-report'
        }"
        :disable="!sudzEnabled"
        label="СУДЗ"
        icon-right="expand_more"
        data-test="nav-sudz"
      >
        <QMenu anchor="bottom right" self="top right">
          <QList dense style="min-width: 200px" role="menu">
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'sudz-portfolio'"
              data-test="nav-sudz-portfolio"
              @click="handleNavigate('sudz-portfolio')"
            >
              <QItemSection>Портфель года</QItemSection>
            </QItem>
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'sudz-debts'"
              data-test="nav-sudz-debts"
              @click="handleNavigate('sudz-debts')"
            >
              <QItemSection>Долги / мероприятия</QItemSection>
            </QItem>
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'sudz-dbt-canon'"
              data-test="nav-sudz-dbt-canon"
              @click="handleNavigate('sudz-dbt-canon')"
            >
              <QItemSection>Долг (канон)</QItemSection>
            </QItem>
            <QItem clickable disable>
              <QItemSection>Исходящие документы</QItemSection>
            </QItem>
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'sudz-brief-report'"
              data-test="nav-sudz-brief-report"
              @click="handleNavigate('sudz-brief-report')"
            >
              <QItemSection>Краткий отчёт</QItemSection>
            </QItem>
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'sudz-dbt-upl'"
              data-test="nav-sudz-dbt-upl"
              @click="handleNavigate('sudz-dbt-upl')"
            >
              <QItemSection>Загрузка свода</QItemSection>
            </QItem>
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'sudz-pmt-upl'"
              data-test="nav-sudz-pmt-upl"
              @click="handleNavigate('sudz-pmt-upl')"
            >
              <QItemSection>Загрузка платежей</QItemSection>
            </QItem>
          </QList>
        </QMenu>
      </QBtn>

      <QBtn
        flat
        dense
        no-caps
        class="femsq-nav-item femsq-nav-item--btn"
        :class="{ 'femsq-nav-item--active': activeView === 'test-grid' }"
        label="Сервис"
        icon-right="expand_more"
        data-test="nav-service"
      >
        <QMenu anchor="bottom right" self="top right">
          <QList dense style="min-width: 160px" role="menu">
            <QItem
              clickable
              v-close-popup
              :active="activeView === 'test-grid'"
              data-test="nav-test-grid"
              @click="handleNavigate('test-grid')"
            >
              <QItemSection>Test Grid</QItemSection>
            </QItem>
          </QList>
        </QMenu>
      </QBtn>
    </nav>

    <QBtn
      v-else
      flat
      dense
      icon="menu"
      class="femsq-chrome-icon-btn"
      aria-label="Меню"
      aria-haspopup="menu"
      :aria-expanded="menu"
      data-test="top-bar-menu"
    >
      <QMenu v-model="menu" anchor="bottom right" self="top right">
        <QList dense style="min-width: 200px" role="menu">
          <QItem
            clickable
            v-close-popup
            :disable="!organizationsEnabled"
            @click="handleNavigate('organizations')"
          >
            <QItemSection>Организации</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!constructionSitesEnabled"
            @click="handleNavigate('construction-sites')"
          >
            <QItemSection>Стройки (cst)</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!constructionSitesEnabled"
            @click="handleNavigate('construction-sites-by-code')"
          >
            <QItemSection>САК (cstAgPn)</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!contractsEnabled"
            @click="handleNavigate('contracts')"
          >
            <QItemSection>Договоры</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!reportsEnabled"
            @click="handleNavigate('reports')"
          >
            <QItemSection>Отчёты</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!investmentChainsEnabled"
            data-test="nav-mobile-investment-structure"
            @click="handleNavigate('investment-structure')"
          >
            <QItemSection>Инвестиции · Структура ИПГ</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!investmentChainsEnabled"
            data-test="nav-mobile-cost-structure"
            @click="handleNavigate('cost-structure')"
          >
            <QItemSection>Инвестиции · Структура затрат</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!investmentChainsEnabled"
            data-test="nav-mobile-investment-programs"
            @click="handleNavigate('investment-programs')"
          >
            <QItemSection>Инвестиции · Инвестпрограммы</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!investmentChainsEnabled"
            data-test="nav-mobile-investment-chains"
            @click="handleNavigate('investment-chains')"
          >
            <QItemSection>Инвестиции · Цепочки</QItemSection>
          </QItem>
          <QItem clickable v-close-popup data-test="nav-mobile-audits" @click="handleNavigate('audits')">
            <QItemSection>Ревизии · Ход</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            data-test="nav-mobile-ra-periods"
            @click="handleNavigate('ra-periods')"
          >
            <QItemSection>Ревизии · Периоды RA</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!sudzEnabled"
            @click="handleNavigate('sudz-portfolio')"
          >
            <QItemSection>СУДЗ · Портфель года</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!sudzEnabled"
            @click="handleNavigate('sudz-debts')"
          >
            <QItemSection>СУДЗ · Долги / мероприятия</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!sudzEnabled"
            data-test="nav-sudz-brief-report-xs"
            @click="handleNavigate('sudz-brief-report')"
          >
            <QItemSection>СУДЗ · Краткий отчёт</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!sudzEnabled"
            @click="handleNavigate('sudz-dbt-upl')"
          >
            <QItemSection>СУДЗ · Загрузка свода</QItemSection>
          </QItem>
          <QItem
            clickable
            v-close-popup
            :disable="!sudzEnabled"
            data-test="nav-sudz-pmt-upl-xs"
            @click="handleNavigate('sudz-pmt-upl')"
          >
            <QItemSection>СУДЗ · Загрузка платежей</QItemSection>
          </QItem>
          <QItem clickable v-close-popup @click="handleNavigate('test-grid')">
            <QItemSection>Сервис · Test Grid</QItemSection>
          </QItem>
        </QList>
      </QMenu>
    </QBtn>
  </QToolbar>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue';
import { useQuasar, QToolbar, QBtn, QSpace, QMenu, QList, QItem, QItemSection } from 'quasar';

import { getAppVersion } from '@/api/app-api';
import type { ActiveView } from '@/stores/connection';

interface Props {
  activeView: ActiveView;
  organizationsEnabled: boolean;
  constructionSitesEnabled: boolean;
  investmentChainsEnabled: boolean;
  reportsEnabled: boolean;
  sudzEnabled: boolean;
  contractsEnabled: boolean;
}

defineProps<Props>();
const emit = defineEmits<{
  (event: 'navigate', view: ActiveView): void;
}>();

const $q = useQuasar();
const menu = ref(false);
/** Версия backend-сборки (из /api/v1/app/version). */
const appVersion = ref('');

const isXs = computed(() => $q.screen.xs);

onMounted(async () => {
  try {
    appVersion.value = await getAppVersion();
  } catch {
    // Версия необязательна для работы UI; при недоступном backend остаётся только «FEMSQ».
  }
});

watch(isXs, (xs) => {
  if (!xs) {
    menu.value = false;
  }
});

/**
 * Переключает активный доменный экран.
 */
function handleNavigate(view: ActiveView): void {
  emit('navigate', view);
}
</script>

<style scoped>
.femsq-top-bar {
  min-height: 40px;
  padding-block: 4px;
}

.femsq-brand {
  font-size: var(--femsq-chrome-font-size);
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--femsq-text);
  user-select: none;
  white-space: nowrap;
}

.femsq-brand-version {
  font-weight: 400;
  color: var(--femsq-text-muted);
}

.femsq-nav {
  display: flex;
  align-items: center;
  gap: 2px;
}

.femsq-nav-item {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: var(--femsq-nav-item-height);
  padding: 0 10px;
  border: none;
  border-radius: var(--femsq-control-radius);
  background: transparent;
  color: var(--femsq-text-muted);
  font: inherit;
  font-size: var(--femsq-chrome-font-size);
  line-height: 1;
  cursor: pointer;
  white-space: nowrap;
}

.femsq-nav-item:hover:not(:disabled) {
  background: var(--femsq-item-hover-bg);
  color: var(--femsq-text);
}

.femsq-nav-item--active {
  background: var(--femsq-item-active-bg);
  color: var(--femsq-primary);
  box-shadow: inset 0 -2px 0 var(--femsq-primary);
}

.femsq-nav-item:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.femsq-nav-item__chevron {
  opacity: 0.7;
}

.femsq-nav-item--btn {
  min-height: var(--femsq-nav-item-height);
  padding: 0 10px;
  font-size: var(--femsq-chrome-font-size);
  color: var(--femsq-text-muted);
  border-radius: var(--femsq-control-radius);
}

.femsq-nav-item--btn :deep(.q-icon) {
  font-size: 16px;
}

.femsq-chrome-icon-btn {
  color: var(--femsq-text-muted) !important;
  border-radius: var(--femsq-control-radius) !important;
}
</style>
