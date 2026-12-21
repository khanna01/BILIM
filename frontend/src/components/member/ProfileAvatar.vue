<script setup>
import { computed, ref, watch } from 'vue'

// 동그란 프로필 사진. 사진이 없거나 열리지 않으면 이름 첫 글자를 보여 준다.
// 이름이나 설명이 항상 옆에 있으므로 화면 낭독기는 이 그림을 건너뛴다.
const props = defineProps({
  name: { type: String, required: true },
  url: { type: String, default: null },
  large: Boolean, // 수정 창의 미리 보기용 큰 크기
})

const initial = computed(() => Array.from(props.name.trim())[0]?.toUpperCase() ?? '')
const broken = ref(false)
watch(
  () => props.url,
  () => {
    broken.value = false
  },
)
</script>

<template>
  <span class="avatar" :class="{ large }" aria-hidden="true">
    <img v-if="url && !broken" :src="url" alt="" @error="broken = true" />
    <template v-else>{{ initial }}</template>
  </span>
</template>

<style scoped>
.avatar {
  display: grid;
  flex: none;
  place-items: center;
  width: 36px;
  height: 36px;
  overflow: hidden;
  border-radius: 50%;
  background: var(--color-primary-soft);
  color: var(--color-on-primary-soft);
  font-size: 15px;
  font-weight: 700;
  line-height: 1;
}

.large {
  width: 80px;
  height: 80px;
  font-size: 32px;
}

img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
</style>
