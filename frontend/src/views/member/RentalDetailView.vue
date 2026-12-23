<script setup>
import { computed, ref, watch } from 'vue'
import { fetchItem } from '@/api/items'
import { fetchRental } from '@/api/rentals'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BackToListButton from '@/components/common/BackToListButton.vue'
import InfoList from '@/components/common/InfoList.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import RentalBadges from '@/components/rental/RentalBadges.vue'
import ReturnRequestModal from '@/components/rental/ReturnRequestModal.vue'
import { useAsync } from '@/composables/useAsync'
import { locale, t } from '@/i18n'
import { serverNow } from '@/utils/serverClock'
import { formatDateTime, parseUtc } from '@/utils/datetime'

// 한국의 날짜 경계를 기준으로 오늘·내일을 표시한다.
function relativeDue(value) {
  const date = parseUtc(value)
  if (!date) return ''
  const day = ms => Math.floor((ms + 9 * 3600000) / 86400000)
  const offset = day(date.getTime()) - day(serverNow())
  const label = new Intl.RelativeTimeFormat(locale.value, { numeric: 'auto' }).format(offset, 'day')
  const time = new Intl.DateTimeFormat(locale.value, { timeZone: 'Asia/Seoul', timeStyle: 'short' }).format(date)
  return label + ' ' + time
}

const props = defineProps({
  id: { type: String, required: true }, // 주소의 /rentals/:id
})

const { data: rental, loading, error, run } = useAsync(fetchRental)
const load = () => run(props.id)
watch(() => props.id, load, { immediate: true })

// 물품이 비공개이거나 조회에 실패해도 대여 기록은 그대로 보여 준다.
const canViewItem = ref(false)
const translatedName = ref('')
watch([rental, locale], async ([detail], _, onCleanup) => {
  translatedName.value = ''
  canViewItem.value = false
  if (!detail?.itemId) return
  let active = true
  onCleanup(() => { active = false })
  try {
    const item = await fetchItem(detail.itemId)
    if (active && item?.id === detail.itemId && !['LOST', 'DISPOSED'].includes(item.status)) {
      translatedName.value = item.original ? item.name : ''
      canViewItem.value = true
    }
  } catch {
    // 물품명만 표시한다.
  }
})

const returning = ref(false)

// 반납이 끝나면 기한은 일반 정보로 남기고 실제 반납 시각을 강조한다.
const details = computed(() => {
  const { managementCode, rentalDays, rentedAt, dueAt, returnedAt } = rental.value
  const rows = [
    { label: t('item.managementCode'), value: managementCode },
    { label: t('rental.period'), value: t('unit.days', rentalDays) },
    { label: t('rental.rentedAt'), value: formatDateTime(rentedAt) },
  ]
  if (returnedAt) rows.push({ label: t('rental.dueAt'), value: formatDateTime(dueAt) })
  return rows
})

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
    <PageHeader class="rental-header" :title="$t('page.rentalDetail')" :description="$t('rental.number', { id })">
      <template #back>
        <BackToListButton :to="{ name: 'rentals' }">{{ $t('page.rentals') }}</BackToListButton>
      </template>
    </PageHeader>

    <AsyncState :loading="loading" :error="error" @retry="load">
      <div v-if="rental" class="stack">
        <div class="detail-columns">
          <section class="card">
            <div class="item-heading">
              <h2>
                <RouterLink
                  v-if="canViewItem"
                  class="shortcut"
                  :to="{ name: 'item-detail', params: { id: rental.itemId } }"
                  :aria-label="$t('itemList.detailOf', { name: translatedName || rental.itemName })"
                >
                  {{ translatedName || rental.itemName }}<span aria-hidden="true">&nbsp;↗</span>
                </RouterLink>
                <template v-else>{{ rental.itemName }}</template>
                <small v-if="translatedName">{{ $t('translation.snapshot') }} · {{ rental.itemName }}</small>
              </h2>
              <RentalBadges :rental="rental" />
            </div>
            <InfoList :items="details" />
            <dl class="deadline">
              <dt>{{ $t(rental.returnedAt ? 'rental.returnedAt' : 'rental.dueAt') }}</dt>
              <dd>
                <strong>{{ formatDateTime(rental.returnedAt || rental.dueAt) }}</strong>
                <small v-if="!rental.returnedAt">{{ relativeDue(rental.dueAt) }}</small>
              </dd>
            </dl>
          </section>
          <section class="card">
            <h3>{{ $t('rental.timeline') }}</h3>
            <ol class="timeline">
              <li
                v-for="(step, index) in history"
                :key="index"
                :class="{ current: index === history.length - 1 }"
              >
                <b>{{ step.title }}</b>
                <p class="timestamp muted">
                  <time :datetime="step.at">{{ formatDateTime(step.at) }}</time>
                </p>
                <p v-if="step.note" class="note muted">{{ step.note }}</p>
              </li>
            </ol>
            <div v-if="!rental.returnedAt && !rental.returnPending" class="actions">
              <BaseButton variant="primary" @click="returning = true">
                {{ $t('rental.requestReturn') }}
              </BaseButton>
            </div>
          </section>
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
h2 small {
  display: block;
  margin-top: 4px;
  font-size: 14px;
  font-weight: 400;
  color: var(--color-muted);
  overflow-wrap: anywhere;
}

h2 {
  font-size: 19px;
}

.shortcut span { color: var(--color-primary); }
.shortcut:hover, .shortcut:focus-visible { text-decoration: underline; }

h3 {
  margin-bottom: 16px;
  font-size: 15px;
}

.timeline {
  display: grid;
  gap: 0;
  margin: 0;
  padding: 2px 0;
  list-style: none;
}

.timeline li {
  position: relative;
  padding: 0 0 22px 26px;
}

.timeline li:last-child {
  padding-bottom: 0;
}

.timeline li::before {
  content: '';
  position: absolute;
  top: 6px;
  left: 0;
  width: 10px;
  height: 10px;
  border: 2px solid var(--color-field);
  border-radius: 50%;
  background: var(--color-surface);
  z-index: 1;
}

.timeline li:last-child > b {
  color: var(--color-primary);
}

.timeline li:not(:last-child)::after {
  content: '';
  position: absolute;
  top: 16px;
  bottom: -6px;
  left: 4px;
  width: 2px;
  background: var(--color-border);
}

.timeline li.current::before {
  border-color: var(--color-primary);
  background: var(--color-primary);
  box-shadow: 0 0 0 3px var(--color-primary-soft);
}

.timeline b {
  font-size: 14px;
  font-weight: 600;
}

.timeline li p {
  margin-top: 2px;
  font-size: 13px;
}

.timestamp {
  font-variant-numeric: tabular-nums;
}

.note {
  margin-top: 4px;
  white-space: pre-line;
}

.rental-header :deep(h1),
.rental-header :deep(p) {
  display: inline-block;
}

.rental-header :deep(h1) {
  margin-inline-end: 8px;
}

.item-heading {
  display: flex;
  align-items: baseline;
  gap: 8px;
  flex-wrap: wrap;
}

.item-heading {
  justify-content: space-between;
  margin-bottom: 16px;
}

.deadline {
  display: grid;
  grid-template-columns: 110px 1fr;
  gap: 12px;
  margin-top: 8px;
  font-size: 14px;
}

.deadline dt {
  color: var(--color-muted);
}

.deadline small {
  display: block;
  font-size: 13px;
  color: var(--color-primary);
}

.actions {
  margin-top: 16px;
}

@media (max-width: 720px) {
  .rental-header {
    align-items: flex-start;
    min-height: 48px;
    gap: 8px;
  }

  .rental-header :deep(h1) {
    display: block;
  }

  .actions :deep(.button) {
    width: 100%;
  }
}
</style>
