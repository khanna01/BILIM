<script setup>
import { computed, onBeforeUnmount, ref, useTemplateRef } from 'vue'
import BaseModal from '@/components/common/BaseModal.vue'
import ItemPicture from './ItemPicture.vue'

// 물품 상세의 사진. 여러 장이면 휴대폰은 옆으로 밀고, 컴퓨터는 화살표를 눌러 넘긴다.
const props = defineProps({
  item: { type: Object, required: true },
})

// 사진이 없으면 기본 그림 한 장을 보여 준다.
const photos = computed(() => (props.item.images?.length ? props.item.images.map(({ url }) => url) : [null]))
const total = computed(() => photos.value.length)

const enlarged = ref(null)
const track = useTemplateRef('track')
const current = ref(0) // 지금 보이는 사진
let target = 0 // 화살표로 가려는 사진. 넘어가는 도중에 또 눌러도 거기서부터 센다
let settleTimer = null

function onScroll() {
  const { scrollLeft, clientWidth } = track.value
  if (!clientWidth) return
  // 아이폰은 끝에서 더 밀면 범위를 잠깐 벗어난다
  current.value = Math.min(Math.max(Math.round(scrollLeft / clientWidth), 0), total.value - 1)
  clearTimeout(settleTimer)
  settleTimer = setTimeout(() => {
    target = current.value
  }, 150)
}
onBeforeUnmount(() => clearTimeout(settleTimer))

function move(step) {
  target = (target + step + total.value) % total.value // 마지막 다음은 첫 장
  track.value.scrollTo({ left: target * track.value.clientWidth })
}
</script>

<template>
  <div class="gallery">
    <div ref="track" class="track" @scroll.passive="onScroll">
      <ItemPicture
        v-for="(url, index) in photos"
        :key="index"
        v-slot="{ broken }"
        class="photo"
        :item="item"
        :url="url"
        :alt="total > 1 ? $t('item.photoAltOf', { name: item.name, n: index + 1, total }) : null"
      >
        <button v-if="url && !broken" type="button" class="zoom" :aria-label="$t('item.enlarge')" @click="enlarged = url" />
      </ItemPicture>
    </div>
    <BaseModal class="viewer" :model-value="!!enlarged" :title="item.name" @update:model-value="enlarged = null">
      <img v-if="enlarged" :src="enlarged" :alt="$t('item.photoAlt', { name: item.name })" />
    </BaseModal>
    <template v-if="total > 1">
      <button
        type="button"
        class="previous"
        :aria-label="$t('item.previousPhoto')"
        @click="move(-1)"
      >
        ‹
      </button>
      <button
        type="button"
        class="next"
        :aria-label="$t('item.nextPhoto')"
        @click="move(1)"
      >
        ›
      </button>
      <span class="count" aria-live="polite">{{ current + 1 }} / {{ total }}</span>
    </template>
  </div>
</template>

<style scoped>
.gallery {
  position: relative;
  min-height: 560px;
}

.track {
  position: absolute;
  inset: 0;
  display: flex;
  overflow-x: auto;
  overscroll-behavior-x: contain; /* 끝까지 밀어도 이전 페이지로 가지 않게 */
  scroll-snap-type: x mandatory;
  scrollbar-width: none;
}

.photo {
  flex: 0 0 100%;
  scroll-snap-align: center;
}

.zoom {
  position: absolute;
  inset: 0;
  width: 100%;
  border: 0;
  background: transparent;
  cursor: zoom-in;
}
.zoom:focus-visible { outline-offset: -4px; }
.viewer {
  width: min(1120px, calc(100vw - 20px));
}
.viewer img {
  width: 100%;
  max-height: 75dvh;
  object-fit: contain;
}
.previous, .next {
  position: absolute;
  top: calc(50% - 20px);
  width: 40px;
  height: 40px;
  padding: 0 0 3px;
  border: 0;
  border-radius: 50%;
  background: rgb(255 255 255 / 90%);
  box-shadow: 0 1px 4px rgb(0 0 0 / 25%);
  color: #201b25;
  font-size: 22px;
  line-height: 1;
  cursor: pointer;
}

.previous {
  left: 12px;
}

.next {
  right: 12px;
}

.count {
  position: absolute;
  right: 12px;
  bottom: 12px;
  padding: 2px 10px;
  border-radius: 99px;
  background: rgb(0 0 0 / 58%);
  color: #fff;
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}

@media (prefers-reduced-motion: no-preference) {
  .track {
    scroll-behavior: smooth;
  }
}

@media (max-width: 720px) {
  .gallery {
    min-height: 0;
    aspect-ratio: 4 / 3;
  }
}

/* 손가락으로 미는 기기에는 화살표가 필요 없다 */
@media (hover: none) and (pointer: coarse) {
  .previous, .next {
    display: none;
  }
}
</style>
