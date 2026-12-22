<script setup>
import BaseButton from '@/components/common/BaseButton.vue'
import { formatDateTime } from '@/utils/datetime'

defineProps({
  rentalId: Number,
  dueAt: String,
  processedAt: String, // 선착순 접수 직후 기한을 아직 못 읽은 경우
})
</script>

<template>
  <div class="confirmation">
    <div class="result success">
      <span class="mark" aria-hidden="true">✓</span>
      <strong>{{ $t('queue.successTitle') }}</strong>
      <p v-if="dueAt">{{ $t('rental.dueAt') }} <b>{{ formatDateTime(dueAt) }}</b></p>
      <p v-else-if="processedAt">{{ $t('queue.successText', { date: formatDateTime(processedAt) }) }}</p>
    </div>
    <BaseButton v-if="rentalId" variant="primary" block :to="{ name: 'rental-detail', params: { id: rentalId } }">
      {{ $t('queue.viewRental') }}
    </BaseButton>
  </div>
</template>

<style scoped>
.confirmation {
  display: grid;
  gap: 14px;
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

.success {
  background: var(--color-surface-soft);
  color: var(--color-text);
}

.mark {
  color: var(--color-green);
  font-size: 34px;
  font-weight: 700;
  line-height: 1;
}

@container detail (max-width: 656px) {
  .confirmation { gap: 10px; }
}
</style>
