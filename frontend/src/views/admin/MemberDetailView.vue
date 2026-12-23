<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { fetchAdminMember } from '@/api/adminMembers'
import { fetchAdminRentals } from '@/api/adminRentals'
import MemberBadges from '@/components/admin/MemberBadges.vue'
import MemberStatusManager from '@/components/admin/MemberStatusManager.vue'
import RentalTable from '@/components/admin/RentalTable.vue'
import StatusJump from '@/components/admin/StatusJump.vue'
import ResultNotice from '@/components/admin/ResultNotice.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BackToListButton from '@/components/common/BackToListButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import FilterChips from '@/components/common/FilterChips.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import { useAsync } from '@/composables/useAsync'
import { t } from '@/i18n'
import { formatDate } from '@/utils/datetime'

const props = defineProps({
  id: { type: String, required: true },
  tab: { type: String, required: true }, // current | all
  page: { type: Number, required: true },
})
const router = useRouter()

const tabs = computed(() => [
  { value: 'current', label: t('adminMember.current') },
  { value: 'all', label: t('adminMember.all') },
])

const { data: member, loading, error, run } = useAsync(fetchAdminMember)
const rentals = useAsync(fetchAdminRentals)
const message = ref('')
// 회원 API에는 반납 완료 수가 없어 대여 목록의 전체 건수로 센다.
const returned = useAsync(() =>
  fetchAdminRentals({ memberId: props.id, progress: 'RETURNED', size: 1 }),
)

function retry() {
  loadMember()
  loadRentals()
}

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
    message.value = ''
    loadMember()
  },
  { immediate: true },
)
watch(props, loadRentals, { immediate: true })

function onStatusChanged(updated, text) {
  // 처리하는 동안 뒤로 가기 등으로 다른 회원을 열었으면 그 화면을 덮어쓰지 않는다.
  if (updated.id !== member.value?.id) return
  member.value = updated
  message.value = text
}

function onStatusStale() {
  message.value = ''
  loadMember()
}

const description = computed(() => {
  if (!member.value) return ''
  const { email, createdAt, withdrawnAt } = member.value
  const date = formatDate(createdAt)
  return withdrawnAt
    ? t('adminMember.withdrawn', { email, date, withdrawn: formatDate(withdrawnAt) })
    : t('adminMember.joined', { email, date })
})
const emptyText = computed(() => {
  if (rentals.data.value?.total > 0) return t('adminTable.emptyPage')
  return props.tab === 'current' ? t('adminTable.emptyCurrent') : t('adminTable.emptyHistory')
})
</script>

<template>
  <div class="stack">
    <PageHeader :title="$t('page.adminMemberDetail')">
      <template #back>
        <BackToListButton :to="{ name: 'admin-members' }">{{ $t('page.adminMembers') }}</BackToListButton>
      </template>
    </PageHeader>
    <ResultNotice :message="message" />

    <AsyncState :loading="loading" :error="error" @retry="retry">
      <template v-if="member">
        <section class="card">
          <div class="member-heading">
            <h2>{{ member.name }} <MemberBadges :member="member" /></h2>
            <StatusJump target="member-status-title">{{ $t('memberStatus.title') }}</StatusJump>
          </div>
          <p class="muted">{{ description }}</p>
        </section>
        <div class="grid-3">
          <StatCard :label="$t('adminMember.unreturned')" :value="member.unreturnedRentalCount" />
          <StatCard :label="$t('adminMember.overdueNow')" :value="member.overdueRentalCount" />
          <StatCard :label="$t('status.rental.RETURNED')" :value="returned.data.value?.total" />
        </div>
      </template>
    </AsyncState>

    <template v-if="member">
      <FilterChips
        :label="$t('adminTable.rentalType')"
        :model-value="tab"
        :options="tabs"
        @update:model-value="router.replace({ query: { tab: $event } })"
      />
      <AsyncState
        :loading="rentals.loading.value"
        :error="rentals.error.value"
        :empty="rentals.data.value?.items.length === 0"
        :empty-text="emptyText"
        @retry="retry"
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
      <MemberStatusManager
        :member="member"
        @updated="onStatusChanged"
        @stale="onStatusStale"
      />
    </template>
  </div>
</template>

<style scoped>
.member-heading {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 4px 12px;
}

h2 {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 20px;
}
</style>
