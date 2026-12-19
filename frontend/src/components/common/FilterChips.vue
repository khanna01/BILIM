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
  gap: 8px;
}

button {
  min-height: 40px;
  padding: 7px 15px;
  border: 0;
  border-radius: var(--radius);
  background: var(--color-chip);
  font-size: 14px;
  cursor: pointer;
}

button.selected {
  background: var(--color-navy);
  color: var(--color-on-accent);
}
</style>
