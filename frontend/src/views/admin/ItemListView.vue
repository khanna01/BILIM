<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { fetchAdminItems } from '@/api/adminItems'
import ItemCell from '@/components/admin/ItemCell.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import SearchBar from '@/components/common/SearchBar.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { useAsync } from '@/composables/useAsync'
import { categoryLabel } from '@/constants/categories'
import { STATUS } from '@/constants/status'
import { t } from '@/i18n'
import { compactQuery } from '@/utils/query'

const props = defineProps({
  keyword: { type: String, required: true },
  status: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()

const columns = computed(() => [
  { key: 'item', label: t('adminItem.itemAndCode') },
  { key: 'categoryName', label: t('item.category') },
  { key: 'status', label: t('adminTable.status') },
  { key: 'action', label: t('adminTable.manage'), width: '1%' },
])

const { data, loading, error, run } = useAsync(fetchAdminItems)
const load = () => run({ ...props })
const keywordInput = ref('')

watch(
  props,
  () => {
    keywordInput.value = props.keyword
    load()
  },
  { immediate: true },
)

function changeFilter(changes = {}) {
  router.push({
    query: compactQuery({ keyword: keywordInput.value, status: props.status, ...changes }),
  })
}

const emptyText = computed(() =>
  data.value?.total > 0
    ? t('item.emptyPage')
    : props.keyword || props.status
      ? t('item.emptyFiltered')
      : t('item.emptyAll'),
)
</script>

<template>
  <div class="stack">
    <PageHeader :title="$t('page.adminItems')" :description="$t('adminItem.listDescription')">
      <BaseButton variant="primary" :to="{ name: 'admin-item-new' }">
        {{ $t('page.adminItemNew') }}
      </BaseButton>
    </PageHeader>
    <SearchBar v-model="keywordInput" :placeholder="$t('adminItem.keyword')" @search="changeFilter()">
      <select
        class="input"
        :aria-label="$t('adminItem.status')"
        :value="status"
        @change="changeFilter({ status: $event.target.value })"
      >
        <option value="">{{ $t('common.all') }}</option>
        <option v-for="({ label }, value) in STATUS.item" :key="value" :value="value">
          {{ label }}
        </option>
      </select>
    </SearchBar>
    <AsyncState
      :loading="loading"
      :error="error"
      :empty="data?.items.length === 0"
      :empty-text="emptyText"
      @retry="load"
    >
      <BaseTable :columns="columns" :rows="data?.items ?? []">
        <template #cell-item="{ row }">
          <RouterLink
            :to="{ name: 'admin-item-detail', params: { id: row.id } }"
            class="row-link"
          >
            <ItemCell :name="row.name" :code="row.managementCode" />
          </RouterLink>
        </template>
        <template #cell-categoryName="{ row }">{{ categoryLabel(row.categoryName) }}</template>
        <template #cell-status="{ row }"><StatusBadge kind="item" :value="row.status" /></template>
        <template #cell-action="{ row }">
          <BaseButton
            variant="ghost"
            size="sm"
            :to="{ name: 'admin-item-detail', params: { id: row.id } }"
            :aria-label="$t('adminItem.editOf', { name: row.name })"
          >
            {{ $t('adminItem.edit') }}
          </BaseButton>
        </template>
      </BaseTable>
    </AsyncState>
    <BasePagination
      v-if="data && !error"
      :page="page"
      :size="data.size"
      :total="data.total"
      @update:page="router.push({ query: { ...$route.query, page: $event } })"
    />
  </div>
</template>

<style scoped>
.row-link {
  display: inline-block;
  border-radius: var(--radius-sm);
  transition: color var(--ease);
}

.row-link:hover :deep(b),
.row-link:focus-visible :deep(b) {
  color: var(--color-primary);
  text-decoration: underline;
  text-underline-offset: 3px;
}
</style>
