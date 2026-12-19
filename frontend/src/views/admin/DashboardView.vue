<script setup>
import { computed, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchDashboard, fetchOverdueRentals, fetchReturnRequests } from '@/api/adminRentals'
import RentalTable from '@/components/admin/RentalTable.vue'
import ResultNotice from '@/components/admin/ResultNotice.vue'
import ReturnRequestTable from '@/components/admin/ReturnRequestTable.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import { useAsync } from '@/composables/useAsync'
import { STATUS } from '@/constants/status'
import { useAdminCountsStore } from '@/stores/adminCounts'

const PREVIEW_SIZE = 5
const counts = useAdminCountsStore()
const summary = useAsync(fetchDashboard)
const requests = useAsync(() => fetchReturnRequests({ size: PREVIEW_SIZE }))
const overdue = useAsync(() => fetchOverdueRentals({ size: PREVIEW_SIZE }))
const message = ref('')

// 숫자와 목록이 같은 시점이 되도록 항상 함께 불러온다.
function load() {
  summary.run()
  requests.run()
  overdue.run()
}
load()

function onChanged(text) {
  message.value = text
  load()
  counts.refresh()
}

const today = new Intl.DateTimeFormat('ko-KR', { timeZone: 'Asia/Seoul', dateStyle: 'long' }).format(
  new Date(),
)

// 물품 상태 이름은 STATUS에서 가져와 다른 화면과 문구를 맞춘다.
const itemSummary = computed(() =>
  Object.entries(STATUS.item)
    .map(([status, { label }]) => `${label} ${summary.data.value?.itemCounts[status] ?? 0}개`)
    .join(' · '),
)
</script>

<template>
  <div class="stack">
    <PageHeader title="오늘의 관리 현황" :description="`${today} · 먼저 확인이 필요한 업무입니다.`" />

    <ResultNotice :message="message" />

    <AsyncState :loading="summary.loading.value" :error="summary.error.value" @retry="load">
      <template v-if="summary.data.value">
        <div class="grid-3">
          <RouterLink :to="{ name: 'admin-returns' }">
            <StatCard label="반납 신청 대기" :value="summary.data.value.returnPendingCount" tinted />
          </RouterLink>
          <RouterLink :to="{ name: 'admin-overdue' }">
            <StatCard label="연체 대여" :value="summary.data.value.overdueRentalCount" tinted />
          </RouterLink>
          <RouterLink :to="{ name: 'admin-overdue', query: { tab: 'members' } }">
            <StatCard label="연체 회원" :value="summary.data.value.overdueMemberCount" unit="명" tinted />
          </RouterLink>
        </div>
        <NoticeBox>{{ itemSummary }}</NoticeBox>
      </template>
    </AsyncState>

    <section class="stack" aria-labelledby="pending-title">
      <div class="section-head">
        <h2 id="pending-title">반납 확인이 필요한 신청</h2>
        <BaseButton :to="{ name: 'admin-returns' }" aria-label="반납 신청 전체 보기">전체 보기</BaseButton>
      </div>
      <AsyncState
        :loading="requests.loading.value"
        :error="requests.error.value"
        :empty="requests.data.value?.items.length === 0"
        empty-text="확인할 반납 신청이 없습니다."
        @retry="requests.run"
      >
        <ReturnRequestTable :requests="requests.data.value?.items ?? []" @changed="onChanged" />
      </AsyncState>
    </section>

    <section class="stack" aria-labelledby="overdue-title">
      <div class="section-head">
        <h2 id="overdue-title">연체 중인 대여</h2>
        <BaseButton :to="{ name: 'admin-overdue' }" aria-label="연체 대여 전체 보기">전체 보기</BaseButton>
      </div>
      <AsyncState
        :loading="overdue.loading.value"
        :error="overdue.error.value"
        :empty="overdue.data.value?.items.length === 0"
        empty-text="연체 중인 대여가 없습니다."
        @retry="overdue.run"
      >
        <RentalTable :rentals="overdue.data.value?.items ?? []" />
      </AsyncState>
    </section>
  </div>
</template>

<style scoped>
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 8px;
}

h2 {
  font-size: 20px;
}
</style>
