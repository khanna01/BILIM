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
import { t } from '@/i18n'
import { useAdminCountsStore } from '@/stores/adminCounts'
import { formatDateTime } from '@/utils/datetime'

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

const info = computed(() => [
  { label: t('item.managementCode'), value: rental.value.managementCode },
  { label: t('adminRental.period'), value: t('unit.days', rental.value.rentalDays) },
  { label: t('adminRental.rentedAt'), value: formatDateTime(rental.value.rentedAt) },
  { label: t('adminTable.dueAt'), value: formatDateTime(rental.value.dueAt) },
  { label: t('adminRental.returnEffectiveAt'), value: formatDateTime(rental.value.returnEffectiveAt) },
  { label: t('adminRental.returnedAt'), value: formatDateTime(rental.value.returnedAt) },
])

// 처리된 신청의 제목(문구의 key). 대기 중인 신청에는 없다.
const RESOLVED_TITLES = {
  COMPLETED: 'adminRental.returnedAt',
  REJECTED: 'adminRental.rejected',
  CANCELLED: 'adminRental.cancelled',
}

// 대여 → 신청 → 처리 순서로 이어지는 기록
const timeline = computed(() => [
  {
    title: t('adminRental.rented'),
    text: t('adminRental.rentedText'),
    at: rental.value.rentedAt,
  },
  ...rental.value.returnHistory.flatMap((request) => [
    {
      title: t('adminRental.requested'),
      text: request.memberMessage
        ? t('adminRental.memberMessage', { message: request.memberMessage })
        : '',
      at: request.requestedAt,
    },
    ...(RESOLVED_TITLES[request.status]
      ? [
          {
            title: t(RESOLVED_TITLES[request.status]),
            text:
              request.status === 'COMPLETED' ? t('adminRental.completedText') : request.publicReason,
            at: request.resolvedAt,
          },
        ]
      : []),
  ]),
])
</script>

<template>
  <div class="stack">
    <PageHeader
      :title="$t('page.rentalDetail')"
      :description="
        rental ? $t('adminRental.subtitle', { id: rental.rentalId, name: rental.memberName }) : ''
      "
    >
      <BaseButton :to="{ name: 'admin-rentals' }">{{ $t('common.backToList') }}</BaseButton>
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
              {{ $t('adminRental.viewMember', { name: rental.memberName }) }}
            </RouterLink>
            <RouterLink :to="{ name: 'admin-item-detail', params: { id: rental.itemId } }">
              {{ $t('adminRental.viewItem') }}
            </RouterLink>
          </p>
        </section>

        <section class="card stack">
          <h3>{{ $t('adminRental.timeline') }}</h3>
          <ol>
            <li v-for="(event, index) in timeline" :key="index">
              <b>{{ event.title }}</b>
              <p class="muted">{{ formatDateTime(event.at) }}</p>
              <p v-if="event.text" class="muted">{{ event.text }}</p>
            </li>
          </ol>
        </section>

        <section v-if="rental.adminNotes.length" class="card stack">
          <h3>{{ $t('adminRental.notes') }}</h3>
          <ul class="stack">
            <li v-for="(note, index) in rental.adminNotes" :key="index">
              <p class="note">{{ note.body }}</p>
              <p class="muted">{{ formatDateTime(note.createdAt) }}</p>
            </li>
          </ul>
          <p class="muted">{{ $t('adminRental.notesHint') }}</p>
        </section>

        <div v-if="rental.pendingRequest" class="actions">
          <BaseButton variant="primary" @click="confirming = rental.pendingRequest">
            {{ $t('adminReturn.confirmTitle') }}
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
