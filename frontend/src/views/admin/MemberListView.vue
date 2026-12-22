<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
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
import { t } from '@/i18n'
import { compactQuery } from '@/utils/query'

const props = defineProps({
  keyword: { type: String, required: true },
  status: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()

const columns = computed(() => [
  { key: 'name', label: t('adminMember.name') },
  { key: 'unreturnedRentalCount', label: t('adminTable.unreturned') },
  { key: 'overdueRentalCount', label: t('adminMember.overdue') },
  { key: 'status', label: t('adminMember.status') },
  { key: 'action', label: t('adminTable.manage'), width: '1%' },
])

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
  data.value?.total > 0 ? t('adminMember.emptyPage') : t('adminMember.emptyFiltered'),
)
</script>

<template>
  <div class="stack">
    <PageHeader :title="$t('page.adminMembers')" :description="$t('adminMember.description')" />
    <SearchBar v-model="keywordInput" :placeholder="$t('adminMember.keyword')" @search="changeFilter()">
      <select
        class="input"
        :aria-label="$t('adminMember.statusFilter')"
        :value="status"
        @change="changeFilter({ status: $event.target.value })"
      >
        <option value="">{{ $t('common.all') }}</option>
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
      <BaseTable class="members" :columns="columns" :rows="data?.items ?? []">
        <template #cell-name="{ row }">
          <RouterLink
            :to="{ name: 'admin-member-detail', params: { id: row.id } }"
            class="row-link"
          >
            {{ row.name }}
          </RouterLink>
          <p class="email muted">{{ row.email }}</p>
        </template>
        <template #cell-overdueRentalCount="{ row }">
          <strong v-if="row.overdueRentalCount > 0" class="overdue">{{ row.overdueRentalCount }}</strong>
          <template v-else>{{ row.overdueRentalCount ?? '-' }}</template>
        </template>
        <template #cell-status="{ row }"><MemberBadges :member="row" /></template>
        <template #cell-action="{ row }">
          <BaseButton
            size="sm"
            :to="{ name: 'admin-member-detail', params: { id: row.id } }"
            :aria-label="$t('adminTable.memberDetailOf', { name: row.name })"
          >
            {{ $t('adminTable.detail') }}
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
  font-weight: 700;
  border-radius: var(--radius-sm);
  transition: color var(--ease);
}

.row-link:hover,
.row-link:focus-visible {
  color: var(--color-primary);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.email {
  overflow-wrap: anywhere;
  font-size: 13px;
}

.overdue {
  color: var(--color-danger);
}

@media (max-width: 920px) {
  .members :deep(td) {
    padding-block: 4px;
  }
}
</style>
