<script setup>
import { fetchMyRentalSummary } from '@/api/rentals'
import StatCard from '@/components/common/StatCard.vue'
import { useAsync } from '@/composables/useAsync'

// 내 대여 건수 세 칸(S03, S05). 불러오기 전이나 실패했을 때는 '-'로 보인다.
defineProps({
  plain: Boolean,
})

const { data, run } = useAsync(fetchMyRentalSummary)
run()
</script>

<template>
  <div class="grid-3">
    <StatCard :label="$t('rental.unreturned')" :value="data?.unreturnedCount" :plain="plain" />
    <StatCard :label="$t('status.rental.RETURN_PENDING')" :value="data?.returnPendingCount" :plain="plain" />
    <StatCard
      :label="$t('rental.overdueNow')"
      :value="data?.overdueCount"
      :plain="plain"
      :alert="data?.overdueCount > 0"
    />
  </div>
</template>
