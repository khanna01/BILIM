<script setup>
import { ref } from 'vue'
import { RouterView, useRouter } from 'vue-router'
import AsyncState from '@/components/common/AsyncState.vue'

// 처음 열거나 새로고침하면 내 정보를 확인한 뒤에야 첫 화면이 나온다. 그동안 빈 화면 대신 로딩을 보여 준다.
const ready = ref(false)
const show = () => {
  ready.value = true
}
useRouter().isReady().then(show, show) // 실패하면 라우터가 안내 화면으로 보낸다
</script>

<template>
  <RouterView v-if="ready" />
  <div v-else class="starting"><AsyncState loading /></div>
</template>

<style scoped>
/* 금방 뜨는 보통 때에는 로딩이 번쩍이지 않게 조금 늦게 보여 준다 */
.starting {
  animation: appear 0.3s step-end;
}

@keyframes appear {
  from {
    visibility: hidden;
  }
}
</style>
