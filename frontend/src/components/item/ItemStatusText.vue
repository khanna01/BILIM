<script setup>
import { STATUS } from '@/constants/status'

// 회원 목록과 상세의 상태 배지
defineProps({
  value: { type: String, required: true }, // AVAILABLE, RENTED, REPAIR …
})
</script>

<template>
  <p class="item-status" :class="STATUS.item[value].tone">{{ STATUS.item[value].label }}</p>
</template>

<style scoped>
.item-status {
  width: fit-content;
  padding: 4px 9px;
  border-radius: var(--badge-radius, var(--radius-sm));
  font-size: 13px;
  font-weight: 600;
  color: var(--color-gray);
  background: var(--color-gray-soft);
}
.green { color: var(--color-green); background: var(--color-green-soft); }
.orange { color: var(--color-orange); background: var(--color-orange-soft); }
.red { color: var(--color-danger); background: var(--color-danger-soft); }
</style>
