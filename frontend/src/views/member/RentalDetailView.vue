<script setup>
import { computed, ref, watch } from 'vue'
import { CAN_REQUEST_RENTAL, fetchRental } from '@/api/rentals'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import InfoList from '@/components/common/InfoList.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import ExampleDataNotice from '@/components/rental/ExampleDataNotice.vue'
import RentalBadges from '@/components/rental/RentalBadges.vue'
import ReturnRequestModal from '@/components/rental/ReturnRequestModal.vue'
import { useAsync } from '@/composables/useAsync'
import { t } from '@/i18n'
import { formatDateTime } from '@/utils/datetime'
import { withProgress } from '@/utils/rental'

const props = defineProps({
  id: { type: String, required: true }, // 주소의 /rentals/:id
})

const { data, loading, error, run } = useAsync(fetchRental)
const load = () => run(props.id)
watch(() => props.id, load, { immediate: true })

const rental = computed(() => data.value && withProgress(data.value))
const returning = ref(false)

// 처리된 신청의 제목(문구의 key)
const RESOLVED_LABELS = {
  COMPLETED: 'rental.returnedAt',
  REJECTED: 'rental.rejected',
  CANCELLED: 'rental.cancelled',
}

// 분실로 반려된 신청의 사유는 서버가 넣는 고정 문구(ItemService)라 번역해 보여 주고, 다른 사유는 그대로 둔다.
const reasonText = (reason) =>
  reason === t('rental.lostReason', {}, { locale: 'ko' }) ? t('rental.lostReason') : reason

// 대여 → 신청 → 처리 순서로 한 줄씩 만든다.
const history = computed(() => {
  const { rentedAt, returnHistory } = rental.value
  const steps = [{ title: t('rental.rented'), at: rentedAt, note: t('rental.rentedNote') }]
  for (const request of returnHistory) {
    steps.push({ title: t('rental.requested'), at: request.requestedAt, note: request.memberMessage })
    if (request.status !== 'PENDING') {
      steps.push({
        title: t(RESOLVED_LABELS[request.status]),
        at: request.resolvedAt,
        note: reasonText(request.publicReason),
      })
    }
  }
  return steps
})

function onRequested() {
  returning.value = false
  load()
}
</script>

<template>
  <div class="stack">
    <PageHeader :title="$t('page.rentalDetail')" :description="$t('rental.number', { id })">
      <BaseButton :to="{ name: 'rentals' }">{{ $t('common.backToList') }}</BaseButton>
    </PageHeader>
    <ExampleDataNotice />

    <AsyncState :loading="loading" :error="error" @retry="load">
      <div v-if="rental" class="stack">
        <RentalBadges :rental="rental" />
        <section class="card">
          <h2>{{ rental.itemName }}</h2>
          <InfoList
            :items="[
              { label: $t('item.managementCode'), value: rental.managementCode },
              { label: $t('rental.period'), value: $t('unit.days', rental.rentalDays) },
              { label: $t('rental.rentedAt'), value: formatDateTime(rental.rentedAt) },
              { label: $t('rental.dueAt'), value: formatDateTime(rental.dueAt) },
              { label: $t('rental.returnedAt'), value: formatDateTime(rental.returnedAt) },
            ]"
          />
        </section>
        <section class="card">
          <h3>{{ $t('rental.timeline') }}</h3>
          <ol>
            <li v-for="(step, index) in history" :key="index">
              <b>{{ step.title }}</b>
              <p class="muted">{{ formatDateTime(step.at) }}</p>
              <p v-if="step.note" class="note muted">{{ step.note }}</p>
            </li>
          </ol>
        </section>
        <div v-if="!rental.returnedAt && !rental.returnPending" class="actions">
          <BaseButton
            variant="primary"
            :disabled="!CAN_REQUEST_RENTAL"
            @click="returning = true"
          >
            {{ $t('rental.requestReturn') }}
          </BaseButton>
        </div>
      </div>
    </AsyncState>

    <ReturnRequestModal
      v-if="returning"
      :rental="rental"
      @close="returning = false"
      @requested="onRequested"
    />
  </div>
</template>

<style scoped>
h2 {
  margin-bottom: 14px;
  font-size: 19px;
}

h3 {
  margin-bottom: 16px;
  font-size: 15px;
}

ol {
  display: grid;
  gap: 18px;
  margin: 0;
  padding: 2px 0 2px 20px;
  border-left: 2px solid var(--color-mint-border);
  list-style: none;
}

li p {
  font-size: 13px;
}

.note {
  white-space: pre-line;
}
</style>
