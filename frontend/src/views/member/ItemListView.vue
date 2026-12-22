<script setup>
import MemberSkeleton from '@/components/common/MemberSkeleton.vue'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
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
import RentalSummary from '@/components/rental/RentalSummary.vue'
import { useAsync } from '@/composables/useAsync'
import { CATEGORIES, categoryLabel } from '@/constants/categories'
import { MEMBER_ITEM_STATUSES, STATUS } from '@/constants/status'
import { t } from '@/i18n'
import { formatDateTime, parseUtc } from '@/utils/datetime'

// 검색 조건은 주소(?keyword=…&status=…)에서 온다. memberRoutes.js가 props로 넘겨 준다.
const props = defineProps({
  size: { type: Number, required: true },
  sort: { type: String, required: true },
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

const summaryKey = ref(0)
function retry() {
  summaryKey.value++
  load()
}

function load() {
  run({
    keyword: props.keyword,
    status: props.status,
    categoryName: props.category,
    page: props.page,
    sort: props.sort,
    size: props.size,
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
    sort: props.sort,
    size: props.size === 12 ? undefined : props.size,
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

const chips = ref(null)
const moreLeft = ref(false)
const moreRight = ref(false)
function updateEdges() {
  const row = chips.value?.$el
  if (!row) return
  moreLeft.value = row.scrollLeft > 1
  moreRight.value = row.scrollWidth - row.clientWidth - row.scrollLeft > 1
}
let observer
onMounted(() => {
  observer = new ResizeObserver(updateEdges)
  observer.observe(chips.value.$el)
  for (const chip of chips.value.$el.children) observer.observe(chip)
})
onUnmounted(() => observer?.disconnect())
</script>

<template>
  <div class="stack catalog">
    <PageHeader
      :title="$t('itemList.title')"
      :description="$t('itemList.description')"
    />

    <!-- 넓은 화면은 왼쪽 기둥과 물품, 좁은 화면은 위에서부터 차례로 놓는다 -->
    <div class="browse">
      <div class="side">
        <FilterChips
          ref="chips"
          class="categories"
          :class="{ moreLeft, moreRight }"
          @scroll.passive="updateEdges"
          :label="$t('item.category')"
          :model-value="category"
          :options="categoryOptions"
          @update:model-value="changeFilter({ category: $event })"
        />
        <RentalSummary class="summary" plain :refresh="summaryKey" @retry="retry" />
      </div>

      <div class="results">
        <SearchBar
          v-model="keywordInput"
          class="search"
          primary
          :placeholder="$t('adminItem.keyword')"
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

        <div v-if="(data && !loading && !error) || hasFilter" class="toolbar">
          <p v-if="data && !loading && !error" class="total-count">
            {{ $t('itemList.totalCount', data.total) }}
          </p>
          <span v-else />
          <select class="input" :aria-label="$t('itemList.sort')" :value="sort"
                  @change="changeFilter({ sort: $event.target.value })">
            <option value="">{{ $t('itemList.latest') }}</option>
            <option value="name">{{ $t('itemList.byName') }}</option>
          </select>
          <select class="input" :aria-label="$t('itemList.size')" :value="size"
                  @change="changeFilter({ size: $event.target.value })">
            <option v-for="n in [12, 24, 48]" :key="n" :value="n">{{ $t('itemList.perPage', { n }) }}</option>
          </select>
          <BaseButton v-if="hasFilter" variant="ghost" size="sm" :to="{ name: 'items' }">
            {{ $t('itemList.clearFilter') }}
          </BaseButton>
        </div>

        <AsyncState
          :loading="loading"
          :error="error"
          :empty="data?.items.length === 0"
          :empty-text="emptyText"
          @retry="retry"
        >
          <template #loading>
            <MemberSkeleton type="items">
              <span class="sr-only" role="status">{{ $t('common.loading') }}</span>
              <ul class="items skeleton-grid" aria-busy="true" aria-hidden="true" inert>
                <li v-for="n in 6" :key="n" class="skeleton-card">
                  <div class="picture skeleton-block" />
                  <div class="body">
                    <div class="skeleton-line skeleton-title" />
                    <div class="skeleton-line skeleton-meta" />
                    <div class="skeleton-line skeleton-status" />
                  </div>
                </li>
              </ul>
            </MemberSkeleton>
          </template>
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
              <ItemPicture class="picture" :item="item" :url="item.images?.[0]?.url" />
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
                  <span>{{ categoryLabel(item.categoryName) }}</span>
                  <span class="sep" aria-hidden="true">·</span>
                  <span class="code">{{ item.managementCode }}</span>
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
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
  border: 0;
}

@media (min-width: 721px) {
  .catalog {
    container: catalog / inline-size;
  }
}

.browse {
  display: grid;
  grid-template-columns: 212px minmax(0, 1fr);
  align-items: start;
  gap: 28px 40px;
  margin-top: 8px;
}

.side {
  position: sticky;
  top: 84px;
  display: grid;
  gap: 24px;
}

.categories {
  flex-direction: column;
  gap: 2px;
  border-bottom: 0;
}

.categories :deep(button) {
  min-height: 36px;
  margin-bottom: 0;
  padding: 6px 12px 6px 14px;
  border-bottom: 0;
  border-left: 2px solid transparent;
  border-radius: 0 var(--radius-sm) var(--radius-sm) 0;
  text-align: left;
  transition:
    color var(--ease),
    background-color var(--ease),
    border-color var(--ease);
}

.categories :deep(button:hover) {
  background: var(--color-surface-soft);
  color: var(--color-text);
}

.categories :deep(button.selected) {
  border-left-color: var(--color-primary);
  background: var(--color-primary-soft);
  color: var(--color-on-primary-soft);
  font-weight: 600;
}

.categories :deep(button.selected:hover) {
  background: var(--color-primary-soft);
}

/* 내 대여 건수는 찾는 일보다 덜 급해 기둥 맨 아래에 둔다 */
.summary {
  grid-template-columns: 1fr;
  gap: 6px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.results {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.toolbar select {
  width: auto;
  max-width: 100%;
  min-height: 36px;
  font-size: 14px;
}
.toolbar {
  flex-wrap: wrap;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-height: 36px;
  margin-top: -4px;
}

.total-count {
  margin-right: auto;
  color: var(--color-muted);
  font-size: 14px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
}

.items {
  display: grid;
  grid-template-columns: repeat(var(--catalog-columns, 3), minmax(0, 1fr));
  gap: 28px 20px;
}

li {
  position: relative;
}

.picture {
  aspect-ratio: 4 / 3;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-picture);
  transition: border-color var(--ease);
}

@media (prefers-reduced-motion: no-preference) {
  .picture :deep(:is(img, svg)) {
    transition: transform 220ms cubic-bezier(0.2, 0, 0, 1);
  }

  li:not(.skeleton-card):hover .picture :deep(:is(img, svg)) {
    transform: scale(1.02);
  }
}

li:not(.skeleton-card):hover .picture {
  border-color: var(--color-field);
}

.unavailable .picture :deep(:is(img, svg)) {
  opacity: 0.45;
}

.body {
  display: grid;
  gap: 3px;
  padding-top: 10px;
  font-size: 14px;
}

h2 {
  font-size: 16px;
  font-weight: 600;
  transition: color var(--ease);
}

h2 a::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: var(--radius-lg);
}

h2 a:focus-visible {
  outline: none;
}

h2 a:focus-visible::after {
  outline: 2px solid var(--color-primary);
  outline-offset: 2px;
}

li:not(.skeleton-card):hover h2 {
  color: var(--color-primary);
}

.category {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
  color: var(--color-muted);
  font-size: 13px;
}

.sep {
  opacity: 0.6;
}

.code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.01em;
  overflow-wrap: anywhere;
}

.status {
  margin-top: 2px;
  font-size: 14px;
}

.open-at {
  color: var(--color-primary);
  font-size: 13px;
  font-weight: 600;
}

/* Lightweight skeleton placeholders matching the item grid */
.skeleton-grid {
  --skeleton-tone: color-mix(in oklab, var(--color-text) 8%, var(--color-surface));
  --skeleton-highlight: color-mix(in oklab, var(--color-text) 3%, var(--color-surface));
}

.skeleton-block,
.skeleton-line {
  background-color: var(--skeleton-tone);
}

.skeleton-block {
  border-color: var(--color-border);
}

.skeleton-line {
  height: 14px;
  border-radius: var(--radius-sm);
}

.skeleton-title {
  width: 78%;
  height: 18px;
  margin-top: 2px;
}

.skeleton-meta {
  width: 58%;
  margin-top: 4px;
}

.skeleton-status {
  width: 34%;
  margin-top: 4px;
}

@media (prefers-reduced-motion: no-preference) {
  .skeleton-block,
  .skeleton-line {
    background-image: linear-gradient(
      110deg,
      transparent 25%,
      var(--skeleton-highlight) 50%,
      transparent 75%
    );
    background-size: 200% 100%;
    background-attachment: fixed;
    animation: skeleton-shimmer 1.6s linear infinite;
  }
}

@keyframes skeleton-shimmer {
  from {
    background-position: 200% 0;
  }
  to {
    background-position: -200% 0;
  }
}

@media (forced-colors: active) {
  .skeleton-grid {
    --skeleton-tone: GrayText;
    --skeleton-highlight: GrayText;
  }

  .skeleton-block,
  .skeleton-line {
    forced-color-adjust: none;
  }
}

@container catalog (max-width: 940px) {
  .items {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@container catalog (max-width: 750px) {
  .browse {
    grid-template-columns: minmax(0, 1fr);
  }

  .side {
    position: static;
  }

  .categories {
    flex-direction: row;
    flex-wrap: wrap;
  }

  .summary {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .browse {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 12px;
    margin-top: 0;
  }

  .side {
    display: contents;
  }

  .summary {
    order: -3;
    grid-template-columns: repeat(3, 1fr);
    padding: 14px 12px;
    border: 1px solid var(--color-border);
    border-radius: var(--radius-lg);
    background: var(--color-surface);
    box-shadow: var(--shadow-sm);
  }

  /* Horizontal scrollable category chips matching desktop tokens */
  .categories {
    flex-flow: row nowrap;
    gap: 6px;
    margin-inline: -16px;
    padding: 4px 32px 4px 16px;
    overflow-x: auto;
    order: -1;
    mask-image: linear-gradient(90deg, var(--start, #000), #000 28px, #000 calc(100% - 28px), var(--end, #000));
    scrollbar-width: none;
  }

  .categories :deep(button) {
    flex: none;
    padding: 6px 14px;
    border: 1px solid var(--color-border);
    border-radius: var(--radius);
    background: var(--color-surface);
    color: var(--color-muted);
    font-size: 14px;
  }

  .categories :deep(button.selected) {
    border-color: color-mix(in oklab, var(--color-primary) 40%, var(--color-border));
    background: var(--color-primary-soft);
    color: var(--color-on-primary-soft);
  }

  .categories.moreLeft { --start: transparent; }
  .categories.moreRight { --end: transparent; }
  .results { display: contents; }
  .search {
    order: -2;
    flex-wrap: nowrap;
    align-items: center;
    gap: 2px;
    border: 1px solid var(--color-field);
    border-radius: 99px;
    background: var(--color-surface);
    padding: 4px;
  }
  .search :deep(.input) { background: transparent; border: 0; min-width: 0; padding: 6px 9px; }
  .search :deep(input.input) { flex: 1 1 0; border-radius: 99px; }
  .search select.input { flex: 0 1 auto; max-width: 39%; font-size: 14px; }
  .search :deep(.button) { flex: none; padding: 8px 13px; }
  .toolbar { min-height: 24px; }
  .categories :deep(button) { border-radius: 99px; }


  .items {
    display: block;
    padding: 4px 16px;
    border: 1px solid var(--color-border);
    border-radius: var(--radius-lg);
    background: var(--color-surface);
    box-shadow: var(--shadow-sm);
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
    width: 96px;
    aspect-ratio: 1;
    border-radius: var(--radius);
  }

  .picture :deep(svg) {
    max-width: 56%;
    height: auto;
  }

  .body {
    flex: 1;
    min-width: 0;
    align-content: start;
    padding-top: 2px;
  }

  h2 a::after {
    inset: 0;
    border-radius: var(--radius-sm);
  }

  .skeleton-title {
    width: 72%;
  }

  .skeleton-meta {
    width: 60%;
  }

  .skeleton-status {
    width: 36%;
  }
}
</style>
