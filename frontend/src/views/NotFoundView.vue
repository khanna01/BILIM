<script setup>
import AppLogo from '@/components/common/AppLogo.vue'
import BaseButton from '@/components/common/BaseButton.vue'
</script>

<template>
  <main class="message">
    <AppLogo />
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

h1 {
  margin-top: 12px;
  font-size: clamp(22px, 4vw, 28px);
  text-wrap: balance;
}

.message :deep(.button) {
  margin-top: 12px;
}
</style>
