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
        <span v-if="linked" aria-hidden="true">›</span>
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
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-right: 14px;
  border-radius: var(--radius-lg);
  background: var(--color-surface-soft);
  transition: background-color var(--ease);
}

.cards .stat {
  align-self: stretch;
  padding-right: 0;
  border: 0;
  background: none;
  box-shadow: none;
  overflow-wrap: anywhere;
}

.cards span {
  font-size: 24px;
  color: var(--color-muted);
}

.cards .late {
  color: var(--color-danger);
  background: var(--color-danger-soft);
}

.cards .soon {
  color: var(--color-on-primary-soft);
  background: var(--color-primary-soft);
}

.cards a:hover {
  box-shadow: inset 0 0 0 1px var(--color-primary);
}
</style>
