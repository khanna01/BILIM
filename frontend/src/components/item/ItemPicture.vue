<script setup>
import { computed, ref, watch } from 'vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import ItemIllustration from './ItemIllustration.vue'

// 물품 사진 자리. 사진이 없거나 열리지 않으면 분류별 기본 그림을 보여 준다.
const props = defineProps({
  item: { type: Object, required: true },
  large: Boolean, // 상세 화면용 큰 크기
})

// 첫 번째 사진이 대표 사진이다. 사진 API(#20)가 들어오기 전에는 images가 없다.
const photoUrl = computed(() => props.item.images?.[0]?.url)
const broken = ref(false)
watch(photoUrl, () => {
  broken.value = false
})

const BACKGROUNDS = {
  카메라: 'var(--color-picture-green)',
  노트북: 'var(--color-picture-purple)',
  '촬영 장비': 'var(--color-picture-sand)',
  음향: 'var(--color-picture-green)',
}
const background = computed(() => BACKGROUNDS[props.item.categoryName] ?? 'var(--color-picture)')
</script>

<template>
  <div class="picture" :class="{ large }" :style="{ background }">
    <img
      v-if="photoUrl && !broken"
      :src="photoUrl"
      :alt="$t('item.photoAlt', { name: item.name })"
      loading="lazy"
      @error="broken = true"
    />
    <ItemIllustration v-else :category="item.categoryName" />
    <StatusBadge kind="item" :value="item.status" />
  </div>
</template>

<style scoped>
.picture {
  position: relative;
  display: grid;
  place-items: center;
  min-height: 156px;
  overflow: hidden;
}

.large {
  min-height: 280px;
  border-radius: var(--radius-lg);
}

img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.badge {
  position: absolute;
  top: 12px;
  left: 12px;
}

@media (max-width: 720px) {
  .large {
    min-height: 200px;
  }
}
</style>
