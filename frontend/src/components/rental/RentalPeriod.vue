<script setup>
import { computed, onUnmounted, ref } from 'vue'
import { formatDateTime, parseUtc } from '@/utils/datetime'
import { serverNow } from '@/utils/serverClock'

const days = defineModel({ type: Number, required: true })
const props = defineProps({
  availableFrom: { type: String, default: null },
  disabled: Boolean,
})

const MAX_RENTAL_DAYS = 7 // CreateRentalRequest
const DAY = 24 * 60 * 60 * 1000
const now = ref(serverNow())
const timer = setInterval(() => { now.value = serverNow() }, 10000)
onUnmounted(() => clearInterval(timer))

// 오픈 전에는 가장 빨리 빌릴 수 있는 시각을 기준으로 한다.
const expected = computed(() => {
  const opensAt = parseUtc(props.availableFrom)?.getTime()
  const start = Number.isFinite(opensAt) ? Math.max(now.value, opensAt) : now.value
  return formatDateTime(new Date(start + days.value * DAY))
})
</script>

<template>
  <fieldset class="period" :disabled="disabled">
    <legend>{{ $t('rental.days') }}</legend>
    <div class="days">
      <button v-for="n in MAX_RENTAL_DAYS" :key="n" type="button"
        :aria-pressed="days === n" @click="days = n">{{ $t('unit.days', n) }}</button>
    </div>
  </fieldset>
  <p class="estimate">{{ $t('rental.expectedDueAt') }} <strong>{{ expected }}</strong></p>
</template>

<style scoped>
.period { margin: 0; border: 0; padding: 0; min-width: 0; container-type: inline-size; }
legend { font-size: 14px; font-weight: 600; margin-bottom: 8px; }
.days { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 5px; }
.days button {
  min-height: 44px;
  padding: 4px 1px;
  font-size: 13px;
  background: var(--color-surface);
  color: var(--color-text);
  border: 1px solid var(--color-field);
  border-radius: 99px;
  cursor: pointer;
}
.days button[aria-pressed="true"] {
  background: var(--color-primary);
  border-color: var(--color-primary);
  color: var(--color-on-accent);
  font-weight: 700;
}
@container (width < 338px) {
  .days { grid-template-columns: repeat(4, minmax(0, 1fr)); }
}
@container (max-width: 390px) {
  .days:lang(en) { grid-template-columns: repeat(4, minmax(0, 1fr)); }
}
.estimate {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 4px;
  font-size: 14px;
  font-variant-numeric: tabular-nums;
}
</style>
