<script setup>
// 사진을 같은 크기로 늘어놓는다. 첫 번째가 대표 사진이고, 사진마다 둘 버튼은 슬롯에 넣는다.
defineProps({
  canAdd: Boolean,
  disabled: Boolean,
  photos: { type: Array, required: true }, // [{ id, url }]
})
defineEmits(['add'])
</script>

<template>
  <ul v-if="photos.length">
    <li v-for="(photo, index) in photos" :key="photo.id">
      <img :src="photo.url" :alt="$t('photo.alt', { number: index + 1 })" />
      <span v-if="index === 0" class="main">{{ $t('photo.main') }}</span>
      <div class="buttons"><slot :photo="photo" :number="index + 1" /></div>
    </li>
    <li v-if="canAdd">
      <button type="button" class="add" :aria-label="$t('photo.add')" :disabled="disabled" @click="$emit('add')">+</button>
    </li>
  </ul>
</template>

<style scoped>
ul {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

li {
  position: relative;
  width: 148px;
  max-width: calc(50% - 6px);
}

.add {
  width: 100%;
  height: 112px;
  border: 2px dashed var(--color-field);
  border-radius: var(--radius);
  background: var(--color-surface-soft);
  color: var(--color-primary);
  font-size: 30px;
  cursor: pointer;
}
.buttons :deep(.remove) {
  position: absolute;
  top: 4px;
  right: 4px;
  width: 34px;
  min-height: 34px;
  padding: 0;
  border-radius: 50%;
  font-size: 20px;
}
img {
  max-width: 100%;
  display: block;
  width: 148px;
  height: 112px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface-soft);
  object-fit: cover;
}

.main {
  position: absolute;
  top: 6px;
  left: 6px;
  padding: 1px 7px;
  border-radius: var(--radius-sm);
  background: var(--color-ink);
  color: var(--color-on-ink);
  font-size: 12px;
}

.buttons {
  display: flex;
  gap: 4px;
  margin-top: 6px;
}
</style>
