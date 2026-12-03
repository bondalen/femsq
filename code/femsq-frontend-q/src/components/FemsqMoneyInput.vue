<template>
  <QInput
    :model-value="text"
    :dense="dense"
    :outlined="outlined"
    :label="label"
    :disable="disable"
    :loading="loading"
    :clearable="clearable"
    :hint="hint"
    :error="error"
    :error-message="errorMessage"
    input-class="text-right"
    class="femsq-money-input"
    v-bind="$attrs"
    @focus="onFocus"
    @blur="onBlur"
    @update:model-value="onEdit"
  />
</template>

<script setup lang="ts">
/**
 * Денежное поле: отображение по канону R-MONEY-AGG (₽ / млн), ввод с разбором пробелов/запятой.
 * В фокусе — черновик; вне фокуса — formatRub / formatMln. Выравнивание вправо.
 */
import { computed, ref, watch } from 'vue';
import { QInput } from 'quasar';
import { formatMln, formatMoney, parseMoneyInput, type MoneyUnit } from 'fequlib';

const props = withDefaults(
  defineProps<{
    modelValue: number | null | undefined;
    /** `mln` — маска млн (8 знаков); `rub` — единицы (2 знака). */
    unit?: MoneyUnit;
    label?: string;
    dense?: boolean;
    outlined?: boolean;
    disable?: boolean;
    loading?: boolean;
    clearable?: boolean;
    hint?: string;
    error?: boolean;
    errorMessage?: string;
  }>(),
  {
    unit: 'rub',
    dense: true,
    outlined: true,
    disable: false,
    loading: false,
    clearable: false
  }
);

const emit = defineEmits<{
  'update:modelValue': [value: number | null];
}>();

const focused = ref(false);
const draft = ref('');

/**
 * Форматирует значение по unit.
 *
 * @param value число или null
 */
function formatValue(value: number | null | undefined): string {
  if (value == null || Number.isNaN(value as number)) {
    return '';
  }
  return props.unit === 'mln' ? formatMln(value) : formatMoney(value);
}

const text = computed(() => (focused.value ? draft.value : formatValue(props.modelValue)));

watch(
  () => props.modelValue,
  (v) => {
    if (!focused.value) {
      draft.value = formatValue(v);
    }
  }
);

/**
 * Вход в редактирование: показываем черновик без обязательной маски.
 */
function onFocus(): void {
  focused.value = true;
  draft.value =
    props.modelValue == null || Number.isNaN(props.modelValue as number)
      ? ''
      : String(props.modelValue).replace('.', ',');
}

/**
 * Выход: разбор ввода → emit числа → снова маска.
 */
function onBlur(): void {
  focused.value = false;
  const parsed = parseMoneyInput(draft.value);
  emit('update:modelValue', parsed);
  draft.value = formatValue(parsed);
}

/**
 * Правка черновика в фокусе.
 *
 * @param raw ввод QInput
 */
function onEdit(raw: string | number | null): void {
  draft.value = raw == null ? '' : String(raw);
}
</script>
