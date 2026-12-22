<script setup>
import { computed } from 'vue'
import { STATUS } from '@/constants/status'

// <StatusBadge kind="item" value="AVAILABLE" />
const props = defineProps({
  kind: { type: String, required: true }, // item | rental | returnRequest | member
  value: { type: String, required: true },
})

const status = computed(() => STATUS[props.kind]?.[props.value] ?? { label: props.value, tone: 'gray' })
</script>

<template>
  <span class="badge" :class="status.tone">{{ status.label }}</span>
</template>

<style scoped>
.badge {
  display: inline-block;
  padding: 3px 8px;
  border-radius: var(--badge-radius, var(--radius-sm));
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

.green {
  background: var(--color-green-soft);
  color: var(--color-green);
}

.blue {
  background: var(--color-blue-soft);
  color: var(--color-blue);
}

.orange {
  background: var(--color-orange-soft);
  color: var(--color-orange);
}

.red {
  background: var(--color-red-soft);
  color: var(--color-red);
}

.gray {
  background: var(--color-gray-soft);
  color: var(--color-gray);
}
</style>
