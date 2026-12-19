<script setup>
import StatusBadge from '@/components/common/StatusBadge.vue'
import { rentalBadges } from '@/utils/rental'

defineProps({
  rental: { type: Object, required: true }, // { returnedAt, returnPending, overdue }
})
</script>

<template>
  <div class="badges">
    <StatusBadge v-for="value in rentalBadges(rental)" :key="value" kind="rental" :value="value" />
    <small v-if="rental.returnedLate">지연 반납</small>
  </div>
</template>

<style scoped>
.badges {
  display: flex;
  gap: 5px;
}
</style>
