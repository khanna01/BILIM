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
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import { useAsync } from '@/composables/useAsync'
import { STATUS } from '@/constants/status'
import { locale } from '@/i18n'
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
  attention.run()
}
load()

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

// 물품 상태 이름과 색은 STATUS에서 가져와 다른 화면과 문구·색을 맞춘다.
const itemStatusRows = computed(() =>
  Object.entries(STATUS.item).map(([status, { label, tone }]) => ({
    status,
    label,
    tone,
    count: summary.data.value?.itemCounts[status] ?? 0,
  })),
)
const itemTotal = computed(() => itemStatusRows.value.reduce((sum, row) => sum + row.count, 0))
const itemSegments = computed(() =>
  itemTotal.value === 0
    ? []
    : itemStatusRows.value
        .filter((row) => row.count > 0)
        .map((row) => ({ ...row, percent: (row.count / itemTotal.value) * 100 })),
)
</script>

<template>
  <div class="stack">
    <PageHeader
      :title="$t('dashboard.title')"
      :description="$t('dashboard.description', { date: today })"
    />

    <ResultNotice :message="message" />

    <section class="card attention-panel" aria-labelledby="attention-title">
      <div class="section-head attention-head">
        <h2 id="attention-title" class="attention-title">{{ $t('attention.title') }}</h2>
        <BaseButton
          size="sm"
          :to="{ name: 'admin-overdue', query: { tab: 'attention' } }"
          :aria-label="$t('attention.viewAll')"
        >
          {{ $t('dashboard.viewAll') }}
        </BaseButton>
      </div>
      <AsyncState
        :loading="attention.loading.value"
        :error="attention.error.value"
        @retry="load"
      >
        <RentalAttentionSummary v-if="attention.data.value" :summary="attention.data.value" linked />
      </AsyncState>
    </section>

    <AsyncState :loading="summary.loading.value" :error="summary.error.value" @retry="load">
      <template v-if="summary.data.value">
        <section class="current-summary" aria-labelledby="current-title">
          <h2 id="current-title">{{ $t('dashboard.current') }}</h2>
          <div class="grid-3">
            <RouterLink :to="{ name: 'admin-returns' }" class="stat-link">
              <StatCard
                :label="$t('dashboard.returnPending')"
                :value="summary.data.value.returnPendingCount"
                interactive
              />
            </RouterLink>
            <RouterLink :to="{ name: 'admin-overdue' }" class="stat-link">
              <StatCard
                :label="$t('adminTable.overdueRentals')"
                :value="summary.data.value.overdueRentalCount"
                :alert="summary.data.value.overdueRentalCount > 0"
                interactive
              />
            </RouterLink>
            <RouterLink :to="{ name: 'admin-overdue', query: { tab: 'members' } }" class="stat-link">
              <StatCard
                :label="$t('adminTable.overdueMembers')"
                :value="summary.data.value.overdueMemberCount"
                :unit="$t('unit.people')"
                :alert="summary.data.value.overdueMemberCount > 0"
                interactive
              />
            </RouterLink>
          </div>
        </section>

        <section class="card item-overview" aria-labelledby="item-overview-title">
          <div class="overview-head">
            <h2 id="item-overview-title" class="overview-title">{{ $t('adminItem.status') }}</h2>
            <span class="overview-total muted">{{ itemTotal }}</span>
          </div>
          <div
            class="status-bar"
            role="img"
            :aria-label="
              itemStatusRows
                .map((row) => $t('dashboard.itemCount', { status: row.label, count: row.count }))
                .join(', ')
            "
          >
            <span
              v-for="seg in itemSegments"
              :key="seg.status"
              class="status-segment"
              :class="`tone-${seg.tone}`"
              :style="{ width: `${seg.percent}%` }"
            />
          </div>
          <ul class="status-legend">
            <li v-for="row in itemStatusRows" :key="row.status" class="legend-item">
              <span class="legend-dot" :class="`tone-${row.tone}`" aria-hidden="true" />
              <span class="legend-label muted">{{ row.label }}</span>
              <strong class="legend-count">{{ row.count }}</strong>
            </li>
          </ul>
        </section>
      </template>
    </AsyncState>

    <section
      v-if="requests.loading.value || requests.error.value || requests.data.value?.items.length"
      class="stack"
      aria-labelledby="pending-title"
    >
      <div class="section-head">
        <h2 id="pending-title">{{ $t('dashboard.pendingTitle') }}</h2>
        <BaseButton
          size="sm"
          :to="{ name: 'admin-returns' }"
          :aria-label="$t('dashboard.viewAllReturns')"
        >
          {{ $t('dashboard.viewAll') }}
        </BaseButton>
      </div>
      <AsyncState
        :loading="requests.loading.value"
        :error="requests.error.value"
        @retry="load"
      >
        <ReturnRequestTable :requests="requests.data.value?.items ?? []" @changed="onChanged" />
      </AsyncState>
    </section>

    <section class="stack" aria-labelledby="overdue-title">
      <div class="section-head">
        <h2 id="overdue-title">{{ $t('dashboard.overdueTitle') }}</h2>
        <BaseButton
          size="sm"
          :to="{ name: 'admin-overdue' }"
          :aria-label="$t('dashboard.viewAllOverdue')"
        >
          {{ $t('dashboard.viewAll') }}
        </BaseButton>
      </div>
      <AsyncState
        :loading="overdue.loading.value"
        :error="overdue.error.value"
        :empty="overdue.data.value?.items.length === 0"
        :empty-text="$t('adminTable.emptyOverdue')"
        @retry="load"
      >
        <RentalTable :rentals="overdue.data.value?.items ?? []" />
      </AsyncState>
    </section>
  </div>
</template>

<style scoped>
.current-summary {
  display: grid;
  gap: 12px;
}

.stat-link {
  display: grid;
  border-radius: var(--radius-lg);
}

.item-overview {
  display: grid;
  gap: 14px;
  padding: 18px 20px;
}

.overview-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
}

.overview-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-muted);
}

.overview-total {
  font-size: 13px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.status-bar {
  display: flex;
  height: 8px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--color-surface-soft);
  gap: 2px;
}

.status-segment {
  display: block;
  height: 100%;
  min-width: 4px;
  transition: width var(--ease);
}

.status-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 20px;
}

.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
}

.legend-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}

.legend-count {
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.tone-green {
  background: var(--color-green);
}

.tone-blue {
  background: var(--color-blue);
}

.tone-orange {
  background: var(--color-orange);
}

.tone-red {
  background: var(--color-red);
}

.tone-gray {
  background: var(--color-gray);
}

.attention-panel {
  display: grid;
  gap: 12px;
  padding: 18px 20px;
  border-color: color-mix(in oklab, var(--color-primary) 30%, var(--color-border));
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 8px;
}

.attention-head {
  margin-top: 0;
}

h2 {
  font-size: 20px;
}

.attention-title {
  display: flex;
  align-items: center;
  gap: 10px;
  text-wrap: balance;
}

.attention-title::before {
  content: '';
  flex: none;
  width: 5px;
  height: 1em;
  background: var(--color-primary);
  border-radius: 99px;
}

@media (prefers-reduced-motion: reduce) {
  .status-segment {
    transition: none;
  }
}

@media (max-width: 720px) {
  .item-overview,
  .attention-panel {
    padding: 16px;
  }

  .status-legend {
    gap: 8px 14px;
  }
}
</style>
