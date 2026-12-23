<script setup>
import { computed, ref, useTemplateRef } from 'vue'
import { addItemImages, deleteItemImage, replaceItemImage } from '@/api/adminItems'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { checkPhotos, MAX_PHOTOS, PHOTO_ACCEPT } from '@/utils/itemPhotos'
import PhotoInput from './PhotoInput.vue'
import PhotoGrid from './PhotoGrid.vue'

// 등록된 물품의 사진 추가·교체·삭제. 누르는 즉시 저장된다.
const props = defineProps({ item: { type: Object, required: true } })
// 실패해도 서버에는 반영됐을 수 있어(응답 시간 초과) 항상 다시 조회하게 한다.
const emit = defineEmits(['changed'])

const replaceInput = useTemplateRef('replaceInput')
const problem = ref('')
const busy = ref(false)
const deleting = ref(null) // 삭제할지 묻고 있는 사진
let replacing = null // 교체할 사진

const images = computed(() => props.item.images ?? [])
const room = computed(() => MAX_PHOTOS - images.value.length)

async function request(send) {
  busy.value = true
  problem.value = ''
  try {
    await send()
  } catch (error) {
    problem.value = toApiError(error).message
  } finally {
    busy.value = false
    emit('changed')
  }
}

function takeReplacement(event) {
  const files = [...event.target.files]
  event.target.value = '' // 같은 파일을 다시 골라도 change가 일어나게 한다
  problem.value = checkPhotos(files, 1)
  return problem.value ? [] : files
}

function add(files) {
  if (busy.value || deleting.value) return
  problem.value = checkPhotos(files, room.value)
  if (!problem.value) request(() => addItemImages(props.item.id, files))
}

function chooseReplacement(photo) {
  replacing = photo
  replaceInput.value.click()
}

function replace(event) {
  const [file] = takeReplacement(event)
  if (file) request(() => replaceItemImage(props.item.id, replacing.id, file))
}

async function remove() {
  await request(() => deleteItemImage(props.item.id, deleting.value.id))
  deleting.value = null
}
</script>

<template>
  <section class="card stack" aria-labelledby="photos-title">
    <div>
      <h2 id="photos-title">{{ $t('photo.title') }}</h2>
      <p class="muted">{{ $t('photo.hint') }}</p>
    </div>
    <PhotoInput v-slot="{ open }" immediate :disabled="busy || !!deleting" @files="add">
      <PhotoGrid v-slot="{ photo, number }" :photos="images"
                 :can-add="room > 0" :disabled="busy" @add="open()">
        <BaseButton
          size="sm"
          :disabled="busy"
          :aria-label="$t('photo.replaceOf', { number })"
          @click="chooseReplacement(photo)"
        >
          {{ $t('photo.replace') }}
        </BaseButton>
        <BaseButton
          size="sm"
          class="remove"
          variant="danger"
          :disabled="busy"
          :aria-label="$t('photo.deleteOf', { number })"
          @click="deleting = photo"
        >
          ×
        </BaseButton>
      </PhotoGrid>
      <NoticeBox v-if="problem" tone="danger">{{ problem }}</NoticeBox>
      <div class="row">
        <input ref="replaceInput" type="file" hidden :accept="PHOTO_ACCEPT" @change="replace" />
        <BaseButton v-if="images.length" :loading="busy" :disabled="room <= 0" @click="open()">
          {{ $t('photo.add') }}
        </BaseButton>
        <span class="muted">{{ $t('photo.limit', { count: images.length, max: MAX_PHOTOS }) }}</span>
      </div>
    </PhotoInput>

    <BaseModal
      :model-value="deleting !== null"
      :title="$t('photo.deleteTitle')"
      :busy="busy"
      @update:model-value="deleting = null"
    >
      <p>{{ $t('photo.deleteConfirm') }}</p>
      <template #footer>
        <BaseButton :disabled="busy" @click="deleting = null">{{ $t('common.cancel') }}</BaseButton>
        <BaseButton variant="danger" :loading="busy" @click="remove">{{ $t('photo.delete') }}</BaseButton>
      </template>
    </BaseModal>
  </section>
</template>

<style scoped>
h2 {
  font-size: 16px;
}

p {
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
