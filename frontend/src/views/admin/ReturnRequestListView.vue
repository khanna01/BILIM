<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchReturnRequests } from '@/api/adminRentals'
import ResultNotice from '@/components/admin/ResultNotice.vue'
import ReturnRequestTable from '@/components/admin/ReturnRequestTable.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import { useAsync } from '@/composables/useAsync'
import { STATUS } from '@/constants/status'
import { t } from '@/i18n'
import { useAdminCountsStore } from '@/stores/adminCounts'

const props = defineProps({
  status: { type: String, required: true },
  page: { type: Number, required: true },
})
const router = useRouter()
const counts = useAdminCountsStore()
const message = ref('')
let nextMessage = '' // 쪽을 옮긴 뒤에 보여 줄 안내

// 반려·취소는 아직 처리하는 기능이 없어 늘 비어 있으므로 고르는 버튼을 두지 않는다.
const statusOptions = computed(() =>
  ['PENDING', 'COMPLETED'].map((value) => ({ value, label: STATUS.returnRequest[value].label })),
)

const { data, loading, error, run } = useAsync(fetchReturnRequests)
const load = () => run({ ...props })

watch(
  props,
  () => {
    message.value = nextMessage
    nextMessage = ''
    load()
  },
  { immediate: true },
)

function onChanged(text) {
  counts.refresh()
  // 마지막 쪽의 한 건을 처리하면 그 쪽이 비므로 앞쪽으로 옮긴다.
  if (text && props.page > 1 && data.value.items.length === 1) {
    nextMessage = text
    router.replace({ query: { status: props.status, page: props.page - 1 } })
    return
  }
  message.value = text
  load()
}

const emptyText = computed(() =>
  data.value?.total > 0
    ? t('adminReturn.emptyPage')
    : t('adminReturn.empty', { status: STATUS.returnRequest[props.status].label }),
)
</script>

<template>
  <div class="stack">
    <PageHeader :title="$t('page.adminReturns')" :description="$t('adminReturn.description')" />
    <FilterChips
      :label="$t('adminTable.requestStatus')"
      :model-value="status"
      :options="statusOptions"
      @update:model-value="router.push({ query: { status: $event } })"
    />
    <p class="footnote muted">{{ $t('adminReturn.notice') }}</p>
    <ResultNotice :message="message" />
    <AsyncState
      :loading="loading"
      :error="error"
      :empty="data?.items.length === 0"
      :empty-text="emptyText"
      @retry="load"
    >
      <ReturnRequestTable
        :requests="data?.items ?? []"
        :show-resolved="status !== 'PENDING'"
        @changed="onChanged"
      />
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
.footnote {
  padding-top: 4px;
  font-size: 13px;
}
</style>
