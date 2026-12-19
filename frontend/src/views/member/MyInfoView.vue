<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import BaseButton from '@/components/common/BaseButton.vue'
import InfoList from '@/components/common/InfoList.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import { useAuthStore } from '@/stores/auth'

// S07의 뼈대. 가입일·이용 상태·정보 수정은 내 정보 API(#23)가 들어온 뒤 채운다.
const auth = useAuthStore()
const router = useRouter()
const loggingOut = ref(false)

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
    <section class="card stack">
      <h2>{{ auth.user.name }}</h2>
      <InfoList
        :items="[
          { label: '이메일', value: auth.user.email },
          { label: '역할', value: auth.isAdmin ? '관리자' : '일반 회원' },
        ]"
      />
    </section>
    <div class="actions">
      <BaseButton :to="{ name: 'rentals' }">내 대여 보기</BaseButton>
      <BaseButton :loading="loggingOut" @click="logout">로그아웃</BaseButton>
    </div>
  </div>
</template>

<style scoped>
h2 {
  font-size: 19px;
}
</style>
