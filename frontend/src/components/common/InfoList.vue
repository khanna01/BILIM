<script setup>
defineProps({
  items: { type: Array, required: true }, // [{ label, value, emphasis? }]
})
</script>

<template>
  <dl>
    <div v-for="item in items" :key="item.label">
      <dt>
        <strong v-if="item.emphasis">{{ item.label }}</strong>
        <template v-else>{{ item.label }}</template>
      </dt>
      <dd>
        <strong v-if="item.emphasis">{{ item.value ?? '-' }}</strong>
        <template v-else>{{ item.value ?? '-' }}</template>
      </dd>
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

strong {
  font-size: 15px;
}
</style>
