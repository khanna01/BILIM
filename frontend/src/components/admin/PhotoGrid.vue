<script setup>
// 사진을 같은 크기로 늘어놓는다. 첫 번째가 대표 사진이고, 사진마다 둘 버튼은 슬롯에 넣는다.
import { computed, onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps({
  reorderable: Boolean,
  canAdd: Boolean,
  disabled: Boolean,
  photos: { type: Array, required: true }, // [{ id, url }]
})
const emit = defineEmits(['add', 'move'])
const pasteKey = /Mac|iPhone|iPad/.test(navigator.platform) ? '⌘' : 'Ctrl'
const enabled = computed(() => props.reorderable && !props.disabled && props.photos.length > 1)
const drag = ref(null)
let start = null
let timer

function cancel() {
  clearTimeout(timer)
  start = null
  drag.value = null
}

watch([enabled, () => props.photos], cancel)
onBeforeUnmount(cancel)

function begin(event, index) {
  if (!enabled.value || event.pointerType === 'touch' || event.button > 0) return
  cancel()
  if (event.touches && event.touches.length !== 1) return
  const point = event.touches?.[0] ?? event
  start = { index, x: point.clientX, y: point.clientY, grid: event.currentTarget.closest('ul') }
  if (event.touches) {
    timer = setTimeout(() => {
      drag.value = { index, x: start.x, y: start.y, target: index }
    }, 400)
  } else {
    event.currentTarget.setPointerCapture(event.pointerId)
  }
}

function move(event) {
  if (!start || event.pointerType === 'touch') return
  if (event.touches && event.touches.length !== 1) return cancel()
  const { clientX: x, clientY: y } = event.touches?.[0] ?? event
  if (!drag.value) {
    if (Math.hypot(x - start.x, y - start.y) < 6) return
    // 길게 누르기 전에 움직이면 브라우저가 스크롤을 처리한다.
    if (event.touches) return cancel()
  }
  if (event.cancelable) event.preventDefault()
  const tile = document.elementFromPoint(x, y)?.closest('[data-photo-index]')
  const target = tile?.parentElement === start.grid ? Number(tile.dataset.photoIndex) : -1
  drag.value = { index: start.index, x, y, target }
}

function finish(event) {
  if (event.pointerType === 'touch') return
  const current = drag.value
  cancel()
  if (!current || !enabled.value) return
  if (event.cancelable) event.preventDefault()
  if (current.target >= 0 && current.target !== current.index) {
    emit('move', current.index, current.target)
  }
}
</script>

<template>
  <ul v-if="photos.length || (reorderable && canAdd)">
    <li v-for="(photo, index) in photos" :key="photo.id" :data-photo-index="index"
        :class="{ movable: enabled, moving: drag?.index === index, target: drag?.target === index }">
      <img
        :src="photo.url" :alt="$t('photo.alt', { number: index + 1 })"
        :draggable="!reorderable"
        @pointerdown="begin($event, index)" @pointermove="move" @pointerup="finish"
        @lostpointercapture="$event.pointerType !== 'touch' && cancel()"
        @pointercancel="$event.pointerType !== 'touch' && cancel()"
        @touchstart="begin($event, index)" @touchmove="move" @touchend="finish" @touchcancel="cancel"
        @contextmenu="enabled && $event.preventDefault()"
      />
      <span v-if="index === 0" class="main">{{ $t('photo.main') }}</span>
      <div class="buttons"><slot :photo="photo" :number="index + 1" /></div>
    </li>
    <li v-if="canAdd" :class="{ empty: !photos.length }">
      <button type="button" class="add" :aria-label="photos.length ? $t('photo.add') : $t('photo.choose')" :disabled="disabled" @click="$emit('add')">
        <span aria-hidden="true">+</span>
        <template v-if="!photos.length">
          <span class="choose">{{ $t('photo.choose') }}</span>
          <span class="desktop-hint">{{ $t('photo.drop', { key: pasteKey }) }}</span>
        </template>
      </button>
    </li>
  </ul>
  <Teleport to="body">
    <img v-if="drag && photos[drag.index]" class="preview" alt=""
         :src="photos[drag.index].url" :style="{ left: drag.x + 'px', top: drag.y + 'px' }" />
  </Teleport>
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
.empty {
  width: 100%;
  max-width: none;
}

.empty .add {
  display: grid;
  place-content: center;
  justify-items: center;
  gap: 4px;
  background: var(--color-primary-soft);
  border-color: var(--color-primary);
}

.choose {
  color: var(--color-on-primary-soft);
  font-size: 15px;
  font-weight: 600;
}

.desktop-hint {
  font-size: 13px;
  color: var(--color-muted);
}

@media (pointer: coarse) {
  .desktop-hint { display: none; }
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

.movable img {
  cursor: grab;
  user-select: none;
  -webkit-touch-callout: none;
}
.movable .main { pointer-events: none; }
.moving img { opacity: 0.4; }
.target img { outline: 3px solid var(--color-primary); }
.preview {
  position: fixed;
  z-index: 100;
  width: 84px;
  height: 64px;
  transform: translate(-50%, -80%);
  pointer-events: none;
  box-shadow: var(--shadow-sm);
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
