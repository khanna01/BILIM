<script setup>
import { computed, useId } from 'vue'

// 라벨·입력칸·오류 문구를 묶는다. v-bind="field"가 라벨과 오류를 입력칸에 연결한다.
//   <FormField v-slot="field" label="이메일" :error="errors.email">
//     <input v-model="email" v-bind="field" class="input" type="email" />
//   </FormField>
const props = defineProps({
  label: { type: String, required: true },
  error: { type: String, default: '' },
  hint: { type: String, default: '' },
  inlineHint: Boolean,
  required: Boolean, // 라벨 옆에 * 표시
})

const id = useId()
const messageId = `${id}-message`

const field = computed(() => ({
  id,
  'aria-required': props.required || undefined,
  'aria-invalid': props.error ? 'true' : undefined,
  'aria-describedby': props.error || props.hint ? messageId : undefined,
}))
</script>

<template>
  <div class="field" :class="{ inline: inlineHint && hint && !error }">
    <label :for="id">{{ label }}<span v-if="required" aria-hidden="true"> *</span></label>
    <slot v-bind="field" />
    <p v-if="error || hint" :id="messageId" :class="error ? 'error' : 'muted'">{{ error || hint }}</p>
  </div>
</template>

<style scoped>
.field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.field.inline {
  display: grid;
  grid-template-columns: 1fr auto;
  align-items: baseline;
}

.inline > p { grid-area: 1 / 2; text-align: right; }
.inline > :slotted(*) { grid-column: 1 / -1; min-width: 0; }

label {
  font-size: 14px;
  font-weight: 600;
}

p {
  font-size: 13px;
}

.error {
  color: var(--color-danger);
}
</style>
