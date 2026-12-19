<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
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
import { UNCATEGORIZED } from '@/constants/categories'
import { STATUS } from '@/constants/status'
import { compactQuery } from '@/utils/query'

const props = defineProps({
  keyword: { type: String, required: true },
  status: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()

const columns = [
  { key: 'item', label: '물품 / 관리번호' },
  { key: 'categoryName', label: '분류' },
  { key: 'status', label: '상태' },
  { key: 'action', label: '관리' },
]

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
    ? '이 쪽에는 물품이 없습니다.'
    : props.keyword || props.status
      ? '조건에 맞는 물품이 없습니다.'
      : '등록된 물품이 없습니다.',
)
</script>

<template>
  <div class="stack">
    <PageHeader title="물품 관리" description="개별 실물을 관리번호로 구분해 관리합니다.">
      <BaseButton variant="primary" :to="{ name: 'admin-item-new' }">물품 등록</BaseButton>
    </PageHeader>
    <SearchBar v-model="keywordInput" placeholder="물품명 또는 관리번호" @search="changeFilter()">
      <select
        class="input"
        aria-label="물품 상태"
        :value="status"
        @change="changeFilter({ status: $event.target.value })"
      >
        <option value="">전체</option>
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
        <template #cell-item="{ row }"><ItemCell :name="row.name" :code="row.managementCode" /></template>
        <template #cell-categoryName="{ row }">{{ row.categoryName ?? UNCATEGORIZED }}</template>
        <template #cell-status="{ row }"><StatusBadge kind="item" :value="row.status" /></template>
        <template #cell-action="{ row }">
          <BaseButton
            size="sm"
            :to="{ name: 'admin-item-detail', params: { id: row.id } }"
            :aria-label="`${row.name} 상세·수정`"
          >
            상세·수정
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
