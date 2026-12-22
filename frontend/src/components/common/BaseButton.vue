<script setup>
import { RouterLink } from 'vue-router'

// to를 주면 같은 모양의 링크가 된다(disabled·loading일 때는 눌리지 않는 버튼).
defineProps({
  variant: { type: String, default: 'secondary' }, // primary | secondary | danger | ghost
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
  gap: 6px;
  min-height: 44px;
  padding: 9px 16px;
  border: 1px solid var(--color-field);
  border-radius: var(--radius);
  background: var(--color-surface);
  box-shadow: var(--shadow-sm);
  font-weight: 600;
  text-align: center;
  white-space: nowrap;
  cursor: pointer;
  transition:
    background-color var(--ease),
    border-color var(--ease),
    color var(--ease),
    box-shadow var(--ease),
    transform var(--ease);
}

.button:hover:not(:disabled) {
  background: var(--color-surface-soft);
  border-color: var(--color-field);
}

@media (prefers-reduced-motion: no-preference) {
  .button:active:not(:disabled) {
    transform: translateY(0.5px);
  }
}

.primary {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: var(--color-on-accent);
}

.primary:hover:not(:disabled) {
  border-color: var(--color-primary-dark);
  background: var(--color-primary-dark);
}

.danger {
  border-color: color-mix(in oklab, var(--color-danger) 40%, var(--color-border));
  color: var(--color-danger);
}

.danger:hover:not(:disabled) {
  border-color: var(--color-danger);
  background: var(--color-danger-soft);
}

.ghost {
  border-color: transparent;
  background: transparent;
  box-shadow: none;
}

.ghost:hover:not(:disabled) {
  border-color: transparent;
  background: var(--color-surface-soft);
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
@media (max-width: 720px) { .primary { border-radius: 99px; } }
</style>
