<script setup>
import { CAN_REQUEST_RENTAL, USES_EXAMPLE_RENTALS } from '@/api/rentals'
import NoticeBox from '@/components/common/NoticeBox.vue'
</script>

<template>
  <NoticeBox v-if="USES_EXAMPLE_RENTALS" tone="warning">
    <template v-if="CAN_REQUEST_RENTAL">
      <b>예시 데이터</b> · 대여 기능은 아직 서버에 연결되지 않았습니다. 새로고침하면 처음으로
      돌아갑니다.
    </template>
    <template v-else>
      <b>준비 중</b> · 온라인 대여와 반납 신청은 아직 이용할 수 없습니다. 화면에 보이는 대여 건수와
      내역은 예시입니다.
    </template>
  </NoticeBox>
</template>
