<script setup>
import { computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchAdminMember } from '@/api/adminMembers'
import { fetchAdminRentals } from '@/api/adminRentals'
import MemberBadges from '@/components/admin/MemberBadges.vue'
import RentalTable from '@/components/admin/RentalTable.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import { useAsync } from '@/composables/useAsync'
import { formatDate } from '@/utils/datetime'

const props = defineProps({
  id: { type: String, required: true },
  tab: { type: String, required: true }, // current | all
  page: { type: Number, required: true },
})
const router = useRouter()

const tabs = [
  { value: 'current', label: '현재 대여' },
  { value: 'all', label: '전체 이력' },
]

const { data: member, loading, error, run } = useAsync(fetchAdminMember)
const rentals = useAsync(fetchAdminRentals)
// 회원 API에는 반납 완료 수가 없어 대여 목록의 전체 건수로 센다.
const returned = useAsync(() =>
  fetchAdminRentals({ memberId: props.id, progress: 'RETURNED', size: 1 }),
)

function loadMember() {
  run(props.id)
  returned.run()
}

function loadRentals() {
  rentals.run({
    memberId: props.id,
    progress: props.tab === 'current' ? 'UNRETURNED' : '',
    page: props.page,
  })
}

watch(
  () => props.id,
  () => {
    member.value = null
    loadMember()
  },
  { immediate: true },
)
watch(props, loadRentals, { immediate: true })

const description = computed(() => {
  if (!member.value) return ''
  const { email, createdAt, withdrawnAt } = member.value
  const joined = `${email} · 가입일 ${formatDate(createdAt)}`
  return withdrawnAt ? `${joined} · 탈퇴일 ${formatDate(withdrawnAt)}` : joined
})
const emptyText = computed(() => {
  if (rentals.data.value?.total > 0) return '이 쪽에는 대여가 없습니다.'
  return props.tab === 'current' ? '현재 대여 중인 물품이 없습니다.' : '아직 대여한 기록이 없습니다.'
})
</script>

<template>
  <div class="stack">
    <PageHeader title="회원 상세" :description="description">
      <BaseButton :to="{ name: 'admin-members' }">목록</BaseButton>
    </PageHeader>

    <AsyncState :loading="loading" :error="error" @retry="loadMember">
      <template v-if="member">
        <h2>{{ member.name }} <MemberBadges :member="member" /></h2>
        <div class="grid-3">
          <StatCard label="현재 미반납" :value="member.unreturnedRentalCount" />
          <StatCard label="현재 연체" :value="member.overdueRentalCount" />
          <StatCard label="반납 완료" :value="returned.data.value?.total" />
        </div>
      </template>
    </AsyncState>

    <template v-if="member">
      <FilterChips
        label="대여 구분"
        :model-value="tab"
        :options="tabs"
        @update:model-value="router.replace({ query: { tab: $event } })"
      />
      <AsyncState
        :loading="rentals.loading.value"
        :error="rentals.error.value"
        :empty="rentals.data.value?.items.length === 0"
        :empty-text="emptyText"
        @retry="loadRentals"
      >
        <RentalTable :rentals="rentals.data.value?.items ?? []" hide-member />
      </AsyncState>
      <BasePagination
        v-if="rentals.data.value && !rentals.error.value"
        :page="page"
        :size="rentals.data.value.size"
        :total="rentals.data.value.total"
        @update:page="router.push({ query: { ...$route.query, page: $event } })"
      />
    </template>
  </div>
</template>

<style scoped>
h2 {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 20px;
}
</style>
