<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import ResultNotice from '@/components/admin/ResultNotice.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import InfoList from '@/components/common/InfoList.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import ChangePasswordModal from '@/components/member/ChangePasswordModal.vue'
import EditMyInfoModal from '@/components/member/EditMyInfoModal.vue'
import WithdrawModal from '@/components/member/WithdrawModal.vue'
import { useAsync } from '@/composables/useAsync'
import { useAuthStore } from '@/stores/auth'
import { formatDate } from '@/utils/datetime'

const auth = useAuthStore()
const router = useRouter()

const openModal = ref('') // edit | password | withdraw
const message = ref('')
const loggingOut = ref(false)

// 로그인한 뒤에 연체되거나 이용이 정지됐을 수 있어 화면을 열 때마다 새로 조회한다.
const { loading, error, run: load } = useAsync(auth.loadUser)
load()

const infoItems = computed(() => [
  { label: '이메일', value: auth.user.email },
  { label: '가입일', value: formatDate(auth.user.createdAt) },
  { label: '역할', value: auth.isAdmin ? '관리자' : '일반 회원' },
])

// 새로 대여할 수 없는 이유. 정지와 연체는 함께 있을 수 있다.
const restrictions = computed(() => {
  const result = []
  if (auth.user.status === 'SUSPENDED') {
    result.push('이용이 정지되어 새로 대여할 수 없습니다. 물품 조회와 반납 신청은 할 수 있습니다.')
  }
  if (auth.user.overdue) {
    result.push('연체 중인 물품이 있어 새로 대여할 수 없습니다. 내 대여에서 확인하고 반납해 주세요.')
  }
  return result
})

function open(name) {
  message.value = ''
  openModal.value = name
}

function onSaved(me) {
  auth.user = me // 상단 메뉴의 이름도 함께 바뀐다
  openModal.value = ''
  message.value = '내 정보를 수정했습니다.'
}

// 서버가 이미 로그인을 끊었으므로 로그아웃 API는 부르지 않고 이 브라우저의 토큰만 지운다.
function leave(query) {
  auth.clear()
  router.replace({ name: 'login', query })
}

async function logout() {
  loggingOut.value = true
  await auth.logout()
  router.push({ name: 'login' })
}
</script>

<template>
  <!-- 로그아웃하는 순간 user가 비므로 확인한 뒤 그린다 -->
  <div v-if="auth.user" class="stack">
    <PageHeader title="내 정보" description="계정 정보와 서비스 이용 상태를 확인하세요." />
    <ResultNotice :message="message" />

    <AsyncState :loading="loading" :error="error" @retry="load">
      <section class="card stack">
        <h2>{{ auth.user.name }} <StatusBadge kind="member" :value="auth.user.status" /></h2>
        <InfoList :items="infoItems" />
        <div class="actions">
          <BaseButton @click="open('password')">비밀번호 변경</BaseButton>
          <BaseButton variant="primary" @click="open('edit')">내 정보 수정</BaseButton>
        </div>
      </section>
      <NoticeBox v-for="text in restrictions" :key="text" tone="warning">{{ text }}</NoticeBox>
      <NoticeBox v-if="restrictions.length === 0">현재 정상적으로 서비스를 이용할 수 있습니다.</NoticeBox>
    </AsyncState>

    <div class="actions">
      <BaseButton v-if="!loading && !error" class="withdraw" variant="danger" @click="open('withdraw')">
        회원 탈퇴
      </BaseButton>
      <BaseButton :to="{ name: 'rentals' }">내 대여 보기</BaseButton>
      <BaseButton :loading="loggingOut" @click="logout">로그아웃</BaseButton>
    </div>

    <EditMyInfoModal
      v-if="openModal === 'edit'"
      :user="auth.user"
      @close="openModal = ''"
      @saved="onSaved"
    />
    <ChangePasswordModal
      v-if="openModal === 'password'"
      @close="openModal = ''"
      @changed="leave({ passwordChanged: '1' })"
    />
    <WithdrawModal
      v-if="openModal === 'withdraw'"
      @close="openModal = ''"
      @withdrawn="leave({ withdrawn: '1' })"
    />
  </div>
</template>

<style scoped>
h2 {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 19px;
}

/* 자주 쓰는 버튼과 떨어뜨려 잘못 누르지 않게 한다 */
.withdraw {
  margin-right: auto;
}
</style>
