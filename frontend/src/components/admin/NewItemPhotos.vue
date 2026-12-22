<script setup>
import { onMounted, onUnmounted, ref, useTemplateRef } from 'vue'
import BaseButton from '@/components/common/BaseButton.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { checkPhotos, MAX_PHOTOS, PHOTO_ACCEPT } from '@/utils/itemPhotos'
import PhotoGrid from './PhotoGrid.vue'

// 등록 전에 고른 사진. 아직 서버에 없으므로 브라우저가 만든 임시 주소로 미리 보여 준다.
const photos = defineModel({ type: Array, required: true }) // [{ id, url, file }]
const props = defineProps({ disabled: Boolean })

const input = useTemplateRef('input')
const problem = ref('')
let nextId = 1

function add(event) {
  const files = [...event.target.files]
  event.target.value = '' // 같은 파일을 다시 골라도 change가 일어나게 한다
  append(files)
}

function paste(event) {
  if (event.defaultPrevented || !event.clipboardData?.files.length || props.disabled) return
  event.preventDefault()
  append([...event.clipboardData.files])
}

onMounted(() => document.addEventListener('paste', paste))
onUnmounted(() => document.removeEventListener('paste', paste))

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

function remove(photo) {
  URL.revokeObjectURL(photo.url)
  problem.value = ''
  photos.value = photos.value.filter(({ id }) => id !== photo.id)
}

onUnmounted(() => photos.value.forEach(({ url }) => URL.revokeObjectURL(url)))
</script>

<template>
  <div class="stack drop" @dragover.prevent @drop.prevent="append([...$event.dataTransfer.files])">
    <p class="muted">{{ $t('photo.drop') }}</p>
    <PhotoGrid v-slot="{ photo, number }" :photos="photos"
               :can-add="photos.length < MAX_PHOTOS" :disabled="disabled" @add="input.click()">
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
.drop {
  padding: 12px;
  border: 1px dashed var(--color-field);
  border-radius: var(--radius);
  font-size: 14px;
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
