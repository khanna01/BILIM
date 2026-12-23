<script setup>
import PasswordInput from '@/components/common/PasswordInput.vue'
import { computed, reactive, ref, useTemplateRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { resetPassword } from '@/api/auth'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { t } from '@/i18n'
import AuthLayout from '@/layouts/AuthLayout.vue'
import { useAuthStore } from '@/stores/auth'
import { focusFirstInvalid } from '@/utils/focus'
import { newPasswordError } from '@/utils/password'

// 비밀번호 찾기 2단계: 메일의 링크(/reset-password#token=...)로 들어와 새 비밀번호를 정한다.
// 다른 계정으로 로그인한 브라우저에서도 열 수 있어야 하므로 로그인 여부를 따지지 않는다.
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const token = computed(() => new URLSearchParams(route.hash.slice(1)).get('token') ?? '')

const formElement = useTemplateRef('formElement')
const form = reactive({ newPassword: '', newPasswordConfirm: '' })
const errors = ref({})
const errorMessage = ref('')
const submitting = ref(false)
const invalidLink = ref(false)
const canReset = computed(() => token.value && !invalidLink.value)

// 같은 탭에서 새 메일의 링크를 열면 이전 링크의 오류와 입력값을 지운다.
watch(token, () => {
  invalidLink.value = false
  errorMessage.value = ''
  errors.value = {}
  form.newPassword = ''
  form.newPasswordConfirm = ''
})

function validate() {
  const result = {}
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
  if (submitting.value || !canReset.value) return
  errorMessage.value = ''
  errors.value = validate()
  if (Object.keys(errors.value).length > 0) {
    focusFirstInvalid(formElement.value)
    return
  }

  const submittedToken = token.value
  submitting.value = true
  try {
    await resetPassword({ token: submittedToken, newPassword: form.newPassword })
    // 서버가 모든 로그인을 끊었으므로 이 브라우저에 남은 토큰도 지운다.
    auth.clear()
    router.replace({ name: 'login', query: { passwordChanged: '1' } })
  } catch (error) {
    if (token.value !== submittedToken) return
    const { code, message } = toApiError(error)
    invalidLink.value = code === 'INVALID_RESET_TOKEN'
    // 서버는 바꿨는데 응답만 받지 못했을 수 있다.
    errorMessage.value = code === 'NETWORK_ERROR' ? t('resetPassword.noResponse') : message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthLayout :title="$t('resetPassword.title')" :description="canReset ? $t('resetPassword.description') : ''">
    <form ref="formElement" class="stack" novalidate @submit.prevent="submit">
      <NoticeBox v-if="!token" tone="danger">{{ $t('resetPassword.noToken') }}</NoticeBox>
      <NoticeBox v-else-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>

      <template v-if="canReset">
        <FormField v-slot="field" :label="$t('changePassword.new')" :hint="$t('auth.passwordRule')" :error="errors.newPassword">
          <PasswordInput
            v-model="form.newPassword"
            v-bind="field"
            class="input"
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
        <BaseButton type="submit" variant="primary" block :loading="submitting">
          {{ $t('resetPassword.submit') }}
        </BaseButton>
        <RouterLink class="text-link" :to="{ name: 'forgot-password' }">
          {{ $t('resetPassword.again') }}
        </RouterLink>
      </template>
      <BaseButton v-else :to="{ name: 'forgot-password' }" variant="primary" block>
        {{ $t('resetPassword.again') }}
      </BaseButton>
    </form>
  </AuthLayout>
</template>

<style scoped>
form {
  margin-top: 24px;
}

.text-link {
  align-self: center;
  padding: 8px;
}
</style>
