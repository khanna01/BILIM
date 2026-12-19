<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchAdminRental } from '@/api/adminRentals'
import RentalStatusBadges from '@/components/admin/RentalStatusBadges.vue'
import ResultNotice from '@/components/admin/ResultNotice.vue'
import ReturnConfirmModal from '@/components/admin/ReturnConfirmModal.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import InfoList from '@/components/common/InfoList.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import { useAsync } from '@/composables/useAsync'
import { useAdminCountsStore } from '@/stores/adminCounts'
import { formatDateTime, parseUtc } from '@/utils/datetime'

const props = defineProps({ id: { type: String, required: true } })
const { data: rental, loading, error, run } = useAsync(fetchAdminRental)
const load = () => run(props.id)
const counts = useAdminCountsStore()
const confirming = ref(null) // 확인 창에 띄울 반납 신청
const message = ref('')

watch(
  () => props.id,
  () => {
    message.value = ''
    load()
  },
  { immediate: true },
)

function onChanged(text) {
  message.value = text
  load()
  counts.refresh()
}

// 완료된 대여가 늦었는지는 관리자 완료 시각이 아니라 인정 시각(신청 시각)으로 본다.
const returnedLate = computed(
  () =>
    rental.value.returnEffectiveAt !== null &&
    parseUtc(rental.value.returnEffectiveAt) > parseUtc(rental.value.dueAt),
)

const info = computed(() => [
  { label: '관리번호', value: rental.value.managementCode },
  { label: '선택 기간', value: `${rental.value.rentalDays}일` },
  { label: '대여 일시', value: formatDateTime(rental.value.rentedAt) },
  { label: '반납 기한', value: formatDateTime(rental.value.dueAt) },
  {
    label: '반납 인정',
    value: formatDateTime(rental.value.returnEffectiveAt) + (returnedLate.value ? ' (지연 반납)' : ''),
  },
  { label: '반납 완료', value: formatDateTime(rental.value.returnedAt) },
])

const RESOLVED = {
  COMPLETED: { title: '반납 완료', text: '관리자가 실물을 확인했습니다.' },
  REJECTED: { title: '반납 신청 반려' },
  CANCELLED: { title: '반납 신청 취소' },
}

// 대여 → 신청 → 처리 순서로 이어지는 기록
const timeline = computed(() => [
  { title: '대여 완료', text: '대여 기간과 반납 기한 확정', at: rental.value.rentedAt },
  ...rental.value.returnHistory.flatMap((request) => [
    {
      title: '반납 신청',
      text: request.memberMessage ? `회원 전달 사항: ${request.memberMessage}` : '',
      at: request.requestedAt,
    },
    ...(RESOLVED[request.status]
      ? [{ text: request.publicReason, ...RESOLVED[request.status], at: request.resolvedAt }]
      : []),
  ]),
])
</script>

<template>
  <div class="stack">
    <PageHeader
      title="대여 상세"
      :description="rental ? `대여번호 ${rental.rentalId} · ${rental.memberName}` : ''"
    >
      <BaseButton :to="{ name: 'admin-rentals' }">목록</BaseButton>
    </PageHeader>
    <ResultNotice :message="message" />

    <AsyncState :loading="loading" :error="error" @retry="load">
      <template v-if="rental">
        <RentalStatusBadges :rental="rental" />
        <section class="card stack">
          <h2>{{ rental.itemName }}</h2>
          <InfoList :items="info" />
          <p class="links">
            <RouterLink :to="{ name: 'admin-member-detail', params: { id: rental.memberId } }">
              대여자 {{ rental.memberName }} 보기
            </RouterLink>
            <RouterLink :to="{ name: 'admin-item-detail', params: { id: rental.itemId } }">
              물품 정보 보기
            </RouterLink>
          </p>
        </section>

        <section class="card stack">
          <h3>진행 기록</h3>
          <ol>
            <li v-for="(event, index) in timeline" :key="index">
              <b>{{ event.title }}</b>
              <p class="muted">{{ formatDateTime(event.at) }}</p>
              <p v-if="event.text" class="muted">{{ event.text }}</p>
            </li>
          </ol>
        </section>

        <section v-if="rental.adminNotes.length" class="card stack">
          <h3>관리자 메모</h3>
          <ul class="stack">
            <li v-for="(note, index) in rental.adminNotes" :key="index">
              <p class="note">{{ note.body }}</p>
              <p class="muted">{{ formatDateTime(note.createdAt) }}</p>
            </li>
          </ul>
          <p class="muted">회원에게 노출되지 않습니다.</p>
        </section>

        <div v-if="rental.pendingRequest" class="actions">
          <BaseButton variant="primary" @click="confirming = rental.pendingRequest">
            반납 신청 확인
          </BaseButton>
        </div>
      </template>
    </AsyncState>
    <ReturnConfirmModal v-model:request="confirming" @changed="onChanged" />
  </div>
</template>

<style scoped>
h2 {
  font-size: 20px;
}

h3 {
  font-size: 16px;
}

.links {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  color: var(--color-primary);
  font-size: 14px;
  text-decoration: underline;
}

ol {
  display: flex;
  flex-direction: column;
  gap: 18px;
  margin: 0;
  padding: 0 0 0 18px;
  border-left: 2px solid var(--color-mint-border);
  list-style: none;
}

ol p,
ul p:not(.note) {
  font-size: 13px;
}

.note {
  white-space: pre-wrap;
}
</style>
