<script setup>
import { useId } from 'vue'
import wordmark from '@/assets/bilim.png'

// 헤더와 채팅에 동시에 표시되어도 각 로고가 자기 필터를 사용한다.
const ink = useId()
</script>

<template>
  <svg class="logo" role="img" :aria-label="$t('app.name')" viewBox="112 93 1760 614" width="92" height="32">
    <defs>
      <!-- 원본의 흰 배경을 투명하게 하고 글자에 테마 색을 입힌다. -->
      <filter :id="ink" color-interpolation-filters="sRGB">
        <feColorMatrix type="matrix" result="mask" values="
          0 0 0 0 0
          0 0 0 0 0
          0 0 0 0 0
          0 -1.42 0 0 1.38" />
        <feFlood flood-color="currentColor" />
        <feComposite in2="mask" operator="in" />
      </filter>
    </defs>
    <image :href="wordmark" width="1983" height="793" :filter="'url(#' + ink + ')'" />
  </svg>
</template>

<style scoped>
.logo { display: block; flex: none; color: var(--color-primary); }
</style>
