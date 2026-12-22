<script setup>
// 표의 물품 칸: 물품명 아래에 관리번호
defineProps({
  name: { type: String, required: true },
  code: { type: String, required: true },
})
</script>

<template>
  <b>{{ name }}</b>
  <span class="code muted"><span class="label">{{ $t('item.managementCode') }} · </span>{{ code }}</span>
</template>

<style scoped>
.code {
  display: block;
  overflow-wrap: anywhere;
  font-size: 13px;
}
.label {
  display: none;
}

@media (max-width: 920px) {
  b {
    font-size: 16px;
  }

  .label {
    display: inline;
  }
}
</style>
