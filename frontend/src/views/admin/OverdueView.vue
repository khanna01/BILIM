<script setup>
import { computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchDashboard, fetchOverdueMembers, fetchOverdueRentals } from '@/api/adminRentals'
import RentalTable from '@/components/admin/RentalTable.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import { useAsync } from '@/composables/useAsync'
import { formatDateTime } from '@/utils/datetime'

const props = defineProps({
  tab: { type: String, required: true }, // rentals | members
  page: { type: Number, required: true },
})
const router = useRouter()

const tabs = [
  { value: 'rentals', label: '연체 대여' },
  { value: 'members', label: '연체 회원' },
]
const memberColumns = [
  { key: 'memberName', label: '회원' },
  { key: 'overdueCount', label: '연체 건수' },
  { key: 'earliestDueAt', label: '가장 이른 반납 기한' },
  { key: 'action', label: '확인' },
]

const { data: summary, run: loadSummary } = useAsync(fetchDashboard)
// 탭마다 행의 모양이 달라, 어느 탭의 결과인지 함께 담아 둔다.
const { data, loading, error, run } = useAsync(async ({ tab, page }) => {
  const request = tab === 'members' ? fetchOverdueMembers : fetchOverdueRentals
  return { tab, ...(await request({ page })) }
})

function load() {
  loadSummary()
  run({ ...props })
}
watch(props, load, { immediate: true })

const emptyText = computed(() =>
  data.value?.total > 0
    ? '이 쪽에는 내역이 없습니다.'
    : props.tab === 'members'
      ? '연체 중인 회원이 없습니다.'
      : '연체 중인 대여가 없습니다.',
)
</script>

<template>
  <div class="stack">
    <PageHeader title="연체 관리" description="미반납 대여 중 반납 기한을 초과한 내역입니다." />
    <div class="grid-3">
      <StatCard label="연체 대여" :value="summary?.overdueRentalCount" />
      <StatCard label="연체 회원" :value="summary?.overdueMemberCount" unit="명" />
      <StatCard label="신청 대기 중 연체" :value="summary?.overduePendingCount" />
    </div>
    <FilterChips
      label="연체 구분"
      :model-value="tab"
      :options="tabs"
      @update:model-value="router.push({ query: { tab: $event } })"
    />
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
        <template #cell-overdueCount="{ row }">{{ row.overdueCount }}건</template>
        <template #cell-earliestDueAt="{ row }">{{ formatDateTime(row.earliestDueAt) }}</template>
        <template #cell-action="{ row }">
          <BaseButton
            size="sm"
            :to="{ name: 'admin-member-detail', params: { id: row.memberId } }"
            :aria-label="`${row.memberName} 회원 상세`"
          >
            상세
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
    <NoticeBox>
      기한 안에 반납을 신청했다면 관리자 확인이 늦어져도 연체가 아닙니다. 기한이 지난 뒤 신청하면 완료할
      때까지 연체이고, 초과 시간은 신청한 시각에서 멈춥니다.
    </NoticeBox>
  </div>
</template>

<style scoped>
.email {
  font-size: 13px;
}
</style>
