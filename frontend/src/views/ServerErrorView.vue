<script setup>
import { useRoute, useRouter } from 'vue-router'
import BaseButton from '@/components/common/BaseButton.vue'
import { safeRedirect } from '@/utils/redirect'

// 내 정보나 화면 파일을 받지 못했을 때 보인다(router/index.js). 로그인은 풀지 않는다.
const route = useRoute()
const router = useRouter()

function retry() {
  router.replace(safeRedirect(route.query.redirect) ?? '/')
}
</script>

<template>
  <main class="message" role="alert">
    <h1>{{ $t('serverError.title') }}</h1>
    <p class="muted">{{ $t('serverError.description') }}</p>
    <BaseButton variant="primary" @click="retry">{{ $t('common.retry') }}</BaseButton>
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
