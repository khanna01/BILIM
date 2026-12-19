<script setup>
import { computed } from 'vue'
import StatusBadge from '@/components/common/StatusBadge.vue'

// 반납 대기와 연체는 동시에 해당할 수 있어 배지를 따로 붙인다.
const props = defineProps({
  rental: { type: Object, required: true }, // { returnedAt, returnPending, overdue, returnedLate }
})

const statuses = computed(() => {
  if (props.rental.returnedAt) {
    return props.rental.returnedLate ? ['RETURNED', 'RETURNED_LATE'] : ['RETURNED']
  }
  const progress = props.rental.returnPending ? 'RETURN_PENDING' : 'RENTED'
  return props.rental.overdue ? [progress, 'OVERDUE'] : [progress]
})
</script>

<template>
  <span class="badges">
    <StatusBadge v-for="status in statuses" :key="status" kind="rental" :value="status" />
  </span>
</template>

<style scoped>
.badges {
  display: inline-flex;
  flex-wrap: wrap;
  gap: 4px;
}
</style>
