<script setup>
import BaseButton from '@/components/common/BaseButton.vue'
</script>

<template>
  <BaseButton variant="ghost" class="back-link">
    <svg width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true">
      <path d="M10 3 5 8l5 5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
    </svg>
    <slot />
  </BaseButton>
</template>

<style scoped>
.button.back-link {
  /* 오른쪽에도 화살표만큼 공간을 두어 글자를 배경 가운데에 맞춘다. */
  display: grid;
  grid-template-columns: 16px auto 16px;
  width: fit-content;
  padding-inline: 10px;
  color: var(--color-primary);
}

.back-link:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}
</style>
