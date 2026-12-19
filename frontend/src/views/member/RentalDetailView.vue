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

const RESOLVED_LABELS = {
  COMPLETED: '반납 완료',
  REJECTED: '반납 신청 반려',
  CANCELLED: '반납 신청 취소',
}

// 대여 → 신청 → 처리 순서로 한 줄씩 만든다.
const history = computed(() => {
  const { rentedAt, returnHistory } = rental.value
  const steps = [{ title: '대여 완료', at: rentedAt, note: '대여 기간과 반납 기한 확정' }]
  for (const request of returnHistory) {
    steps.push({ title: '반납 신청', at: request.requestedAt, note: request.memberMessage })
    if (request.status !== 'PENDING') {
      steps.push({
        title: RESOLVED_LABELS[request.status],
        at: request.resolvedAt,
        note: request.publicReason,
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
    <PageHeader title="대여 상세" :description="`대여번호 ${id}`">
      <BaseButton :to="{ name: 'rentals' }">목록</BaseButton>
    </PageHeader>
    <ExampleDataNotice />

    <AsyncState :loading="loading" :error="error" @retry="load">
      <div v-if="rental" class="stack">
        <RentalBadges :rental="rental" />
        <section class="card">
          <h2>{{ rental.itemName }}</h2>
          <InfoList
            :items="[
              { label: '관리번호', value: rental.managementCode },
              { label: '선택 기간', value: `${rental.rentalDays}일` },
              { label: '대여 시각', value: formatDateTime(rental.rentedAt) },
              { label: '반납 기한', value: formatDateTime(rental.dueAt) },
              { label: '반납 완료', value: formatDateTime(rental.returnedAt) },
            ]"
          />
        </section>
        <section class="card">
          <h3>진행 기록</h3>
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
            반납 신청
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
