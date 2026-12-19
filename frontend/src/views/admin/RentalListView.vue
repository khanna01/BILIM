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
import { compactQuery } from '@/utils/query'

// 검색 조건은 주소에서 온다. adminRoutes.js가 props로 넘겨 준다.
const props = defineProps({
  keyword: { type: String, required: true },
  progress: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()

const progressOptions = [
  { value: '', label: '전체' },
  { value: 'UNRETURNED', label: '미반납' },
  { value: 'RETURNED', label: '반납 완료' },
]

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
    ? '이 쪽에는 대여가 없습니다.'
    : props.keyword || props.progress
      ? '조건에 맞는 대여가 없습니다.'
      : '아직 대여 기록이 없습니다.',
)
</script>

<template>
  <div class="stack">
    <PageHeader title="대여 관리" description="현재 대여와 과거 이용 기록을 확인하세요." />
    <SearchBar
      v-model="keywordInput"
      placeholder="회원명, 물품명 또는 관리번호"
      @search="changeFilter()"
    />
    <FilterChips
      label="대여 구분"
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
      <RentalTable :rentals="data?.items ?? []" />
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
