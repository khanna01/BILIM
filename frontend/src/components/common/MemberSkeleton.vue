<script setup>
import { onMounted, onUnmounted, ref } from 'vue'

defineProps({ type: { type: String, required: true } })
const visible = ref(false)
let timer
onMounted(() => {
  timer = setTimeout(() => { visible.value = true }, 150)
})
onUnmounted(() => clearTimeout(timer))
</script>

<template>
  <slot v-if="visible">
    <div class="skeleton" :class="type" role="status" :aria-label="$t('common.loading')">
      <div v-for="n in type === 'profile' ? 1 : 3" :key="n" class="card" aria-hidden="true">
        <span v-if="type === 'profile'" class="avatar" />
        <span class="line" />
        <span class="line short" />
        <span v-if="type !== 'stats'" class="line" />
      </div>
    </div>
  </slot>
</template>

<style scoped>
.skeleton { display: grid; gap: 12px; }
.stats { grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; }
.stats .card { padding: 16px 12px; }
.card { display: grid; gap: 14px; }
.avatar, .line {
  background: color-mix(in oklab, var(--color-text) 11%, var(--color-surface));
  border-radius: 12px;
  height: 14px;
  width: 72%;
}
.short { width: 38%; }
.avatar { width: 48px; height: 48px; border-radius: 50%; }
@media (prefers-reduced-motion: no-preference) {
  .card span { animation: pulse 900ms ease-in-out alternate infinite; }
  @keyframes pulse { to { opacity: .4; } }
}
</style>
