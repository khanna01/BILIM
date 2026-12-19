<script setup>
import BaseButton from '@/components/common/BaseButton.vue'
</script>

<template>
  <main class="message">
    <h1>{{ $t('notFound.title') }}</h1>
    <p class="muted">{{ $t('notFound.description') }}</p>
    <BaseButton to="/" variant="primary">{{ $t('notFound.home') }}</BaseButton>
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
