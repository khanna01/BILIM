<script setup>
import { computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchDashboard, fetchOverdueMembers, fetchOverdueRentals } from '@/api/adminRentals'
import RentalAttentionTable from '@/components/admin/RentalAttentionTable.vue'
import RentalTable from '@/components/admin/RentalTable.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import { useAsync } from '@/composables/useAsync'
import { t } from '@/i18n'
import { formatDateTime } from '@/utils/datetime'

const props = defineProps({
  tab: { type: String, required: true }, // rentals | members | attention
  type: { type: String, default: '' },
  page: { type: Number, required: true },
})
const router = useRouter()

const tabs = computed(() => [
  { value: 'rentals', label: t('adminTable.overdueRentals') },
  { value: 'members', label: t('adminTable.overdueMembers') },
  { value: 'attention', label: t('attention.tab') },
])
const memberColumns = computed(() => [
  { key: 'memberName', label: t('adminTable.member') },
  { key: 'overdueCount', label: t('adminOverdue.count') },
  { key: 'earliestDueAt', label: t('adminOverdue.earliestDueAt') },
  { key: 'action', label: t('adminTable.check') },
])

const { data: summary, run: loadSummary } = useAsync(fetchDashboard)
// 탭마다 행의 모양이 달라, 어느 탭의 결과인지 함께 담아 둔다.
const { data, loading, error, run } = useAsync(async ({ tab, page }) => {
  const request = tab === 'members' ? fetchOverdueMembers : fetchOverdueRentals
  return { tab, ...(await request({ page })) }
})

function load() {
  if (props.tab === 'attention') return
  loadSummary()
  run({ ...props })
}
watch(props, load, { immediate: true })

const emptyText = computed(() =>
  data.value?.total > 0
    ? t('adminOverdue.emptyPage')
    : props.tab === 'members'
      ? t('adminOverdue.emptyMembers')
      : t('adminTable.emptyOverdue'),
)
</script>

<template>
  <div class="stack">
    <PageHeader :title="$t('page.adminOverdue')" />
    <FilterChips
      class="overdue-tabs"
      :label="$t('adminOverdue.type')"
      :model-value="tab"
      :options="tabs"
      @update:model-value="router.push({ query: { tab: $event } })"
    />
    <p class="muted">{{ tab === 'attention' ? $t('attention.title') : $t('adminOverdue.description') }}</p>
    <div v-if="tab !== 'attention'" class="grid-3">
      <StatCard
        :label="$t('adminTable.overdueRentals')"
        :value="summary?.overdueRentalCount"
        :alert="(summary?.overdueRentalCount ?? 0) > 0"
      />
      <StatCard
        :label="$t('adminTable.overdueMembers')"
        :value="summary?.overdueMemberCount"
        :unit="$t('unit.people')"
        :alert="(summary?.overdueMemberCount ?? 0) > 0"
      />
      <StatCard :label="$t('adminOverdue.pendingOverdue')" :value="summary?.overduePendingCount" />
    </div>
    <RentalAttentionTable v-if="tab === 'attention'" :type="type" :page="page" />
    <template v-else>
      <AsyncState
        :loading="loading"
        :error="error"
        :empty="data?.items.length === 0"
        :empty-text="emptyText"
        @retry="load"
      >
        <BaseTable
          v-if="data?.tab === 'members'"
          :columns="memberColumns"
          :rows="data.items"
          row-key="memberId"
        >
          <template #cell-memberName="{ row }">
            <b>{{ row.memberName }}</b>
            <p class="email muted">{{ row.email }}</p>
          </template>
          <template #cell-overdueCount="{ row }">
            {{ $t('adminOverdue.countValue', row.overdueCount) }}
          </template>
          <template #cell-earliestDueAt="{ row }">{{ formatDateTime(row.earliestDueAt) }}</template>
          <template #cell-action="{ row }">
            <BaseButton
              size="sm"
              :to="{ name: 'admin-member-detail', params: { id: row.memberId } }"
              :aria-label="$t('adminTable.memberDetailOf', { name: row.memberName })"
            >
              {{ $t('adminTable.detail') }}
            </BaseButton>
          </template>
        </BaseTable>
        <RentalTable v-else :rentals="data?.items ?? []" show-overdue />
      </AsyncState>
      <BasePagination
        v-if="data?.tab === tab && !error"
        :page="page"
        :size="data.size"
        :total="data.total"
        @update:page="router.push({ query: { ...$route.query, page: $event } })"
      />
      <p class="footnote muted">{{ $t('adminOverdue.notice') }}</p>
    </template>
  </div>
</template>

<style scoped>
@media (max-width: 720px) {
  .overdue-tabs :deep(button) {
    flex: 1 1 0;
    min-width: 0;
    padding: 6px 4px;
    white-space: normal;
    text-wrap: balance;
  }
}

.email {
  font-size: 13px;
}

.footnote {
  padding-top: 4px;
  font-size: 13px;
}
</style>
