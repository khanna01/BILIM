<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchAdminRental } from '@/api/adminRentals'
import RentalStatusBadges from '@/components/admin/RentalStatusBadges.vue'
import ResultNotice from '@/components/admin/ResultNotice.vue'
import ReturnConfirmModal from '@/components/admin/ReturnConfirmModal.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BackToListButton from '@/components/common/BackToListButton.vue'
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
      :description="rental ? $t('rental.number', { id: rental.rentalId }) : ''"
    >
      <template #back>
        <BackToListButton :to="{ name: 'admin-rentals' }">{{ $t('page.adminRentals') }}</BackToListButton>
      </template>
    </PageHeader>
    <ResultNotice :message="message" />

    <AsyncState :loading="loading" :error="error" @retry="load">
      <template v-if="rental">
        <div class="detail-columns">
          <section class="card stack">
            <div class="item-heading">
              <h2>{{ rental.itemName }}</h2>
              <RentalStatusBadges :rental="rental" />
            </div>
            <p class="links">
              <RouterLink :to="{ name: 'admin-member-detail', params: { id: rental.memberId } }">
                {{ $t('adminRental.viewMember', { name: rental.memberName }) }}
              </RouterLink>
              <RouterLink :to="{ name: 'admin-item-detail', params: { id: rental.itemId } }">
                {{ $t('adminRental.viewItem') }}
              </RouterLink>
            </p>
            <InfoList :items="info" />
          </section>

          <section class="card stack">
            <h3>{{ $t('adminRental.timeline') }}</h3>
            <ol class="timeline">
              <li v-for="(event, index) in timeline" :key="index">
                <b>{{ event.title }}</b>
                <p class="timestamp muted">{{ formatDateTime(event.at) }}</p>
                <p v-if="event.text" class="muted">{{ event.text }}</p>
              </li>
            </ol>
          </section>
        </div>
        <section v-if="rental.adminNotes.length" class="card stack">
          <h3>{{ $t('adminRental.notes') }}</h3>
          <ul class="stack">
            <li v-for="(note, index) in rental.adminNotes" :key="index">
              <p class="note">{{ note.body }}</p>
              <p class="timestamp muted">{{ formatDateTime(note.createdAt) }}</p>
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
.item-heading {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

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
  font-size: 14px;
}

.links a {
  color: var(--color-primary);
  font-weight: 500;
  text-decoration: underline;
  text-decoration-color: color-mix(in oklab, var(--color-primary) 45%, transparent);
  text-underline-offset: 3px;
  transition:
    color var(--ease),
    text-decoration-color var(--ease);
}

.links a:hover {
  color: var(--color-primary-dark);
  text-decoration-color: currentColor;
}

.timeline {
  display: flex;
  flex-direction: column;
  gap: 18px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.timeline li {
  position: relative;
  padding-left: 24px;
}

.timeline li::before {
  content: '';
  position: absolute;
  top: 7px;
  left: 0;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--color-field);
}

.timeline li:last-child::before {
  background: var(--color-primary);
  box-shadow: 0 0 0 3px var(--color-primary-soft);
}

.timeline li:last-child > b {
  color: var(--color-primary);
}

.timeline li:not(:last-child)::after {
  content: '';
  position: absolute;
  top: 17px;
  bottom: -18px;
  left: 4px;
  width: 2px;
  background: var(--color-border);
}

.timestamp {
  font-variant-numeric: tabular-nums;
}

.timeline p,
ul p:not(.note) {
  font-size: 13px;
}

.note {
  white-space: pre-wrap;
}
</style>
