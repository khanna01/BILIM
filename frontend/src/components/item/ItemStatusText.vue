<script setup>
import { STATUS } from '@/constants/status'

// 물품 상태를 배지 없이 글자로만 보여 준다. 크기는 쓰는 화면이 정한다.
defineProps({
  value: { type: String, required: true }, // AVAILABLE, RENTED, REPAIR …
})
</script>

<template>
  <p class="item-status" :class="STATUS.item[value].tone">{{ STATUS.item[value].label }}</p>
</template>

<style scoped>
.item-status {
  color: var(--color-gray);
  font-weight: 600;
}

.green {
  color: var(--color-green);
  font-weight: 700;
}

.orange {
  color: var(--color-orange);
  font-weight: 700;
}

.red {
  color: var(--color-danger);
}
</style>
