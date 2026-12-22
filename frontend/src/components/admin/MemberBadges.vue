<script setup>
import StatusBadge from '@/components/common/StatusBadge.vue'

// 회원 상태. 관리자 계정은 대여할 수 없는 계정이라 따로 알려 준다.
defineProps({ member: { type: Object, required: true } }) // { role, status }
</script>

<template>
  <span class="badges">
    <StatusBadge kind="member" :value="member.status" />
    <span v-if="member.role === 'ADMIN'" class="muted">{{ $t('nav.adminRole') }}</span>
  </span>
</template>

<style scoped>
.badges {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: 13px;
}
</style>
