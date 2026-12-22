<script setup>
// 여러 개 중 하나를 고르는 버튼 줄
//   <FilterChips v-model="tab" label="대여 구분" :options="[{ value: 'current', label: '현재 대여' }]" />
const selected = defineModel({ type: [String, Number], default: null })
defineProps({
  options: { type: Array, required: true }, // [{ value, label }]
  label: { type: String, required: true }, // 화면에는 보이지 않고 스크린리더가 읽는다
  variant: { type: String, default: 'tabs' }, // tabs | segmented
})
</script>

<template>
  <div class="chips" :class="variant" role="group" :aria-label="label">
    <button
      v-for="option in options"
      :key="option.value"
      type="button"
      :class="{ selected: option.value === selected }"
      :aria-pressed="option.value === selected"
      @click="selected = option.value"
    >
      <slot :option="option">{{ option.label }}</slot>
    </button>
  </div>
</template>

<style scoped>
.tabs {
  display: flex;
  flex-wrap: nowrap;
  gap: 4px;
  overflow-x: auto;
  scrollbar-width: none;
  border-bottom: 1px solid var(--color-border);
}

.tabs::-webkit-scrollbar {
  display: none;
}

.tabs button {
  position: relative;
  flex: none;
  min-height: 40px;
  padding: 0 12px;
  border: 0;
  border-bottom: 2px solid transparent;
  margin-bottom: -1px;
  background: transparent;
  color: var(--color-muted);
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  cursor: pointer;
  transition:
    color var(--ease),
    background-color var(--ease),
    border-color var(--ease);
}

.tabs button:hover {
  color: var(--color-text);
  background: var(--color-surface-soft);
}

.tabs button.selected {
  border-bottom-color: var(--color-primary);
  color: var(--color-text);
  font-weight: 600;
}

.tabs button.selected:hover {
  background: transparent;
}

.segmented {
  display: inline-flex;
  flex-wrap: nowrap;
  gap: 2px;
  padding: 3px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface-soft);
}

.segmented button {
  flex: 1 0 auto;
  min-height: 32px;
  padding: 4px 12px;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-muted);
  font-size: 13px;
  font-weight: 500;
  white-space: nowrap;
  cursor: pointer;
  transition:
    color var(--ease),
    background-color var(--ease),
    box-shadow var(--ease);
}

.segmented button:hover {
  color: var(--color-text);
}

.segmented button.selected {
  background: var(--color-surface);
  color: var(--color-text);
  font-weight: 600;
  box-shadow: var(--shadow-sm);
}
</style>
