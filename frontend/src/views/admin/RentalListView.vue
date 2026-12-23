<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchAdminRentals } from '@/api/adminRentals'
import RentalTable from '@/components/admin/RentalTable.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import SearchBar from '@/components/common/SearchBar.vue'
import { useAsync } from '@/composables/useAsync'
import { t } from '@/i18n'
import { compactQuery } from '@/utils/query'

// 검색 조건은 주소에서 온다. adminRoutes.js가 props로 넘겨 준다.
const props = defineProps({
  keyword: { type: String, required: true },
  progress: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()

const progressOptions = computed(() => [
  { value: '', label: t('common.all') },
  { value: 'UNRETURNED', label: t('adminTable.unreturned') },
  { value: 'RETURNED', label: t('status.rental.RETURNED') },
])

const { data, loading, error, run } = useAsync(fetchAdminRentals)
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

// 조건을 바꾸면 1쪽부터 다시 본다.
function changeFilter(changes = {}) {
  router.push({
    query: compactQuery({ keyword: keywordInput.value, progress: props.progress, ...changes }),
  })
}

const emptyText = computed(() =>
  data.value?.total > 0
    ? t('adminTable.emptyPage')
    : props.keyword || props.progress
      ? t('adminTable.emptyFiltered')
      : t('adminTable.emptyAll'),
)
</script>

<template>
  <div class="stack">
    <PageHeader :title="$t('page.adminRentals')" :description="$t('adminRental.description')" />
    <SearchBar
      class="loan-search"
      v-model="keywordInput"
      :placeholder="$t('adminRental.keyword')"
      @search="changeFilter()"
    />
    <FilterChips
      :label="$t('adminTable.rentalType')"
      :model-value="progress"
      :options="progressOptions"
      @update:model-value="changeFilter({ progress: $event })"
    />
    <AsyncState
      :loading="loading"
      :error="error"
      :empty="data?.items.length === 0"
      :empty-text="emptyText"
      @retry="load"
    >
      <RentalTable :returned="progress === 'RETURNED'" :rentals="data?.items ?? []" />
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
/* 이 화면은 검색창 뒤에 선택란이 없어 작은 화면에서도 버튼을 바로 옆에 둔다. */
@media (max-width: 720px) {
  .loan-search :deep(input) {
    flex: 1 1 0;
    min-width: 0;
  }
}
</style>
