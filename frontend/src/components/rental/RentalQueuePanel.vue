<script setup>
import { computed, ref } from 'vue'
import BaseButton from '@/components/common/BaseButton.vue'
import RentalPeriod from './RentalPeriod.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { useRentalQueue } from '@/composables/useRentalQueue'
import { t, te } from '@/i18n'
import { formatDateTime } from '@/utils/datetime'
import { formatMinutes } from '@/utils/duration'

// 시각 오픈 물품의 선착순 신청(RNT-09). 물품 상세에서 일반 대여(RentalForm) 자리에 들어간다.
const item = defineModel('item', { type: Object, required: true })
const { member, eligibilityError, dueAt, blocked, eligibleChecked, entry, phase, failedCode, secondsLeft, submitting, offline, submit } = useRentalQueue(item)

const rentalDays = ref(1)
const restriction = computed(() => {
  if (member.value?.status === 'SUSPENDED') return t('myInfo.suspended')
  if (member.value?.overdue) return t('myInfo.overdue')
  return ''
})

// 하루 넘게 남으면 '2일 3시간', 그 안이면 '03:12:45', 한 시간 안이면 '12:45'
const countdown = computed(() => {
  const left = secondsLeft.value
  if (left >= 86400) return formatMinutes(Math.floor(left / 60))
  const parts = [Math.floor(left / 3600), Math.floor(left / 60) % 60, left % 60]
  return (parts[0] ? parts : parts.slice(1)).map((n) => String(n).padStart(2, '0')).join(':')
})

// 물품이 아니라 회원 때문에 신청하지 못한 경우. 나머지 실패는 마감으로 보여 준다.
const MEMBER_REASONS = ['QUEUED_RENTAL_EXISTS', 'OVERDUE_RENTAL_EXISTS', 'MEMBER_NOT_RENTABLE']
const ITEM_REASONS = ['ITEM_ALREADY_RENTED', 'ITEM_NOT_AVAILABLE', 'ACTIVE_RENTAL_EXISTS', 'ITEM_NOT_FOUND']

function reasonText(code) {
  if (te(`queue.reason.${code}`, 'ko')) return t(`queue.reason.${code}`)
  return te(`error.${code}`, 'ko') ? t(`error.${code}`) : t('error.UNKNOWN_ERROR')
}

// 신청 버튼 위에 보이는 안내. 물품이 반납돼 다시 열렸으면 지난번 마감은 말하지 않는다.
const notice = computed(() => {
  const code = failedCode.value
  if (!code || ITEM_REASONS.includes(code)) return ''
  if (code === 'QUEUED_RENTAL_EXISTS' && blocked.value) return ''
  if (restriction.value && MEMBER_REASONS.includes(code)) return ''
  return reasonText(code)
})

const closed = computed(() => {
  if (MEMBER_REASONS.includes(failedCode.value)) {
    return { title: t('queue.failedTitle'), text: reasonText(failedCode.value) }
  }
  return item.value.status === 'RENTED'
    ? { title: t('queue.closedTitle'), text: t('queue.closedText') }
    : { title: t('queue.unavailableTitle'), text: t('queue.unavailableText') }
})
</script>

<template>
  <section class="queue" :aria-label="$t('queue.title')">
    <!-- 열리는 순간 버튼이 움직이면 잘못 누르므로 오픈 전과 후의 배치를 같게 하고, 안내는 버튼 아래에 둔다 -->
    <template v-if="phase === 'before' || phase === 'ready'">
      <p class="open-at">{{ $t('queue.openAt', { date: formatDateTime(item.availableFrom) }) }}</p>
      <div class="countdown">
        <template v-if="phase === 'before'">
          <span>{{ $t('queue.timeLeft') }}</span>
          <strong role="timer">{{ countdown }}</strong>
        </template>
        <b v-else class="open-badge">{{ $t('ui.open') }}</b>
      </div>
      <RentalPeriod v-model="rentalDays" :available-from="item.availableFrom" :disabled="submitting" />
      <p class="small">{{ $t('ui.limit') }}</p>
      <BaseButton
        class="apply"
        variant="primary"
        block
        :disabled="phase === 'before' || !!restriction || blocked || !eligibleChecked || offline"
        :loading="submitting"
        @click="submit(rentalDays)"
      >
        {{ phase === 'before' ? $t('queue.notOpen') : $t('ui.apply', { period: $t('unit.days', rentalDays) }) }}
      </BaseButton>
      <NoticeBox v-if="restriction" tone="warning">{{ restriction }}</NoticeBox>
      <NoticeBox v-if="eligibilityError" tone="warning">{{ $t('ui.checkError') }}</NoticeBox>
      <template v-if="blocked">
        <NoticeBox tone="warning">{{ $t('ui.blocked') }}</NoticeBox>
        <BaseButton :to="{ name: 'rentals' }" block>{{ $t('myInfo.toRentals') }}</BaseButton>
      </template>
    </template>

    <!-- 안쪽 내용이 바뀌면 스크린리더가 읽는다 -->
    <div role="status">
      <p v-if="phase === 'loading'" class="muted">{{ $t('common.loading') }}</p>

      <div v-else-if="phase === 'waiting'" class="result waiting">
        <span class="spinner" aria-hidden="true"></span>
        <strong>{{ $t('queue.waitingTitle') }}</strong>
        <p>
          {{ entry.waitingAhead ? $t('queue.waitingAhead', entry.waitingAhead) : $t('queue.waitingNext') }}
        </p>
        <p class="small">{{ $t('queue.waitingKept') }}</p>
      </div>

      <div v-else-if="phase === 'success'" class="result success">
        <span class="mark" aria-hidden="true">✓</span>
        <strong>{{ $t('queue.successTitle') }}</strong>
        <p v-if="dueAt">{{ $t('rental.dueAt') }} <b>{{ formatDateTime(dueAt) }}</b></p>
        <p v-else>{{ $t('queue.successText', { date: formatDateTime(entry.processedAt) }) }}</p>
      </div>

      <div v-else-if="phase === 'closed'" class="result closed">
        <strong>{{ closed.title }}</strong>
        <p>{{ closed.text }}</p>
      </div>

      <NoticeBox v-else-if="notice && !offline" tone="warning">{{ notice }}</NoticeBox>
    </div>

    <NoticeBox v-if="offline" tone="danger">{{ $t('queue.offline') }}</NoticeBox>

    <BaseButton
      v-if="phase === 'success' && entry?.rentalId"
      variant="primary"
      block
      :to="{ name: 'rental-detail', params: { id: entry.rentalId } }"
    >
      {{ $t('queue.viewRental') }}
    </BaseButton>
  </section>
</template>

<style scoped>
.queue {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.open-at {
  font-weight: 600;
}

.countdown {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 60px;
  padding: 10px 17px;
  border-radius: var(--radius);
  background: var(--color-info-soft);
  color: var(--color-info);
}

.countdown strong {
  font-size: 28px;
  font-variant-numeric: tabular-nums; /* 숫자가 바뀔 때 폭이 흔들리지 않게 */
  line-height: 1.3;
}

/* 오픈 순간에 엄지로 누르는 버튼이라 다른 버튼보다 크다 */
.apply {
  min-height: 60px;
  font-size: 18px;
  font-weight: 700;
  border-radius: 99px;
  touch-action: manipulation; /* 연달아 눌러도 화면이 확대되지 않게 */
}

/* 안내가 없을 때 .queue의 간격이 한 번 더 생기지 않게 한다 */
[role='status']:empty {
  display: none;
}

.result {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 24px 18px;
  border-radius: var(--radius-lg);
  text-align: center;
}

.result strong {
  font-size: 24px;
  line-height: 1.35;
}

.waiting {
  background: var(--color-info-soft);
  color: var(--color-info);
}

.success {
  background: var(--color-surface-soft);
  color: var(--color-text);
}

.closed {
  background: var(--color-gray-soft);
  color: var(--color-gray);
}

.mark {
  color: var(--color-green);
  font-size: 34px;
  font-weight: 700;
  line-height: 1;
}

.small {
  font-size: 13px;
}

.spinner {
  width: 24px;
  height: 24px;
  margin-bottom: 6px;
  border: 3px solid var(--color-primary-soft);
  border-top-color: var(--color-primary);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

@container detail (max-width: 656px) {
  .queue {
    gap: 10px;
  }

  .countdown {
    min-height: 48px;
    padding: 6px 12px;
  }

  .countdown strong {
    font-size: 22px;
  }
}

.open-badge { padding: 6px 12px; color: var(--color-green); background: var(--color-green-soft); border-radius: 99px; }

</style>
