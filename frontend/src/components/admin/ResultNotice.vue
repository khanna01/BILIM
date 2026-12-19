<script setup>
import NoticeBox from '@/components/common/NoticeBox.vue'

// 처리 결과 안내. 스크린리더가 바뀐 문구를 읽으려면 바깥 요소가 처음부터 있어야 한다.
defineProps({ message: { type: String, default: '' } })
</script>

<template>
  <div role="status">
    <NoticeBox v-if="message">{{ message }}</NoticeBox>
  </div>
</template>

<style scoped>
/* 문구가 없을 때 .stack의 간격(20px)이 한 번 더 생기지 않게 한다 */
div:empty {
  margin-bottom: -20px;
}
</style>
