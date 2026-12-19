<script setup>
// 이름과 값을 두 칸으로 늘어놓는다(물품 상세, 대여 상세, 내 정보).
defineProps({
  items: { type: Array, required: true }, // [{ label, value }]
})
</script>

<template>
  <dl>
    <div v-for="item in items" :key="item.label">
      <dt>{{ item.label }}</dt>
      <dd>{{ item.value ?? '-' }}</dd>
    </div>
  </dl>
</template>

<style scoped>
dl {
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 14px;
}

dl > div {
  display: grid;
  grid-template-columns: 110px 1fr;
  gap: 12px;
}

dt {
  color: var(--color-muted);
}
</style>
