<script setup>
import MemberSkeleton from '@/components/common/MemberSkeleton.vue'
import LogoutButton from '@/components/common/LogoutButton.vue'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ResultNotice from '@/components/admin/ResultNotice.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import InfoList from '@/components/common/InfoList.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import ChangePasswordModal from '@/components/member/ChangePasswordModal.vue'
import ProfileAvatar from '@/components/member/ProfileAvatar.vue'
import EditMyInfoModal from '@/components/member/EditMyInfoModal.vue'
import WithdrawModal from '@/components/member/WithdrawModal.vue'
import { useAsync } from '@/composables/useAsync'
import { t } from '@/i18n'
import { useAuthStore } from '@/stores/auth'
import { formatDate } from '@/utils/datetime'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const openModal = ref('') // edit | password | withdraw
const message = ref('')

// 로그인한 뒤에 연체되거나 이용이 정지됐을 수 있어 화면을 열 때마다 새로 조회한다.
const { loading, error, run: load } = useAsync(auth.loadUser)
load()

const infoItems = computed(() => [
  { label: t('auth.email'), value: auth.user.email },
  { label: t('myInfo.joinedAt'), value: formatDate(auth.user.createdAt) },
  {
    label: t('myInfo.role'),
    value: auth.isAdmin ? t('myInfo.roleAdmin') : t('myInfo.roleMember'),
  },
  // 구글로 가입한 회원은 비밀번호가 없어 변경 버튼도 없다.
  ...(auth.user.hasPassword ? [] : [{ label: t('myInfo.loginMethod'), value: 'Google' }]),
])

// 새로 대여할 수 없는 이유. 정지와 연체는 함께 있을 수 있다.
const restrictions = computed(() => {
  const result = []
  if (auth.user.status === 'SUSPENDED') {
    result.push(t('myInfo.suspended'))
  }
  if (auth.user.overdue) {
    result.push(t('myInfo.overdue'))
  }
  return result
})

function open(name) {
  message.value = ''
  openModal.value = name
}

// 위 메뉴의 「내 정보 수정」(/me?edit=1)으로 들어오면 수정 창을 바로 연다.
// 새로고침하거나 뒤로 왔을 때 또 열리지 않게 주소에서는 지운다.
watch(
  () => route.query.edit,
  (edit) => {
    if (!edit) return
    open('edit')
    router.replace({ name: 'me' })
  },
  { immediate: true },
)

function onUpdated(me) {
  auth.user = me // 상단 메뉴의 이름과 사진도 함께 바뀐다
}

function onSaved(me) {
  onUpdated(me)
  openModal.value = ''
  message.value = t('myInfo.saved')
}

// 서버가 이미 로그인을 끊었으므로 로그아웃 API는 부르지 않고 이 브라우저의 토큰만 지운다.
function leave(query) {
  auth.clear()
  router.replace({ name: 'login', query })
}

</script>

<template>
  <!-- 로그아웃하는 순간 user가 비므로 확인한 뒤 그린다 -->
  <div v-if="auth.user" class="stack profile">
    <PageHeader :title="$t('page.myInfo')" />
    <ResultNotice :message="message" />

    <AsyncState :loading="loading" :error="error" @retry="load">
      <template #loading><MemberSkeleton type="profile" /></template>
      <section class="card stack">
        <h2><ProfileAvatar :name="auth.user.name" :url="auth.user.profileImageUrl" />{{ auth.user.name }} <StatusBadge kind="member" :value="auth.user.status" /></h2>
        <InfoList :items="infoItems" />
        <div class="actions">
          <BaseButton v-if="auth.user.hasPassword" @click="open('password')">{{ $t('changePassword.title') }}</BaseButton>
          <BaseButton variant="primary" @click="open('edit')">{{ $t('myInfo.edit') }}</BaseButton>
        </div>
      </section>
      <NoticeBox v-for="text in restrictions" :key="text" tone="warning">{{ text }}</NoticeBox>
    </AsyncState>

    <div class="account-actions">
      <LogoutButton />
      <button v-if="!loading && !error" class="withdraw" type="button" @click="open('withdraw')">
        {{ $t('withdraw.title') }}
      </button>
    </div>

    <EditMyInfoModal
      v-if="openModal === 'edit' && !loading && !error"
      :user="auth.user"
      @close="openModal = ''"
      @updated="onUpdated"
      @saved="onSaved"
    />
    <ChangePasswordModal
      v-if="openModal === 'password'"
      @close="openModal = ''"
      @changed="leave({ passwordChanged: '1' })"
    />
    <WithdrawModal
      v-if="openModal === 'withdraw'"
      :has-password="auth.user.hasPassword"
      @close="openModal = ''"
      @withdrawn="leave({ withdrawn: '1' })"
    />
  </div>
</template>

<style scoped>
.profile {
  max-width: 720px;
  margin-inline: auto;
}

h2 {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 19px;
}

.actions :deep(.button) {
  white-space: normal;
}

.account-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.withdraw {
  min-height: 44px;
  padding: 8px 12px;
  border: 0;
  background: transparent;
  color: var(--color-muted);
  font-size: 13px;
  text-decoration: underline;
  text-underline-offset: 3px;
  cursor: pointer;
}

.withdraw:hover,
.withdraw:focus-visible {
  color: var(--color-danger);
}

@media (max-width: 720px) {
  .actions :deep(.button) {
    flex: 1;
    padding-inline: 10px;
  }
}
</style>
