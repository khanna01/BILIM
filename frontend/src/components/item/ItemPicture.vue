<script setup>
import { ref, watch } from 'vue'
import ItemIllustration from './ItemIllustration.vue'

// 물품 사진 한 장. 사진이 없거나 열리지 않으면 분류별 기본 그림을 보여 준다.
const props = defineProps({
  item: { type: Object, required: true },
  url: { type: String, default: null },
  alt: { type: String, default: null }, // 비우면 '○○ 사진'
})

const broken = ref(false)
watch(
  () => props.url,
  () => {
    broken.value = false
  },
)
</script>

<template>
  <div class="picture">
    <img
      v-if="url && !broken"
      :src="url"
      :alt="alt ?? $t('item.photoAlt', { name: item.name })"
      loading="lazy"
      @error="broken = true"
    />
    <ItemIllustration v-else :category="item.categoryName" />
    <!-- 사진 위에 겹쳐 놓을 것 -->
    <slot :broken="broken" />
  </div>
</template>

<style scoped>
.picture {
  position: relative;
  display: grid;
  place-items: center;
  overflow: hidden;
  background: var(--color-picture);
}

img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
</style>
