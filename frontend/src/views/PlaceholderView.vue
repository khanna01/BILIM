<script setup>
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'

// 아직 만들지 않은 화면의 자리. 모든 경로가 채워지면 이 파일을 지운다.
const route = useRoute()
</script>

<template>
  <div class="stack">
    <PageHeader :title="route.meta.title" />
    <NoticeBox>준비 중인 화면입니다.</NoticeBox>
  </div>
</template>
