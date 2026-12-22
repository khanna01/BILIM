<script setup>
import MemberSkeleton from '@/components/common/MemberSkeleton.vue'
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchItem } from '@/api/items'
import { fetchMyRentals } from '@/api/rentals'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import RentalBadges from '@/components/rental/RentalBadges.vue'
import RentalSummary from '@/components/rental/RentalSummary.vue'
import CancelReturnModal from '@/components/rental/CancelReturnModal.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import ReturnRequestModal from '@/components/rental/ReturnRequestModal.vue'
import { useAsync } from '@/composables/useAsync'
import { t } from '@/i18n'
import { formatDateTime } from '@/utils/datetime'

// 탭과 쪽은 주소(?progress=RETURNED&page=2)에서 온다. memberRoutes.js가 props로 넘겨 준다.
const props = defineProps({
  progress: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()

const tabs = computed(() => [
  { value: 'UNRETURNED', label: t('rental.current') },
  { value: 'RETURNED', label: t('status.rental.RETURNED') },
])

const { data, loading, error, run } = useAsync(fetchMyRentals)
const summaryKey = ref(0)
const visibleItems = ref(new Set())

function load() {
  summaryKey.value++
  return run({ progress: props.progress, page: props.page })
}
const cancelling = ref(null)
const cancelResult = ref('')

function finishCancel(result) {
  cancelling.value = null
  cancelResult.value = result
  load()
}

watch(props, () => {
  cancelResult.value = ''
  cancelling.value = null
  load()
}, { immediate: true })

// 반납 후 분실·폐기된 물품은 회원에게 보이지 않는다.
watch(data, async (page, _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  visibleItems.value = new Set()
  if (!page?.items?.length) return
  const ids = [...new Set(page.items.map(row => row.itemId).filter(Boolean))]
  async function checkItem(id) {
    try {
      const item = await fetchItem(id)
      if (active && item?.id === id) visibleItems.value.add(id)
    } catch {
      // 물품을 조회하지 못해도 대여 기록은 그대로 보여 준다.
    }
  }
  for (let index = 0; active && index < ids.length; index += 3) {
    await Promise.all(ids.slice(index, index + 3).map(checkItem))
  }
})

const returning = ref(null) // 반납 신청 창에 띄운 대여

function onRequested() {
  returning.value = null
  load()
}
</script>

<template>
  <div class="stack">
    <PageHeader :title="$t('page.rentals')" />
    <RentalSummary :refresh="summaryKey" @retry="load" />

    <FilterChips class="progress"
      :label="$t('rental.filter')"
      :model-value="progress"
      :options="tabs"
      @update:model-value="router.push({ query: { progress: $event } })"
    />

    <NoticeBox v-if="cancelResult" :tone="cancelResult === 'conflict' ? 'warning' : 'info'" role="status">
      {{ $t(cancelResult === 'conflict' ? 'rental.cancelConflict' : 'rental.cancelSuccess') }}
    </NoticeBox>

    <AsyncState
      :loading="loading"
      :error="error"
      :empty="data?.items.length === 0"
      :empty-text="
        progress === 'RETURNED' ? $t('rental.emptyReturned') : $t('rental.emptyCurrent')
      "
      @retry="load"
    >
      <template #loading><MemberSkeleton type="rentals" /></template>
      <template #empty-action>
        <BaseButton size="sm" :to="{ name: 'items' }">{{ $t('rental.browse') }}</BaseButton>
      </template>
      <ul class="rentals">
        <li v-for="rental in data?.items" :key="rental.rentalId" class="card">
          <div class="info">
            <div class="badges">
              <RentalBadges :rental="rental" />
              <small v-if="rental.returnPending">{{ $t('ui.reviewing') }}</small>
            </div>
            <h2>
              <RouterLink v-if="visibleItems.has(rental.itemId)" class="shortcut"
                :to="{ name: 'item-detail', params: { id: rental.itemId } }"
                :aria-label="$t('itemList.detailOf', { name: rental.itemName })">
                {{ rental.itemName }} <span aria-hidden="true">↗</span>
              </RouterLink>
              <span v-else>{{ rental.itemName }}</span>
              <span class="code">{{ rental.managementCode }}</span>
            </h2>
            <p v-if="!rental.returnedAt" class="date muted">
              {{ $t('rental.dueAt') }} {{ formatDateTime(rental.dueAt) }}
            </p>
          </div>
          <div class="actions">
            <p v-if="rental.returnedAt" class="date muted">
              {{ $t('rental.returnedAt') }} {{ formatDateTime(rental.returnedAt) }}
            </p>
            <BaseButton
              :to="{ name: 'rental-detail', params: { id: rental.rentalId } }"
              :aria-label="$t('rental.detailOf', { name: rental.itemName })"
            >
              {{ $t('rental.detail') }}
            </BaseButton>
            <BaseButton
              v-if="!rental.returnedAt && !rental.returnPending"
              variant="primary"
              :aria-label="$t('rental.requestReturnOf', { name: rental.itemName })"
              @click="cancelResult = ''; returning = rental"
            >
              {{ $t('rental.requestReturn') }}
            </BaseButton>
            <BaseButton
              v-else-if="!rental.returnedAt && rental.pendingReturnRequestId"
              :aria-label="$t('rental.cancelReturnOf', { name: rental.itemName })"
              @click="cancelResult = ''; cancelling = rental"
            >
              {{ $t('rental.cancelReturn') }}
            </BaseButton>
          </div>
        </li>
      </ul>
    </AsyncState>

    <BasePagination
      v-if="data && !loading && !error"
      :page="page"
      :size="data.size"
      :total="data.total"
      @update:page="router.push({ query: { progress, page: $event } })"
    />

    <CancelReturnModal
      v-if="cancelling"
      :rental="cancelling"
      @close="cancelling = null"
      @finished="finishCancel"
    />

    <ReturnRequestModal
      v-if="returning"
      :rental="returning"
      @close="returning = null"
      @requested="onRequested"
    />
  </div>
</template>

<style scoped>
.rentals {
  container: rentals / inline-size;
  display: grid;
  gap: 12px;
}

li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  transition: border-color var(--ease);
}

li:hover {
  border-color: var(--color-field);
}

.info {
  min-width: 0;
}

h2 {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin: 10px 0 6px;
  font-size: 17px;
  font-weight: 600;
}

.code {
  display: inline-flex;
  align-items: center;
  padding: 1px 7px;
  border-radius: var(--radius-sm);
  background: var(--color-surface-soft);
  color: var(--color-muted);
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.01em;
}

.date {
  font-size: 14px;
  font-variant-numeric: tabular-nums;
}

.actions {
  align-items: center;
  flex: none;
}

@container rentals (max-width: 688px) {
  li {
    flex-direction: column;
    align-items: stretch;
  }

  .actions {
    justify-content: stretch;
  }

  .actions .date {
    width: 100%;
  }

  .actions > :deep(.button) {
    flex: 1;
  }
}

.info { position: relative; }
.badges { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; padding-right: 44px; }
.shortcut:hover { text-decoration: underline; }
.shortcut span {
  display: grid; place-items: center; position: absolute; right: 0; top: -10px;
  width: 44px; height: 44px; font-size: 20px; color: var(--color-primary);
}
@media (max-width: 720px) {
  .progress { border: 0; gap: 6px; }
  .progress :deep(button) { border: 0; margin: 0; border-radius: 99px; padding-inline: 16px; }
  .progress :deep(button.selected), .progress :deep(button.selected:hover) { background: var(--color-primary-soft); color: var(--color-on-primary-soft); }
}
</style>
