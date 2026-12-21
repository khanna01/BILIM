<script setup>
import { computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchAttentionPage } from '@/api/adminRentals'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { useAsync } from '@/composables/useAsync'
import { t } from '@/i18n'
import { formatDateTime } from '@/utils/datetime'
import { compactQuery } from '@/utils/query'
import ItemCell from './ItemCell.vue'
import RentalAttentionSummary from './RentalAttentionSummary.vue'

const props = defineProps({
  type: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()
const { data, loading, error, run } = useAsync(fetchAttentionPage)
function load() {
  run({ ...props })
}
watch(props, load, { immediate: true })

function navigate(type, page) {
  router.push({ query: compactQuery({ tab: 'attention', type, page }) })
}

const filters = computed(() => [
  { value: '', label: t('common.all') },
  { value: 'OVERDUE', label: t('status.rental.OVERDUE') },
  { value: 'DUE_SOON', label: t('status.rental.DUE_SOON') },
])
const columns = computed(() => [
  { key: 'attentionType', label: t('attention.type') },
  { key: 'item', label: t('adminTable.item') },
  { key: 'memberName', label: t('adminTable.member') },
  { key: 'dueAt', label: t('adminTable.dueAt') },
  { key: 'action', label: t('adminTable.check') },
])
</script>

<template>
  <AsyncState :loading="loading" :error="error" @retry="load">
    <RentalAttentionSummary v-if="data" :summary="data.summary" />
    <template v-if="data?.snapshotAt">
      <FilterChips
        class="result-filter"
        variant="segmented"
        :label="$t('attention.type')"
        :model-value="type"
        :options="filters"
        @update:model-value="navigate($event)"
      />
      <AsyncState
        :empty="!data.items.length"
        :empty-text="data.total ? $t('adminOverdue.emptyPage') : $t('attention.empty')"
      >
        <BaseTable :columns="columns" :rows="data.items" row-key="rentalId">
          <template #cell-attentionType="{ row }">
            <StatusBadge kind="rental" :value="row.attentionType" />
          </template>
          <template #cell-item="{ row }">
            <ItemCell :name="row.itemName" :code="row.managementCode" />
          </template>
          <template #cell-dueAt="{ row }">{{ formatDateTime(row.dueAt) }}</template>
          <template #cell-action="{ row }">
            <BaseButton
              size="sm"
              :to="{ name: 'admin-rental-detail', params: { id: row.rentalId } }"
              :aria-label="$t('adminTable.rentalDetailOf', { name: row.itemName })"
            >
              {{ $t('adminTable.detail') }}
            </BaseButton>
          </template>
        </BaseTable>
      </AsyncState>
      <BasePagination
        :page="page"
        :size="data.size"
        :total="data.total"
        @update:page="navigate(type, $event)"
      />
    </template>
  </AsyncState>
</template>

<style scoped>
.result-filter {
  align-self: flex-start;
  max-width: 100%;
  overflow-x: auto;
}
</style>
