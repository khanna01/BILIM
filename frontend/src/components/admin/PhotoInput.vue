<script setup>
import { onMounted, onUnmounted, useTemplateRef } from 'vue'
import { PHOTO_ACCEPT } from '@/utils/itemPhotos'

// 신규 등록은 미리보기에만 추가한다. 즉시 저장되는 수정 화면에서는 이 영역에
// 초점이 있을 때만 붙여넣기를 받고, 교체·삭제 버튼에서는 받지 않는다.
const props = defineProps({ disabled: Boolean, immediate: Boolean })
const emit = defineEmits(['files'])
const input = useTemplateRef('input')

function receive(files) {
  if (!props.disabled && files?.length) emit('files', [...files])
}

function choose(event) {
  receive(event.target.files)
  event.target.value = ''
}

function paste(event) {
  if (props.disabled || event.defaultPrevented || !event.clipboardData?.files.length) return
  if (props.immediate && !event.target.matches('.add, .photo-input')) return
  event.preventDefault()
  receive(event.clipboardData.files)
}

onMounted(() => {
  if (!props.immediate) document.addEventListener('paste', paste)
})
onUnmounted(() => document.removeEventListener('paste', paste))
</script>

<template>
  <div
    class="stack photo-input"
    :tabindex="immediate && !disabled ? 0 : undefined"
    role="group"
    :aria-label="$t('photo.title')"
    @dragover.prevent
    @drop.prevent="receive($event.dataTransfer?.files)"
    @paste="immediate && paste($event)"
  >
    <input ref="input" type="file" hidden multiple :accept="PHOTO_ACCEPT" :disabled="disabled" @change="choose" />
    <slot :open="() => input.click()" />
  </div>
</template>

<style scoped>
.photo-input {
  gap: 12px;
  font-size: 14px;
  border-radius: var(--radius);
}
.photo-input:focus {
  outline: 2px solid var(--color-primary);
  outline-offset: 4px;
}
</style>
