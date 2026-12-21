<script setup>
import { computed, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchAttentionSummary, fetchDashboard, fetchOverdueRentals, fetchReturnRequests } from '@/api/adminRentals'
import RentalAttentionSummary from '@/components/admin/RentalAttentionSummary.vue'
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
import { locale, t } from '@/i18n'
import { useAdminCountsStore } from '@/stores/adminCounts'

const PREVIEW_SIZE = 5
const counts = useAdminCountsStore()
const attention = useAsync(fetchAttentionSummary)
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
attention.run()

function onChanged(text) {
  message.value = text
  load()
  counts.refresh()
}

const today = computed(() =>
  new Intl.DateTimeFormat(locale.value, { timeZone: 'Asia/Seoul', dateStyle: 'long' }).format(
    new Date(),
  ),
)

// 물품 상태 이름은 STATUS에서 가져와 다른 화면과 문구를 맞춘다.
const itemSummary = computed(() =>
  Object.entries(STATUS.item)
    .map(([status, { label }]) =>
      t('dashboard.itemCount', {
        status: label,
        count: summary.data.value?.itemCounts[status] ?? 0,
      }),
    )
    .join(' · '),
)
</script>

<template>
  <div class="stack">
    <PageHeader
      :title="$t('dashboard.title')"
      :description="$t('dashboard.description', { date: today })"
    />

    <ResultNotice :message="message" />

    <AsyncState :loading="summary.loading.value" :error="summary.error.value" @retry="load">
      <template v-if="summary.data.value">
        <div class="grid-3">
          <RouterLink :to="{ name: 'admin-returns' }">
            <StatCard
              :label="$t('dashboard.returnPending')"
              :value="summary.data.value.returnPendingCount"
              tinted
            />
          </RouterLink>
          <RouterLink :to="{ name: 'admin-overdue' }">
            <StatCard
              :label="$t('adminTable.overdueRentals')"
              :value="summary.data.value.overdueRentalCount"
              tinted
            />
          </RouterLink>
          <RouterLink :to="{ name: 'admin-overdue', query: { tab: 'members' } }">
            <StatCard
              :label="$t('adminTable.overdueMembers')"
              :value="summary.data.value.overdueMemberCount"
              :unit="$t('unit.people')"
              tinted
            />
          </RouterLink>
        </div>
        <NoticeBox>{{ itemSummary }}</NoticeBox>
      </template>
    </AsyncState>

    <section class="stack" aria-labelledby="attention-title">
      <div class="section-head">
        <h2 id="attention-title">{{ $t('attention.title') }}</h2>
        <BaseButton
          :to="{ name: 'admin-overdue', query: { tab: 'attention' } }"
          :aria-label="$t('attention.viewAll')"
        >
          {{ $t('dashboard.viewAll') }}
        </BaseButton>
      </div>
      <AsyncState
        :loading="attention.loading.value"
        :error="attention.error.value"
        @retry="attention.run"
      >
        <RentalAttentionSummary v-if="attention.data.value" :summary="attention.data.value" linked />
      </AsyncState>
    </section>

    <section class="stack" aria-labelledby="pending-title">
      <div class="section-head">
        <h2 id="pending-title">{{ $t('dashboard.pendingTitle') }}</h2>
        <BaseButton :to="{ name: 'admin-returns' }" :aria-label="$t('dashboard.viewAllReturns')">
          {{ $t('dashboard.viewAll') }}
        </BaseButton>
      </div>
      <AsyncState
        :loading="requests.loading.value"
        :error="requests.error.value"
        :empty="requests.data.value?.items.length === 0"
        :empty-text="$t('dashboard.pendingEmpty')"
        @retry="requests.run"
      >
        <ReturnRequestTable :requests="requests.data.value?.items ?? []" @changed="onChanged" />
      </AsyncState>
    </section>

    <section class="stack" aria-labelledby="overdue-title">
      <div class="section-head">
        <h2 id="overdue-title">{{ $t('dashboard.overdueTitle') }}</h2>
        <BaseButton :to="{ name: 'admin-overdue' }" :aria-label="$t('dashboard.viewAllOverdue')">
          {{ $t('dashboard.viewAll') }}
        </BaseButton>
      </div>
      <AsyncState
        :loading="overdue.loading.value"
        :error="overdue.error.value"
        :empty="overdue.data.value?.items.length === 0"
        :empty-text="$t('adminTable.emptyOverdue')"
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
