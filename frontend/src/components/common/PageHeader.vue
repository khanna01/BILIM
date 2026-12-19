<script setup>
// 화면 맨 위 제목과 설명. 오른쪽 버튼은 기본 슬롯에 넣는다.
defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
})
</script>

<template>
  <header class="page-header">
    <div>
      <h1>{{ title }}</h1>
      <p v-if="description" class="muted">{{ description }}</p>
    </div>
    <slot />
  </header>
</template>

<style scoped>
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

h1 {
  margin-bottom: 8px;
  font-size: 26px;
}

@media (max-width: 720px) {
  h1 {
    font-size: 22px;
  }
}
</style>
