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
  padding: 14px 17px;
  border-radius: var(--radius);
  font-size: 14px;
}

.info {
  background: var(--color-info-soft);
  color: var(--color-info);
}

.warning {
  background: var(--color-warning-soft);
  color: var(--color-warning);
}

.danger {
  background: var(--color-danger-soft);
  color: var(--color-on-danger-soft);
}
</style>
