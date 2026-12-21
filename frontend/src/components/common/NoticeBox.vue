<script setup>
// 안내 문구 상자. tone="danger"는 요청 실패 안내에 쓴다.
defineProps({
  tone: { type: String, default: 'info' }, // info | warning | danger
})
</script>

<template>
  <div class="notice" :class="tone" :role="tone === 'danger' ? 'alert' : undefined">
    <slot />
  </div>
</template>

<style scoped>
.notice {
  padding: 13px 16px;
  border: 1px solid transparent;
  border-radius: var(--radius);
  font-size: 14px;
  line-height: 1.5;
}

.info {
  border-color: var(--color-border);
  background: var(--color-info-soft);
  color: var(--color-info);
}

.warning {
  border-color: color-mix(in oklab, var(--color-warning) 28%, transparent);
  background: var(--color-warning-soft);
  color: var(--color-warning);
}

.danger {
  border-color: color-mix(in oklab, var(--color-danger) 28%, transparent);
  background: var(--color-danger-soft);
  color: var(--color-on-danger-soft);
}
</style>
