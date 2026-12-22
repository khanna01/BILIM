<script setup>
import { computed } from 'vue'

// <BasePagination v-model:page="page" :size="20" :total="57" />
const page = defineModel('page', { type: Number, required: true }) // 1부터 시작
const props = defineProps({
  size: { type: Number, required: true },
  total: { type: Number, required: true },
})

const VISIBLE_PAGES = 5
const pageCount = computed(() => Math.ceil(props.total / props.size) || 1)

// 현재 쪽이 가운데 오도록 최대 다섯 개를 보여 준다.
const pages = computed(() => {
  const lastStart = Math.max(1, pageCount.value - VISIBLE_PAGES + 1)
  const start = Math.min(Math.max(1, page.value - 2), lastStart)
  const length = Math.min(VISIBLE_PAGES, pageCount.value)
  return Array.from({ length }, (_, index) => start + index)
})
</script>

<template>
  <nav v-if="pageCount > 1" class="pagination" :aria-label="$t('common.pagination')">
    <button type="button" :disabled="page <= 1" @click="page--">
      {{ $t('common.previous') }}
    </button>
    <button
      v-for="number in pages"
      :key="number"
      type="button"
      :class="{ current: number === page }"
      :aria-current="number === page ? 'page' : undefined"
      @click="page = number"
    >
      {{ number }}
    </button>
    <button type="button" :disabled="page >= pageCount" @click="page++">
      {{ $t('common.next') }}
    </button>
  </nav>
</template>

<style scoped>
.pagination {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 4px;
}

button {
  min-width: 40px;
  min-height: 40px;
  padding: 0 10px;
  border: 0;
  border-radius: var(--radius);
  background: transparent;
  font-variant-numeric: tabular-nums;
  cursor: pointer;
  transition:
    background-color var(--ease),
    color var(--ease);
}

button:hover:not(:disabled, .current) {
  background: var(--color-chip);
}

button:disabled {
  color: var(--color-disabled);
  cursor: not-allowed;
}

.current {
  background: var(--color-ink);
  color: var(--color-on-ink);
  font-weight: 600;
}
</style>
