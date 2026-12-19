<script setup>
import BaseButton from '@/components/common/BaseButton.vue'
</script>

<template>
  <main class="message">
    <h1>페이지를 찾을 수 없습니다</h1>
    <p class="muted">주소가 바뀌었거나 없는 페이지입니다.</p>
    <BaseButton to="/" variant="primary">처음으로</BaseButton>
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
