<script setup>
import BaseButton from '@/components/common/BaseButton.vue'
</script>

<template>
  <BaseButton>
    <svg width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true">
      <path d="M10 3 5 8l5 5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
    </svg>
    {{ $t('common.backToList') }}
  </BaseButton>
</template>
