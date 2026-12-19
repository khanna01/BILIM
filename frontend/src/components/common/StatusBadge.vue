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
  border-radius: var(--radius-sm);
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

.green {
  background: #dff4eb;
  color: #0d5c41;
}

.blue {
  background: #e6efff;
  color: #24509a;
}

.orange {
  background: #fff0d9;
  color: #85500d;
}

.red {
  background: #ffebe9;
  color: #a92a22;
}

.gray {
  background: #e9eef1;
  color: #4a5c66;
}
</style>
