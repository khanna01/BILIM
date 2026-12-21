<script setup>
import { onUnmounted, ref, useTemplateRef } from 'vue'
import BaseButton from '@/components/common/BaseButton.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { checkPhotos, MAX_PHOTOS, PHOTO_ACCEPT } from '@/utils/itemPhotos'
import PhotoGrid from './PhotoGrid.vue'

// 등록 전에 고른 사진. 아직 서버에 없으므로 브라우저가 만든 임시 주소로 미리 보여 준다.
const photos = defineModel({ type: Array, required: true }) // [{ id, url, file }]
defineProps({ disabled: Boolean })

const input = useTemplateRef('input')
const problem = ref('')
let nextId = 1

function add(event) {
  const files = [...event.target.files]
  event.target.value = '' // 같은 파일을 다시 골라도 change가 일어나게 한다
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

function remove(photo) {
  URL.revokeObjectURL(photo.url)
  problem.value = ''
  photos.value = photos.value.filter(({ id }) => id !== photo.id)
}

onUnmounted(() => photos.value.forEach(({ url }) => URL.revokeObjectURL(url)))
</script>

<template>
  <div class="stack">
    <PhotoGrid v-slot="{ photo, number }" :photos="photos">
      <BaseButton
        size="sm"
        :disabled="disabled"
        :aria-label="$t('photo.removeOf', { number })"
        @click="remove(photo)"
      >
        {{ $t('photo.remove') }}
      </BaseButton>
    </PhotoGrid>
    <NoticeBox v-if="problem" tone="danger">{{ problem }}</NoticeBox>
    <div class="row">
      <input ref="input" type="file" hidden multiple :accept="PHOTO_ACCEPT" @change="add" />
      <BaseButton :disabled="disabled || photos.length >= MAX_PHOTOS" @click="input.click()">
        {{ $t('photo.choose') }}
      </BaseButton>
      <slot />
      <span class="muted">{{ $t('photo.limit', { count: photos.length, max: MAX_PHOTOS }) }}</span>
    </div>
  </div>
</template>

<style scoped>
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
