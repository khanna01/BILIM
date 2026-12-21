<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { CAN_REQUEST_RENTAL, fetchMyRentals } from '@/api/rentals'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import ExampleDataNotice from '@/components/rental/ExampleDataNotice.vue'
import RentalBadges from '@/components/rental/RentalBadges.vue'
import RentalSummary from '@/components/rental/RentalSummary.vue'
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
const load = () => run({ progress: props.progress, page: props.page })
watch(props, load, { immediate: true })

const summaryKey = ref(0) // 값을 바꾸면 건수 카드를 새로 그려 다시 조회한다
const returning = ref(null) // 반납 신청 창에 띄운 대여

function onRequested() {
  returning.value = null
  load()
  summaryKey.value++
}
</script>

<template>
  <div class="stack">
    <PageHeader :title="$t('page.rentals')" :description="$t('rental.description')" />
    <ExampleDataNotice />
    <RentalSummary :key="summaryKey" />

    <FilterChips
      :label="$t('rental.filter')"
      :model-value="progress"
      :options="tabs"
      @update:model-value="router.push({ query: { progress: $event } })"
    />

    <AsyncState
      :loading="loading"
      :error="error"
      :empty="data?.items.length === 0"
      :empty-text="
        progress === 'RETURNED' ? $t('rental.emptyReturned') : $t('rental.emptyCurrent')
      "
      @retry="load"
    >
      <template #empty-action>
        <BaseButton size="sm" :to="{ name: 'items' }">{{ $t('rental.browse') }}</BaseButton>
      </template>
      <ul class="rentals">
        <li v-for="rental in data?.items" :key="rental.rentalId" class="card">
          <div>
            <RentalBadges :rental="rental" />
            <h2>
              {{ rental.itemName }} <small>{{ rental.managementCode }}</small>
            </h2>
            <p class="muted">
              <template v-if="rental.returnedAt">
                {{ $t('rental.returnedAt') }} {{ formatDateTime(rental.returnedAt) }}
              </template>
              <template v-else>{{ $t('rental.dueAt') }} {{ formatDateTime(rental.dueAt) }}</template>
            </p>
          </div>
          <div class="actions">
            <BaseButton
              :to="{ name: 'rental-detail', params: { id: rental.rentalId } }"
              :aria-label="$t('rental.detailOf', { name: rental.itemName })"
            >
              {{ $t('rental.detail') }}
            </BaseButton>
            <BaseButton
              v-if="!rental.returnedAt && !rental.returnPending"
              variant="primary"
              :disabled="!CAN_REQUEST_RENTAL"
              :aria-label="$t('rental.requestReturnOf', { name: rental.itemName })"
              @click="returning = rental"
            >
              {{ $t('rental.requestReturn') }}
            </BaseButton>
          </div>
        </li>
      </ul>
    </AsyncState>

    <BasePagination
      v-if="data && !error"
      :page="page"
      :size="data.size"
      :total="data.total"
      @update:page="router.push({ query: { progress, page: $event } })"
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
  display: grid;
  gap: 14px;
}

li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

h2 {
  margin: 10px 0 6px;
  font-size: 17px;
}

small {
  color: var(--color-muted);
  font-size: 13px;
}

li p {
  font-size: 14px;
}

@media (max-width: 720px) {
  li {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
