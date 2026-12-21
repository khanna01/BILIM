<script setup>
// 사진이 없는 물품의 기본 그림(S03). 분류에 맞는 그림이 없으면 프로젝터를 쓴다.
defineProps({
  category: { type: String, default: null },
})
</script>

<template>
  <svg
    v-if="category === '촬영 장비'"
    viewBox="0 0 64 64"
    width="64"
    height="64"
    fill="none"
    stroke="currentColor"
    stroke-width="1.6"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <path d="M9 21a4 4 0 0 1 4-4h7l3.5-5h17L44 17h7a4 4 0 0 1 4 4v26a4 4 0 0 1-4 4H13a4 4 0 0 1-4-4Z" />
    <circle cx="32" cy="34" r="10" fill="currentColor" fill-opacity="0.06" />
    <circle cx="32" cy="34" r="5" />
    <circle cx="47.5" cy="24.5" r="1" fill="currentColor" stroke="none" />
  </svg>
  <svg
    v-else-if="category === '컴퓨터'"
    viewBox="0 0 64 64"
    width="64"
    height="64"
    fill="none"
    stroke="currentColor"
    stroke-width="1.6"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <rect x="12" y="14" width="40" height="28" rx="3" fill="currentColor" fill-opacity="0.06" />
    <path d="M6 48h52l-3-6H9Z" />
    <path d="M28 45h8" />
  </svg>
  <svg
    v-else-if="category === '음향·발표'"
    viewBox="0 0 64 64"
    width="64"
    height="64"
    fill="none"
    stroke="currentColor"
    stroke-width="1.6"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <rect x="24" y="10" width="16" height="26" rx="8" fill="currentColor" fill-opacity="0.06" />
    <path d="M28 19h8M28 24h8" />
    <path d="M18 30v4a14 14 0 0 0 28 0v-4" />
    <path d="M32 48v6M23 54h18" />
  </svg>
  <svg
    v-else
    viewBox="0 0 64 64"
    width="64"
    height="64"
    fill="none"
    stroke="currentColor"
    stroke-width="1.6"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <rect x="8" y="21" width="48" height="24" rx="4" fill="currentColor" fill-opacity="0.06" />
    <circle cx="42" cy="33" r="6.5" />
    <circle cx="42" cy="33" r="2.2" />
    <path d="M15 29h12M15 33h12M15 37h9" />
    <path d="M16 45v3M48 45v3" />
  </svg>
</template>

<style scoped>
svg {
  color: var(--color-muted);
  opacity: 0.55;
}
</style>
