<script setup>
import BaseButton from './BaseButton.vue'

// 로딩 → 오류 → 빈 결과 → 내용 순서로 하나만 보여 준다(W07).
defineProps({
  loading: Boolean,
  error: { type: Object, default: null }, // useAsync의 error
  empty: Boolean,
  emptyText: { type: String, default: '' }, // 비우면 기본 문구
})
defineEmits(['retry'])
</script>

<template>
  <slot v-if="loading" name="loading">
    <div class="state" role="status">
      <span class="spinner" aria-hidden="true"></span>
      <span>{{ $t('common.loading') }}</span>
    </div>
  </slot>
  <div v-else-if="error" class="state" role="alert">
    <p>{{ error.message }}</p>
    <BaseButton size="sm" @click="$emit('retry')">{{ $t('common.retry') }}</BaseButton>
  </div>
  <div v-else-if="empty" class="state" role="status">
    <p>{{ emptyText || $t('common.empty') }}</p>
    <slot name="empty-action" />
  </div>
  <slot v-else />
</template>

<style scoped>
.state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 56px 16px;
  color: var(--color-muted);
  font-size: 14px;
  text-align: center;
}

.spinner {
  width: 24px;
  height: 24px;
  border: 2.5px solid var(--color-border);
  border-top-color: var(--color-primary);
  border-radius: 50%;
}

@media (prefers-reduced-motion: no-preference) {
  .spinner {
    animation: spin 0.75s linear infinite;
  }
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
