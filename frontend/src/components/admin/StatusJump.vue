<script setup>
const props = defineProps({ target: { type: String, required: true } })

// URL을 바꾸지 않고 관리 제목으로 이동한다. 다음 Tab은 해당 영역의 조작 버튼으로 간다.
function jump() {
  const heading = document.getElementById(props.target)
  heading?.focus({ preventScroll: true })
  heading?.scrollIntoView({ block: 'center' })
}
</script>

<template>
  <button type="button" class="text-link" :aria-controls="target" @click="jump">
    <slot />
  </button>
</template>

<style scoped>
button {
  min-height: 36px;
  border: 0;
  background: transparent;
  padding: 0;
  font-size: 14px;
  cursor: pointer;
}
</style>
