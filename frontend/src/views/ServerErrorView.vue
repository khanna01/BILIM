<script setup>
import { useRoute, useRouter } from 'vue-router'
import BaseButton from '@/components/common/BaseButton.vue'
import { safeRedirect } from '@/utils/redirect'

// 로그인 정보는 남아 있는데 서버에 닿지 못했을 때 보인다. 로그인은 풀지 않는다.
const route = useRoute()
const router = useRouter()

function retry() {
  router.replace(safeRedirect(route.query.redirect) ?? '/')
}
</script>

<template>
  <main class="message" role="alert">
    <h1>서버에 연결할 수 없습니다</h1>
    <p class="muted">잠시 후 다시 시도해 주세요. 로그인 상태는 그대로 유지됩니다.</p>
    <BaseButton variant="primary" @click="retry">다시 시도</BaseButton>
  </main>
</template>

<style scoped>
.message {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 20vh 20px;
  text-align: center;
}
</style>
