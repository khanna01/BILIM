<script setup>
// 여러 개 중 하나를 고르는 버튼 줄
//   <FilterChips v-model="tab" label="대여 구분" :options="[{ value: 'current', label: '현재 대여' }]" />
const selected = defineModel({ type: [String, Number], default: null })
defineProps({
  options: { type: Array, required: true }, // [{ value, label }]
  label: { type: String, required: true }, // 화면에는 보이지 않고 스크린리더가 읽는다
})
</script>

<template>
  <div class="chips" role="group" :aria-label="label">
    <button
      v-for="option in options"
      :key="option.value"
      type="button"
      :class="{ selected: option.value === selected }"
      :aria-pressed="option.value === selected"
      @click="selected = option.value"
    >
      {{ option.label }}
    </button>
  </div>
</template>

<style scoped>
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 22px;
}

button {
  min-height: 40px;
  padding: 0;
  border: 0;
  border-bottom: 2px solid transparent;
  background: none;
  color: var(--color-muted);
  font-size: 15px;
  cursor: pointer;
}

button:hover {
  color: var(--color-text);
}

button.selected {
  border-bottom-color: var(--color-primary);
  color: var(--color-text);
  font-weight: 700;
}

/* 손가락으로 누르기 쉬운 알약 모양 */
@media (max-width: 720px) {
  .chips {
    gap: 8px;
  }

  button {
    padding: 6px 16px;
    border: 0;
    border-radius: 99px;
    background: var(--color-surface);
    box-shadow: inset 0 0 0 1px var(--color-panel-line);
    font-weight: 600;
  }

  button.selected {
    background: var(--color-ink);
    box-shadow: none;
    color: var(--color-on-ink);
  }
}
</style>
