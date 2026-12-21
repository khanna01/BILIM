<script setup>
import { fetchMyRentalSummary } from '@/api/rentals'
import AsyncState from '@/components/common/AsyncState.vue'
import StatCard from '@/components/common/StatCard.vue'
import { useAsync } from '@/composables/useAsync'

// 내 대여 건수 세 칸(S03, S05)
defineProps({
  plain: Boolean,
})

const { data, loading, error, run } = useAsync(fetchMyRentalSummary)
run()
</script>

<template>
  <div :class="{ 'grid-3': !loading && !error }">
    <AsyncState :loading="loading" :error="error" @retry="run">
      <StatCard :label="$t('rental.unreturned')" :value="data?.unreturnedCount" :plain="plain" />
      <StatCard :label="$t('status.rental.RETURN_PENDING')" :value="data?.returnPendingCount" :plain="plain" />
      <StatCard
        :label="$t('rental.overdueNow')"
        :value="data?.overdueCount"
        :plain="plain"
        :alert="data?.overdueCount > 0"
      />
    </AsyncState>
  </div>
</template>
