<script setup>
import MemberSkeleton from '@/components/common/MemberSkeleton.vue'
import { watch } from 'vue'
import { fetchMyRentalSummary } from '@/api/rentals'
import AsyncState from '@/components/common/AsyncState.vue'
import StatCard from '@/components/common/StatCard.vue'
import { useAsync } from '@/composables/useAsync'

// 내 대여 건수 세 칸(S03, S05)
defineEmits(['retry'])
const props = defineProps({
  refresh: { type: Number, default: 0 },
  plain: Boolean,
})

const { data, loading, error, run } = useAsync(fetchMyRentalSummary)
watch(() => props.refresh, () => run(), { immediate: true })
</script>

<template>
  <div :class="{ 'grid-3': data && !error }" :aria-busy="loading">
    <AsyncState :loading="loading && !data" :error="error" @retry="$emit('retry')">
      <template #loading><MemberSkeleton type="stats" /></template>
      <StatCard :label="$t('rental.unreturned')" :value="data?.unreturnedCount" :plain="plain" />
      <StatCard :label="$t('rental.pendingSubset')" :value="data?.returnPendingCount" :plain="plain" />
      <StatCard
        :label="$t('rental.overdueNow')"
        :value="data?.overdueCount"
        :plain="plain"
        :alert="data?.overdueCount > 0"
      />
    </AsyncState>
  </div>
</template>
