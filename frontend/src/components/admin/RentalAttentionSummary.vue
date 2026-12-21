<script setup>
import { RouterLink } from 'vue-router'
import NoticeBox from '@/components/common/NoticeBox.vue'
import StatCard from '@/components/common/StatCard.vue'
import { formatDateTime } from '@/utils/datetime'

defineProps({
  summary: { type: Object, required: true },
  linked: Boolean,
})

const cards = [
  { type: 'OVERDUE', label: 'attention.overdue', key: 'overdueCount' },
  { type: 'DUE_SOON', label: 'status.rental.DUE_SOON', key: 'dueSoonCount' },
]
</script>

<template>
  <NoticeBox v-if="!summary.snapshotAt">{{ $t('attention.notRun') }}</NoticeBox>
  <div v-else class="summary">
    <p class="muted">
      {{ $t('attention.asOf', { time: formatDateTime(summary.snapshotAt), hours: summary.dueSoonHours }) }}
    </p>
    <div class="cards">
      <component
        :is="linked ? RouterLink : 'div'"
        v-for="card in cards"
        :key="card.type"
        :to="linked ? { name: 'admin-overdue', query: { tab: 'attention', type: card.type } } : undefined"
        :class="card.type === 'OVERDUE' ? 'late' : 'soon'"
      >
        <StatCard :label="$t(card.label)" :value="summary[card.key]" />
      </component>
    </div>
    <p class="muted">{{ $t('attention.notice') }}</p>
  </div>
</template>

<style scoped>
.summary {
  display: grid;
  gap: 12px;
  font-size: 14px;
}

.cards {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.cards > * {
  border-radius: var(--radius-lg);
}

/* 숫자 카드의 흰 바탕을 비워 아래의 빨강·주황 바탕이 보이게 한다 */
.cards .stat {
  background: none;
}

.late {
  color: var(--color-danger);
  background: var(--color-danger-soft);
}

.soon {
  color: var(--color-warning);
  background: var(--color-warning-soft);
}

a:hover {
  outline: 2px solid currentColor;
}
</style>
