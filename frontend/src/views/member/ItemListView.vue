<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchItems } from '@/api/items'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import SearchBar from '@/components/common/SearchBar.vue'
import ItemPicture from '@/components/item/ItemPicture.vue'
import ExampleDataNotice from '@/components/rental/ExampleDataNotice.vue'
import RentalSummary from '@/components/rental/RentalSummary.vue'
import { useAsync } from '@/composables/useAsync'
import { CATEGORIES, UNCATEGORIZED } from '@/constants/categories'
import { MEMBER_ITEM_STATUSES, STATUS } from '@/constants/status'

// 검색 조건은 주소(?keyword=…&status=…)에서 온다. memberRoutes.js가 props로 넘겨 준다.
const props = defineProps({
  keyword: { type: String, required: true },
  status: { type: String, required: true },
  category: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()

const statusOptions = MEMBER_ITEM_STATUSES.map((value) => ({
  value,
  label: STATUS.item[value].label,
}))
const categoryOptions = [
  { value: '', label: '전체' },
  ...CATEGORIES.map((name) => ({ value: name, label: name })),
]

const { data, loading, error, run } = useAsync(fetchItems)

function load() {
  run({
    keyword: props.keyword,
    status: props.status,
    categoryName: props.category,
    page: props.page,
  })
}

// 입력 중인 검색어는 검색을 누르거나 다른 조건을 고를 때 주소에 반영된다.
const keywordInput = ref('')

watch(
  props,
  () => {
    keywordInput.value = props.keyword
    load()
  },
  { immediate: true },
)

// 조건을 바꾸면 1쪽부터 다시 본다. 빈 조건은 주소에서 뺀다.
function changeFilter(changes = {}) {
  const next = {
    keyword: keywordInput.value,
    status: props.status,
    category: props.category,
    ...changes,
  }
  const query = Object.fromEntries(Object.entries(next).filter(([, value]) => value))
  router.push({ query })
}

const hasFilter = computed(() => Boolean(props.keyword || props.status || props.category))
const emptyText = computed(() => {
  if (data.value?.total > 0) return '이 쪽에는 물품이 없습니다.' // 마지막 쪽을 넘은 주소
  return hasFilter.value ? '조건에 맞는 물품이 없습니다.' : '등록된 물품이 없습니다.'
})
</script>

<template>
  <div class="stack">
    <PageHeader
      title="필요한 물품을 찾아보세요"
      description="우리 공간의 물품을 함께 사용하고, 정해진 시간에 돌려주세요."
    />
    <ExampleDataNotice />
    <RentalSummary tinted />

    <SearchBar
      v-model="keywordInput"
      placeholder="물품명"
      @search="changeFilter()"
    >
      <select
        class="input"
        aria-label="대여 상태"
        :value="status"
        @change="changeFilter({ status: $event.target.value })"
      >
        <option value="">전체</option>
        <option v-for="option in statusOptions" :key="option.value" :value="option.value">
          {{ option.label }}
        </option>
      </select>
    </SearchBar>

    <FilterChips
      label="분류"
      :model-value="category"
      :options="categoryOptions"
      @update:model-value="changeFilter({ category: $event })"
    />

    <AsyncState
      :loading="loading"
      :error="error"
      :empty="data?.items.length === 0"
      :empty-text="emptyText"
      @retry="load"
    >
      <template v-if="hasFilter" #empty-action>
        <BaseButton size="sm" :to="{ name: 'items' }">조건 지우기</BaseButton>
      </template>
      <ul class="items">
        <li v-for="item in data?.items" :key="item.id">
          <ItemPicture :item="item" />
          <div class="body">
            <h2>{{ item.name }}</h2>
            <p class="muted">{{ item.managementCode }}</p>
            <p class="category muted">{{ item.categoryName ?? UNCATEGORIZED }}</p>
            <BaseButton
              class="detail-link"
              block
              :to="{ name: 'item-detail', params: { id: item.id } }"
              :aria-label="`${item.name} 상세 보기`"
            >
              상세 보기
            </BaseButton>
          </div>
        </li>
      </ul>
    </AsyncState>

    <BasePagination
      v-if="data"
      :page="page"
      :size="data.size"
      :total="data.total"
      @update:page="router.push({ query: { ...$route.query, page: $event } })"
    />
  </div>
</template>

<style scoped>
.items {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 16px;
}

li {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
}

.body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 4px;
  padding: 18px;
  font-size: 14px;
}

h2 {
  font-size: 17px;
}

.category {
  margin-bottom: 14px;
}

/* 위 내용의 길이가 달라도 버튼이 카드 맨 아래에 놓이게 한다 */
.detail-link {
  margin-top: auto;
}
</style>
