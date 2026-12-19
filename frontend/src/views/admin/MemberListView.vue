<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchAdminMembers } from '@/api/adminMembers'
import MemberBadges from '@/components/admin/MemberBadges.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import SearchBar from '@/components/common/SearchBar.vue'
import { useAsync } from '@/composables/useAsync'
import { STATUS } from '@/constants/status'
import { compactQuery } from '@/utils/query'

const props = defineProps({
  keyword: { type: String, required: true },
  status: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()

const columns = [
  { key: 'name', label: '회원' },
  { key: 'unreturnedRentalCount', label: '미반납' },
  { key: 'overdueRentalCount', label: '연체' },
  { key: 'status', label: '상태' },
  { key: 'action', label: '관리' },
]

const { data, loading, error, run } = useAsync(fetchAdminMembers)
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
  data.value?.total > 0 ? '이 쪽에는 회원이 없습니다.' : '조건에 맞는 회원이 없습니다.',
)
</script>

<template>
  <div class="stack">
    <PageHeader title="회원 관리" description="회원별 이용 현황과 상태를 확인합니다." />
    <SearchBar v-model="keywordInput" placeholder="회원명 또는 이메일" @search="changeFilter()">
      <select
        class="input"
        aria-label="회원 상태"
        :value="status"
        @change="changeFilter({ status: $event.target.value })"
      >
        <option value="">전체</option>
        <option v-for="({ label }, value) in STATUS.member" :key="value" :value="value">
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
        <template #cell-name="{ row }">
          <b>{{ row.name }}</b>
          <p class="email muted">{{ row.email }}</p>
        </template>
        <template #cell-status="{ row }"><MemberBadges :member="row" /></template>
        <template #cell-action="{ row }">
          <BaseButton
            size="sm"
            :to="{ name: 'admin-member-detail', params: { id: row.id } }"
            :aria-label="`${row.name} 회원 상세`"
          >
            상세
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
.email {
  font-size: 13px;
}
</style>
