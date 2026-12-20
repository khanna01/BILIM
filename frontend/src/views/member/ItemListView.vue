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
import { CATEGORIES, categoryLabel } from '@/constants/categories'
import { MEMBER_ITEM_STATUSES, STATUS } from '@/constants/status'
import { t } from '@/i18n'
import { formatDateTime, parseUtc } from '@/utils/datetime'

// 검색 조건은 주소(?keyword=…&status=…)에서 온다. memberRoutes.js가 props로 넘겨 준다.
const props = defineProps({
  keyword: { type: String, required: true },
  status: { type: String, required: true },
  category: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()

const categoryOptions = computed(() => [
  { value: '', label: t('common.all') },
  ...CATEGORIES.map((name) => ({ value: name, label: categoryLabel(name) })),
])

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

// 정해진 시각에 선착순으로 열리는 물품인데 아직 열리지 않았다.
const isUpcoming = (item) => parseUtc(item.availableFrom) > Date.now()

const hasFilter = computed(() => Boolean(props.keyword || props.status || props.category))
const emptyText = computed(() => {
  if (data.value?.total > 0) return t('item.emptyPage') // 마지막 쪽을 넘은 주소
  return hasFilter.value ? t('item.emptyFiltered') : t('item.emptyAll')
})
</script>

<template>
  <div class="stack">
    <PageHeader
      :title="$t('itemList.title')"
      :description="$t('itemList.description')"
    />
    <ExampleDataNotice />
    <RentalSummary tinted />

    <SearchBar
      v-model="keywordInput"
      :placeholder="$t('item.name')"
      @search="changeFilter()"
    >
      <select
        class="input"
        :aria-label="$t('itemList.status')"
        :value="status"
        @change="changeFilter({ status: $event.target.value })"
      >
        <option value="">{{ $t('common.all') }}</option>
        <option v-for="value in MEMBER_ITEM_STATUSES" :key="value" :value="value">
          {{ STATUS.item[value].label }}
        </option>
      </select>
    </SearchBar>

    <FilterChips
      :label="$t('item.category')"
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
        <BaseButton size="sm" :to="{ name: 'items' }">{{ $t('itemList.clearFilter') }}</BaseButton>
      </template>
      <ul class="items">
        <li v-for="item in data?.items" :key="item.id">
          <ItemPicture :item="item" />
          <div class="body">
            <h2>{{ item.name }}</h2>
            <p class="muted">{{ item.managementCode }}</p>
            <p class="category muted">{{ categoryLabel(item.categoryName) }}</p>
            <p v-if="isUpcoming(item)" class="open-at">
              {{ $t('queue.openAt', { date: formatDateTime(item.availableFrom) }) }}
            </p>
            <BaseButton
              class="detail-link"
              block
              :to="{ name: 'item-detail', params: { id: item.id } }"
              :aria-label="$t('itemList.detailOf', { name: item.name })"
            >
              {{ $t('itemList.detail') }}
            </BaseButton>
          </div>
        </li>
      </ul>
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

.open-at {
  margin: -10px 0 14px;
  color: var(--color-primary);
  font-weight: 600;
}

/* 위 내용의 길이가 달라도 버튼이 카드 맨 아래에 놓이게 한다 */
.detail-link {
  margin-top: auto;
}
</style>
