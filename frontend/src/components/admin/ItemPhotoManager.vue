<script setup>
import { computed, ref, useTemplateRef } from 'vue'
import { addItemImages, deleteItemImage, replaceItemImage } from '@/api/adminItems'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { checkPhotos, MAX_PHOTOS, PHOTO_ACCEPT } from '@/utils/itemPhotos'
import PhotoGrid from './PhotoGrid.vue'

// 등록된 물품의 사진 추가·교체·삭제. 누르는 즉시 저장된다.
const props = defineProps({ item: { type: Object, required: true } })
// 실패해도 서버에는 반영됐을 수 있어(응답 시간 초과) 항상 다시 조회하게 한다.
const emit = defineEmits(['changed'])

const addInput = useTemplateRef('addInput')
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

function takeFiles(event, limit) {
  const files = [...event.target.files]
  event.target.value = '' // 같은 파일을 다시 골라도 change가 일어나게 한다
  problem.value = checkPhotos(files, limit)
  return problem.value ? [] : files
}

function add(event) {
  const files = takeFiles(event, room.value)
  if (files.length) request(() => addItemImages(props.item.id, files))
}

function chooseReplacement(photo) {
  replacing = photo
  replaceInput.value.click()
}

function replace(event) {
  const [file] = takeFiles(event, 1)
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
      <h2 id="photos-title">사진</h2>
      <p class="muted">첫 번째 사진이 대표 사진입니다. 바꾸면 바로 저장됩니다.</p>
    </div>
    <p v-if="images.length === 0" class="muted">등록된 사진이 없습니다.</p>
    <PhotoGrid v-slot="{ photo, number }" :photos="images">
      <BaseButton
        size="sm"
        :disabled="busy"
        :aria-label="`사진 ${number} 교체`"
        @click="chooseReplacement(photo)"
      >
        교체
      </BaseButton>
      <BaseButton
        size="sm"
        variant="danger"
        :disabled="busy"
        :aria-label="`사진 ${number} 삭제`"
        @click="deleting = photo"
      >
        삭제
      </BaseButton>
    </PhotoGrid>
    <NoticeBox v-if="problem" tone="danger">{{ problem }}</NoticeBox>
    <div class="row">
      <input ref="addInput" type="file" hidden multiple :accept="PHOTO_ACCEPT" @change="add" />
      <input ref="replaceInput" type="file" hidden :accept="PHOTO_ACCEPT" @change="replace" />
      <BaseButton :loading="busy" :disabled="room <= 0" @click="addInput.click()">사진 추가</BaseButton>
      <span class="muted">{{ images.length }} / {{ MAX_PHOTOS }}장 · JPG·PNG, 한 장에 5MB까지</span>
    </div>

    <BaseModal
      :model-value="deleting !== null"
      title="사진 삭제"
      :busy="busy"
      @update:model-value="deleting = null"
    >
      <p>이 사진을 삭제할까요? 되돌릴 수 없습니다.</p>
      <template #footer>
        <BaseButton :disabled="busy" @click="deleting = null">취소</BaseButton>
        <BaseButton variant="danger" :loading="busy" @click="remove">삭제</BaseButton>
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
