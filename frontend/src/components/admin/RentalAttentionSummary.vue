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
        :class="summary[card.key] > 0 && (card.type === 'OVERDUE' ? 'late' : 'soon')"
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
  display: block;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  transition:
    border-color var(--ease),
    background-color var(--ease),
    box-shadow var(--ease);
}

/* 숫자 카드 자체의 테두리·바탕을 비워 바깥의 옅은 강조 상자와 겹치지 않게 한다 */
.cards .stat {
  border: 0;
  background: none;
  box-shadow: none;
}

.late {
  color: var(--color-danger);
  border-color: color-mix(in oklab, var(--color-danger) 28%, var(--color-border));
  background: color-mix(in oklab, var(--color-danger-soft) 60%, var(--color-surface));
}

.soon {
  color: var(--color-warning);
  border-color: color-mix(in oklab, var(--color-warning) 28%, var(--color-border));
  background: color-mix(in oklab, var(--color-warning-soft) 60%, var(--color-surface));
}

a {
  cursor: pointer;
}

a.late:hover {
  border-color: color-mix(in oklab, var(--color-danger) 50%, var(--color-border));
  background: var(--color-danger-soft);
  box-shadow: var(--shadow-sm);
}

a.soon:hover {
  border-color: color-mix(in oklab, var(--color-warning) 50%, var(--color-border));
  background: var(--color-warning-soft);
  box-shadow: var(--shadow-sm);
}
</style>
