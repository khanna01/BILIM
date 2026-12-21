<script setup>
import { computed, onUnmounted, ref, useTemplateRef } from 'vue'
import { toApiError } from '@/api/errors'
import { deleteMyPhoto, saveMyPhoto, updateMyName } from '@/api/members'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { t } from '@/i18n'
import { focusFirstInvalid } from '@/utils/focus'
import { checkPhotos, PHOTO_ACCEPT } from '@/utils/itemPhotos'
import ProfileAvatar from './ProfileAvatar.vue'

// 내 정보 수정 창. 바꿀 수 있는 사진·이름과 바꿀 수 없는 이메일을 함께 보여 준다(F1307).
const props = defineProps({
  user: { type: Object, required: true }, // { name, email, profileImageUrl }
})
// updated: 사진만 먼저 저장됐을 때, saved: 모두 저장됐을 때. 둘 다 서버가 돌려준 새 내 정보를 넘긴다.
const emit = defineEmits(['close', 'updated', 'saved'])

const form = useTemplateRef('form')
const name = ref(props.user.name)
const nameError = ref('')
const errorMessage = ref('')
const saving = ref(false)

// 고른 사진은 저장을 눌러야 서버로 간다. 그 전에는 브라우저가 만든 임시 주소로 미리 보여 준다.
const input = useTemplateRef('input')
const chosen = ref(null) // { file, url }
const removing = ref(false)
const photoUrl = computed(() => {
  if (chosen.value) return chosen.value.url
  return removing.value ? null : props.user.profileImageUrl
})

function resetPhoto() {
  if (chosen.value) URL.revokeObjectURL(chosen.value.url)
  chosen.value = null
  removing.value = false
}
onUnmounted(resetPhoto)

function choosePhoto(event) {
  const [file] = event.target.files
  event.target.value = '' // 같은 파일을 다시 골라도 change가 일어나게 한다
  if (!file) return
  errorMessage.value = checkPhotos([file], 1)
  if (errorMessage.value) return
  resetPhoto()
  chosen.value = { file, url: URL.createObjectURL(file) }
}

function removePhoto() {
  errorMessage.value = ''
  resetPhoto()
  removing.value = Boolean(props.user.profileImageUrl) // 아직 저장하지 않은 사진이면 고른 것만 취소한다
}

function photoErrorOf(error) {
  // 서버 문구는 물품 사진 기준(한 번에 5장)이라 한 장짜리 문구로 바꾼다.
  return error.code === 'ITEM_IMAGE_TOO_LARGE' && chosen.value
    ? t('photo.tooLarge', { name: chosen.value.file.name })
    : error.message
}

// 사진과 이름은 요청이 따로라 한쪽만 저장될 수 있다. 바뀐 것만 사진 → 이름 순서로 보내고,
// 실패하면 거기서 멈춰 무엇이 저장됐는지 알린다. 다시 누르면 남은 것만 보낸다.
async function submit() {
  if (saving.value) return
  errorMessage.value = ''
  nameError.value = name.value ? '' : t('auth.nameRequired')
  if (nameError.value) {
    focusFirstInvalid(form.value)
    return
  }

  const photoChanged = Boolean(chosen.value) || removing.value
  const nameChanged = name.value !== props.user.name
  let me = props.user
  saving.value = true
  try {
    if (photoChanged) {
      try {
        me = chosen.value ? await saveMyPhoto(chosen.value.file) : await deleteMyPhoto()
      } catch (cause) {
        const reason = photoErrorOf(toApiError(cause))
        errorMessage.value = nameChanged ? t('myInfo.photoFailed', { reason }) : reason
        return
      }
      emit('updated', me)
      resetPhoto()
    }
    if (nameChanged) {
      try {
        me = await updateMyName(name.value)
      } catch (cause) {
        const reason = toApiError(cause).message
        errorMessage.value = photoChanged ? t('myInfo.nameFailed', { reason }) : reason
        return
      }
    }
    emit('saved', me)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <BaseModal
    :model-value="true"
    :title="$t('myInfo.edit')"
    :busy="saving"
    @update:model-value="emit('close')"
  >
    <form id="edit-my-info" ref="form" class="stack" novalidate @submit.prevent="submit">
      <div class="photo" role="group" :aria-label="$t('myInfo.photo')">
        <ProfileAvatar :name="user.name" :url="photoUrl" large />
        <div class="photo-tools">
          <input ref="input" type="file" hidden :accept="PHOTO_ACCEPT" @change="choosePhoto" />
          <BaseButton size="sm" :disabled="saving" @click="input.click()">{{ $t('myInfo.photoChoose') }}</BaseButton>
          <BaseButton v-if="photoUrl" size="sm" :disabled="saving" @click="removePhoto">
            {{ $t('myInfo.photoRemove') }}
          </BaseButton>
          <p class="muted">{{ $t('myInfo.photoHint') }}</p>
        </div>
      </div>
      <FormField v-slot="field" :label="$t('auth.name')" required :error="nameError">
        <input
          v-model.trim="name"
          v-bind="field"
          class="input"
          maxlength="100"
          autocomplete="name"
          autofocus
        />
      </FormField>
      <FormField
        v-slot="field"
        :label="$t('myInfo.emailReadonly')"
        :hint="$t('myInfo.emailHint')"
      >
        <input :value="user.email" v-bind="field" class="input" type="email" readonly />
      </FormField>
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
    </form>
    <template #footer>
      <BaseButton :disabled="saving" @click="emit('close')">{{ $t('common.cancel') }}</BaseButton>
      <BaseButton type="submit" form="edit-my-info" variant="primary" :loading="saving">
        {{ $t('common.save') }}
      </BaseButton>
    </template>
  </BaseModal>
</template>

<style scoped>
.input:read-only {
  background: var(--color-chip);
  color: var(--color-muted);
}

.photo {
  display: flex;
  align-items: center;
  gap: 16px;
}

.photo-tools {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.photo-tools .muted {
  width: 100%;
  font-size: 13px;
}
</style>
