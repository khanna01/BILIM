<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchReturnRequests } from '@/api/adminRentals'
import ResultNotice from '@/components/admin/ResultNotice.vue'
import ReturnRequestTable from '@/components/admin/ReturnRequestTable.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import { useAsync } from '@/composables/useAsync'
import { STATUS } from '@/constants/status'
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
const statusOptions = ['PENDING', 'COMPLETED'].map((value) => ({
  value,
  label: STATUS.returnRequest[value].label,
}))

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
    ? '이 쪽에는 신청이 없습니다.'
    : `${STATUS.returnRequest[props.status].label} 상태의 신청이 없습니다.`,
)
</script>

<template>
  <div class="stack">
    <PageHeader title="반납 신청 관리" description="실물과 구성품을 확인한 뒤 완료 처리하세요." />
    <FilterChips
      label="신청 상태"
      :model-value="status"
      :options="statusOptions"
      @update:model-value="router.push({ query: { status: $event } })"
    />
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
    <NoticeBox>
      신청 대기 중에는 물품이 계속 대여 중입니다. 파손되어 돌아온 물품은 ‘이상 있음’으로 반납 완료해
      주세요.
    </NoticeBox>
  </div>
</template>
