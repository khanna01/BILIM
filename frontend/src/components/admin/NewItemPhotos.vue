<script setup>
import { onUnmounted, ref } from 'vue'
import BaseButton from '@/components/common/BaseButton.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { checkPhotos, MAX_PHOTOS } from '@/utils/itemPhotos'
import PhotoInput from './PhotoInput.vue'
import PhotoGrid from './PhotoGrid.vue'

// 등록 전에 고른 사진. 아직 서버에 없으므로 브라우저가 만든 임시 주소로 미리 보여 준다.
const photos = defineModel({ type: Array, required: true }) // [{ id, url, file }]
const props = defineProps({ disabled: Boolean })

const problem = ref('')
let nextId = 1

function append(files) {
  if (props.disabled || !files.length) return
  problem.value = checkPhotos(
    files,
    MAX_PHOTOS - photos.value.length,
    photos.value.map(({ file }) => file),
  )
  if (problem.value) return
  photos.value = [
    ...photos.value,
    ...files.map((file) => ({ id: nextId++, file, url: URL.createObjectURL(file) })),
  ]
}

function move(from, to) {
  if (props.disabled || from === to) return
  const ordered = [...photos.value]
  const [photo] = ordered.splice(from, 1)
  ordered.splice(to, 0, photo)
  photos.value = ordered
}

function remove(photo) {
  URL.revokeObjectURL(photo.url)
  problem.value = ''
  photos.value = photos.value.filter(({ id }) => id !== photo.id)
}

onUnmounted(() => photos.value.forEach(({ url }) => URL.revokeObjectURL(url)))
</script>

<template>
  <PhotoInput v-slot="{ open }" class="drop" :disabled="disabled" @files="append">
    <p v-if="photos.length > 1" class="muted">{{ $t('photo.reorder') }}</p>
    <PhotoGrid v-slot="{ photo, number }" :photos="photos" reorderable @move="move"
               :can-add="photos.length < MAX_PHOTOS" :disabled="disabled" @add="open()">
      <select
        v-if="photos.length > 1"
        class="position"
        :value="number"
        :disabled="disabled"
        :aria-label="$t('photo.position', { number })"
        @change="move(number - 1, Number($event.target.value) - 1)"
      >
        <option v-for="n in photos.length" :key="n" :value="n">{{ n }}</option>
      </select>
      <BaseButton
        class="remove"
        size="sm"
        :disabled="disabled"
        :aria-label="$t('photo.removeOf', { number })"
        @click="remove(photo)"
      >
        ×
      </BaseButton>
    </PhotoGrid>
    <NoticeBox v-if="problem" tone="danger">{{ problem }}</NoticeBox>
    <div class="row">
      <BaseButton v-if="photos.length" :disabled="disabled || photos.length >= MAX_PHOTOS" @click="open()">
        {{ $t('photo.choose') }}
      </BaseButton>
      <slot />
      <span class="muted">{{ $t('photo.limit', { count: photos.length, max: MAX_PHOTOS }) }}</span>
    </div>
  </PhotoInput>
</template>

<style scoped>
.position {
  position: absolute;
  bottom: 5px;
  left: 5px;
  min-width: 44px;
  min-height: 32px;
  padding-inline: 6px;
  border-radius: var(--radius);
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text);
  font-size: 16px;
}

.row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.row .muted {
  font-size: 13px;
}
</style>
