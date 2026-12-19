<script setup>
import { USES_EXAMPLE_RENTALS } from '@/api/rentals'
import NoticeBox from '@/components/common/NoticeBox.vue'
</script>

<template>
  <NoticeBox v-if="USES_EXAMPLE_RENTALS" tone="warning">
    <b>예시 데이터</b> · 대여 기능은 아직 서버에 연결되지 않았습니다. 새로고침하면 처음으로 돌아갑니다.
  </NoticeBox>
</template>
