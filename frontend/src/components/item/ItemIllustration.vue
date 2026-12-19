<script setup>
// 사진이 없는 물품의 기본 그림(S03). 분류에 맞는 그림이 없으면 프로젝터를 쓴다.
defineProps({
  category: { type: String, default: null },
})
</script>

<template>
  <svg v-if="category === '카메라'" viewBox="0 0 92 66" width="92" height="66" aria-hidden="true">
    <path d="M26 0h34l8 11H18z" fill="#47636d" />
    <rect y="10" width="92" height="55" rx="8" fill="#294752" />
    <circle cx="49" cy="38" r="21" fill="#7aa89a" />
    <circle cx="49" cy="38" r="14" fill="#173441" />
    <circle cx="44" cy="33" r="4" fill="#d9ece5" />
    <rect x="72" y="20" width="11" height="6" rx="1.5" fill="#d9ece5" />
  </svg>
  <svg
    v-else-if="category === '노트북'"
    viewBox="0 0 110 70"
    width="110"
    height="70"
    aria-hidden="true"
  >
    <rect x="14" width="82" height="57" rx="5" fill="#34485f" />
    <rect x="19" y="5" width="72" height="46" fill="#a8b8d6" />
    <path d="M19 51 51 13l40 38z" fill="#83a0bf" />
    <path d="M14 58h82l14 11H0z" fill="#657c96" />
  </svg>
  <svg
    v-else-if="category === '촬영 장비'"
    viewBox="0 0 80 76"
    width="80"
    height="76"
    aria-hidden="true"
  >
    <path d="M40 20 4 73M40 20l36 53M40 20v53" fill="none" stroke="#56646c" stroke-width="5.5" />
    <rect x="28" y="1" width="25" height="20" rx="4" fill="#294049" />
    <path d="M40 9h28" stroke="#8ba3a3" stroke-width="4" />
  </svg>
  <svg
    v-else-if="category === '음향'"
    viewBox="0 0 52 76"
    width="52"
    height="76"
    aria-hidden="true"
  >
    <rect x="11" width="30" height="49" rx="15" fill="#3a5a64" />
    <path d="M2 29v7a24 24 0 0 0 48 0v-7M26 60v13M9 73h34" fill="none" stroke="#7697a0" stroke-width="4" />
  </svg>
  <svg v-else viewBox="0 0 96 50" width="96" height="50" aria-hidden="true">
    <rect width="96" height="50" rx="9" fill="#9fb0ba" />
    <path d="M12 16h27M12 25h27M12 34h27" stroke="#60747f" stroke-width="3.5" />
    <circle cx="69" cy="25" r="18" fill="#294752" />
    <circle cx="69" cy="25" r="10" fill="#8fc7bf" />
  </svg>
</template>
