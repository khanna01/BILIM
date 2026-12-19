<script setup>
import { reactive, ref, useTemplateRef } from 'vue'
import { toApiError } from '@/api/errors'
import { changePassword } from '@/api/members'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { focusFirstInvalid } from '@/utils/focus'
import { newPasswordError } from '@/utils/password'

// 비밀번호 변경 창. 성공하면 서버가 모든 로그인을 끊으므로 부모가 로그인 화면으로 보낸다.
const emit = defineEmits(['close', 'changed'])

const formElement = useTemplateRef('formElement')
const form = reactive({ currentPassword: '', newPassword: '', newPasswordConfirm: '' })
const errors = ref({})
const errorMessage = ref('')
const saving = ref(false)

function validate() {
  const result = {}
  if (!form.currentPassword.trim()) {
    result.currentPassword = '현재 비밀번호를 입력해주세요.'
  }
  const passwordError = newPasswordError(form.newPassword)
  if (passwordError) {
    result.newPassword = passwordError
  }
  if (form.newPassword !== form.newPasswordConfirm) {
    result.newPasswordConfirm = '비밀번호가 서로 다릅니다.'
  }
  return result
}

async function submit() {
  if (saving.value) return
  errorMessage.value = ''
  errors.value = validate()
  if (Object.keys(errors.value).length > 0) {
    focusFirstInvalid(formElement.value)
    return
  }

  saving.value = true
  try {
    await changePassword(form)
    emit('changed')
  } catch (error) {
    const { code, message } = toApiError(error)
    if (code === 'PASSWORD_MISMATCH') {
      errors.value = { currentPassword: message }
      focusFirstInvalid(formElement.value)
    } else if (code === 'NETWORK_ERROR') {
      // 서버는 바꿨는데 응답만 받지 못했을 수 있다.
      errorMessage.value =
        '서버의 응답을 받지 못했습니다. 이미 변경됐을 수 있으니 로그인이 풀리면 새 비밀번호로 로그인해 보세요.'
    } else {
      errorMessage.value = message
    }
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <BaseModal
    :model-value="true"
    title="비밀번호 변경"
    :busy="saving"
    @update:model-value="emit('close')"
  >
    <form id="change-password" ref="formElement" class="stack" novalidate @submit.prevent="submit">
      <NoticeBox>
        바꾸면 지금 쓰는 기기를 포함해 모든 기기에서 로그아웃됩니다. 새 비밀번호로 다시 로그인해
        주세요.
      </NoticeBox>
      <FormField v-slot="field" label="현재 비밀번호" :error="errors.currentPassword">
        <input
          v-model="form.currentPassword"
          v-bind="field"
          class="input"
          type="password"
          autocomplete="current-password"
          autofocus
        />
      </FormField>
      <FormField v-slot="field" label="새 비밀번호" :error="errors.newPassword">
        <input
          v-model="form.newPassword"
          v-bind="field"
          class="input"
          type="password"
          placeholder="8자 이상 20자 이하"
          autocomplete="new-password"
        />
      </FormField>
      <FormField v-slot="field" label="새 비밀번호 확인" :error="errors.newPasswordConfirm">
        <input
          v-model="form.newPasswordConfirm"
          v-bind="field"
          class="input"
          type="password"
          autocomplete="new-password"
        />
      </FormField>
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
    </form>
    <template #footer>
      <BaseButton :disabled="saving" @click="emit('close')">취소</BaseButton>
      <BaseButton type="submit" form="change-password" variant="primary" :loading="saving">
        변경하기
      </BaseButton>
    </template>
  </BaseModal>
</template>
