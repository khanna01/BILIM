<script setup>
import PasswordInput from '@/components/common/PasswordInput.vue'
import { reactive, ref, useTemplateRef } from 'vue'
import { toApiError } from '@/api/errors'
import { changePassword } from '@/api/members'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { t } from '@/i18n'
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
    result.currentPassword = t('changePassword.currentRequired')
  }
  const passwordError = newPasswordError(form.newPassword)
  if (passwordError) {
    result.newPassword = passwordError
  }
  if (form.newPassword !== form.newPasswordConfirm) {
    result.newPasswordConfirm = t('auth.passwordDifferent')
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
      errorMessage.value = t('changePassword.noResponse')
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
    :title="$t('changePassword.title')"
    :busy="saving"
    @update:model-value="emit('close')"
  >
    <form id="change-password" ref="formElement" class="stack" novalidate @submit.prevent="submit">
      <NoticeBox>{{ $t('changePassword.notice') }}</NoticeBox>
      <FormField v-slot="field" :label="$t('changePassword.current')" :error="errors.currentPassword">
        <PasswordInput
          v-model="form.currentPassword"
          v-bind="field"
          class="input"
          autocomplete="current-password"
          autofocus
        />
      </FormField>
      <FormField v-slot="field" :label="$t('changePassword.new') + ' · ' + $t('auth.passwordRule')" :error="errors.newPassword">
        <PasswordInput
          v-model="form.newPassword"
          v-bind="field"
          class="input"
          :placeholder="$t('auth.passwordPlaceholder')"
          autocomplete="new-password"
        />
      </FormField>
      <FormField v-slot="field" :label="$t('changePassword.newConfirm')" :error="errors.newPasswordConfirm">
        <PasswordInput
          v-model="form.newPasswordConfirm"
          v-bind="field"
          class="input"
          autocomplete="new-password"
        />
      </FormField>
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
    </form>
    <template #footer>
      <BaseButton :disabled="saving" @click="emit('close')">{{ $t('common.cancel') }}</BaseButton>
      <BaseButton type="submit" form="change-password" variant="primary" :loading="saving">
        {{ $t('changePassword.submit') }}
      </BaseButton>
    </template>
  </BaseModal>
</template>
