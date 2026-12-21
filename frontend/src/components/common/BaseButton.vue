<script setup>
import { RouterLink } from 'vue-router'

// to를 주면 같은 모양의 링크가 된다(disabled·loading일 때는 눌리지 않는 버튼).
defineProps({
  variant: { type: String, default: 'secondary' }, // primary | secondary | danger
  size: { type: String, default: 'md' }, // md | sm
  type: { type: String, default: 'button' },
  to: { type: [String, Object], default: null },
  block: Boolean, // 가로로 꽉 채움
  loading: Boolean, // 처리 중이면 눌리지 않는다(중복 요청 방지)
  disabled: Boolean,
})
</script>

<template>
  <RouterLink v-if="to && !disabled && !loading" :to="to" class="button" :class="[variant, size, { block }]">
    <slot />
  </RouterLink>
  <button
    v-else
    :type="type"
    class="button"
    :class="[variant, size, { block }]"
    :disabled="disabled || loading"
    :aria-busy="loading"
  >
    <template v-if="loading">{{ $t('common.processing') }}</template>
    <slot v-else />
  </button>
</template>

<style scoped>
.button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 44px;
  padding: 9px 16px;
  border: 1px solid var(--color-field);
  border-radius: var(--radius);
  background: var(--color-surface);
  font-weight: 600;
  text-align: center;
  white-space: nowrap;
  cursor: pointer;
}

.button:hover:not(:disabled) {
  background: var(--color-surface-soft);
}

.primary {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: var(--color-on-accent);
}

.primary:hover:not(:disabled) {
  background: var(--color-primary-dark);
}

.danger {
  border-color: var(--color-danger);
  color: var(--color-danger);
}

.sm {
  min-height: 36px;
  padding: 5px 11px;
  font-size: 14px;
}

.block {
  width: 100%;
}

.button:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
</style>
