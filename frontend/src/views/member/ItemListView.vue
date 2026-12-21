<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { fetchItems } from '@/api/items'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import SearchBar from '@/components/common/SearchBar.vue'
import ItemPicture from '@/components/item/ItemPicture.vue'
import ItemStatusText from '@/components/item/ItemStatusText.vue'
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

    <!-- 넓은 화면은 왼쪽 기둥과 물품, 좁은 화면은 위에서부터 차례로 놓는다 -->
    <div class="browse">
      <div class="side">
        <RentalSummary class="summary" plain />
        <SearchBar
          v-model="keywordInput"
          class="search"
          primary
          :placeholder="$t('item.name')"
          @search="changeFilter()"
        >
          <select
            class="input"
            :aria-label="$t('itemList.status')"
            :value="status"
            @change="changeFilter({ status: $event.target.value })"
          >
            <option value="">{{ $t('itemList.allStatuses') }}</option>
            <option v-for="value in MEMBER_ITEM_STATUSES" :key="value" :value="value">
              {{ STATUS.item[value].label }}
            </option>
          </select>
        </SearchBar>
        <FilterChips
          class="categories"
          :label="$t('item.category')"
          :model-value="category"
          :options="categoryOptions"
          @update:model-value="changeFilter({ category: $event })"
        />
      </div>

      <div class="stack results">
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
            <li
              v-for="item in data?.items"
              :key="item.id"
              :class="{ unavailable: item.status !== 'AVAILABLE' }"
            >
              <!-- 첫 번째 사진이 대표 사진이다 -->
              <ItemPicture class="picture" :item="item" :url="item.images?.[0]?.url">
                <span class="code-label">{{ item.managementCode }}</span>
              </ItemPicture>
              <div class="body">
                <!-- 링크를 카드 전체로 넓혀 어디를 눌러도 상세로 간다 -->
                <h2>
                  <RouterLink
                    :to="{ name: 'item-detail', params: { id: item.id } }"
                    :aria-label="$t('itemList.detailOf', { name: item.name })"
                  >
                    {{ item.name }}
                  </RouterLink>
                </h2>
                <p class="category">
                  {{ categoryLabel(item.categoryName) }}<span class="code"> · {{ item.managementCode }}</span>
                </p>
                <ItemStatusText class="status" :value="item.status" />
                <p v-if="isUpcoming(item)" class="open-at">
                  {{ $t('queue.openAt', { date: formatDateTime(item.availableFrom) }) }}
                </p>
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
    </div>
  </div>
</template>

<style scoped>
.browse {
  display: grid;
  grid-template-columns: 236px minmax(0, 1fr);
  align-items: start;
  gap: 32px 52px;
  margin-top: 12px;
}

.side {
  position: sticky;
  top: 24px;
  display: grid;
  gap: 24px;
}

.search {
  flex-wrap: wrap;
}

.search > :deep(input) {
  flex: 1 0 100%;
}

.search > select {
  flex: 1;
}

.categories {
  flex-direction: column;
  gap: 0;
}

.categories :deep(button) {
  min-height: 36px;
  padding: 2px 0 2px 14px;
  border-bottom: 0;
  border-left: 2px solid var(--color-border);
  text-align: left;
}

.categories :deep(button.selected) {
  border-left-color: var(--color-primary);
  color: var(--color-primary);
}

/* 내 대여 건수는 찾는 일보다 덜 급해 기둥 맨 아래에 둔다 */
.summary {
  order: 1;
  grid-template-columns: 1fr;
  gap: 6px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.items {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 34px 22px;
}

li {
  position: relative;
}

.picture {
  aspect-ratio: 4 / 3;
  border-radius: 6px;
}

.unavailable .picture :deep(:is(img, svg)) {
  opacity: 0.45;
}

/* 실제 물품에 붙은 관리번호 스티커처럼 보인다 */
.code-label {
  position: absolute;
  bottom: 10px;
  left: 10px;
  padding: 1px 7px;
  border: 1.5px solid light-dark(#201b25, #62586f);
  border-radius: 3px;
  background: light-dark(#ffffff, rgb(18 16 22 / 86%));
  color: var(--color-text);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.45;
}

.code {
  display: none;
}

.body {
  display: grid;
  gap: 2px;
  padding-top: 10px;
  font-size: 15px;
}

h2 {
  font-size: 17px;
  font-weight: 600;
}

h2 a::after {
  content: '';
  position: absolute;
  inset: 0;
}

h2 a:focus-visible {
  outline: none;
}

h2 a:focus-visible::after {
  outline: 2px solid var(--color-primary);
  outline-offset: 4px;
}

li:hover h2 {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.category {
  color: var(--color-muted);
}

.open-at {
  color: var(--color-primary);
  font-weight: 600;
}

@media (max-width: 1000px) {
  .items {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .browse {
    display: block;
    margin-top: 0;
  }

  .side {
    position: static;
    grid-template-columns: minmax(0, 1fr);
    gap: 12px;
    margin-bottom: 12px;
  }

  .summary {
    order: 0;
    grid-template-columns: repeat(3, 1fr);
    padding: 14px 12px;
    border: 0;
    border-radius: var(--radius-lg);
    background: var(--color-surface);
    box-shadow: 0 0 0 1px var(--color-panel-line);
  }

  /* 입력칸·상태·버튼을 알약 하나로 묶는다 */
  .search {
    flex-wrap: nowrap;
    gap: 0;
    padding: 5px;
    border-radius: 99px;
    background: var(--color-surface);
    box-shadow: 0 0 0 1px var(--color-panel-line);
  }

  .search > :deep(.input) {
    min-height: 44px;
    border: 0;
    background-color: transparent;
  }

  .search > :deep(input) {
    flex: 1 1 0;
    min-width: 0;
    padding-inline: 14px 4px;
    border-radius: 99px;
  }

  .search > select.input {
    flex: none;
    width: 120px;
    padding-inline: 12px 26px;
    border-left: 1px solid var(--color-border);
    border-radius: 0;
  }

  .search > :deep(.button) {
    min-height: 44px;
    border-radius: 99px;
  }

  /* 한 줄로 두고 옆으로 민다. 오른쪽 끝을 흐리게 해 더 있다는 것을 알린다 */
  .categories {
    flex-flow: row nowrap;
    gap: 8px;
    margin-inline: -16px;
    padding: 4px 44px 4px 16px;
    overflow-x: auto;
    mask-image: linear-gradient(90deg, #000 calc(100% - 44px), transparent);
    scrollbar-width: none;
  }

  .categories :deep(button) {
    flex: none;
    padding: 6px 16px;
    border: 0;
  }

  .categories :deep(button.selected) {
    color: var(--color-on-ink);
  }

  .items {
    display: block;
    padding: 4px 16px;
    border-radius: var(--radius-lg);
    background: var(--color-surface);
    box-shadow: 0 0 0 1px var(--color-panel-line);
  }

  li {
    display: flex;
    gap: 14px;
    padding: 14px 0;
  }

  li + li {
    border-top: 1px solid var(--color-border);
  }

  .picture {
    flex: none;
    align-self: flex-start;
    width: 104px;
    aspect-ratio: 1;
    border-radius: 12px;
  }

  .picture :deep(svg) {
    max-width: 60%;
    height: auto;
  }

  .code-label {
    display: none;
  }

  .code {
    display: inline;
    white-space: nowrap;
  }

  .body {
    align-content: start;
    padding-top: 4px;
  }

  h2 {
    font-size: 16px;
    font-weight: 400;
  }

  .category {
    font-size: 13px;
  }

  .status {
    margin-top: 4px;
    font-size: 16px;
  }
}
</style>
