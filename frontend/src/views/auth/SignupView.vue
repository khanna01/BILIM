<script setup>
import PasswordInput from '@/components/common/PasswordInput.vue'
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { toApiError } from '@/api/errors'
import { useAuthStore } from '@/stores/auth'
import { signup } from '@/api/members'
import BaseButton from '@/components/common/BaseButton.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { t } from '@/i18n'
import AuthLayout from '@/layouts/AuthLayout.vue'
import { newPasswordError } from '@/utils/password'

const auth = useAuthStore()
const router = useRouter()

const form = reactive({ email: '', password: '', passwordConfirm: '', name: '' })
const errors = ref({})
const errorMessage = ref('')
const submitting = ref(false)

// 서버(SignupRequest)의 규칙을 화면에서 먼저 확인해 어느 칸이 틀렸는지 알려 준다.
// 서버는 첫 번째 오류 문구 하나만 주고 어느 칸인지는 알려 주지 않는다.
function validate() {
  const result = {}
  if (!/^[^\s@]+@[^\s@]+$/.test(form.email.trim())) {
    result.email = t('auth.emailInvalid')
  }
  const passwordError = newPasswordError(form.password)
  if (passwordError) {
    result.password = passwordError
  }
  if (form.password !== form.passwordConfirm) {
    result.passwordConfirm = t('auth.passwordDifferent')
  }
  if (!form.name.trim()) {
    result.name = t('auth.nameRequired')
  }
  return result
}

async function submit() {
  errorMessage.value = ''
  errors.value = validate()
  if (Object.keys(errors.value).length > 0) return

  submitting.value = true
  try {
    const credentials = { email: form.email.trim().toLowerCase(), password: form.password }
    await signup({ name: form.name.trim(), ...credentials })
    // 가입은 이미 완료됐다. 로그인만 실패했다면 다시 가입할 필요가 없다.
    try {
      await auth.login(credentials)
    } catch {
      return router.replace({ name: 'login', query: { joined: '1' } })
    }
    router.replace({ name: 'items' })
  } catch (error) {
    const { code, message } = toApiError(error)
    if (code === 'DUPLICATE_EMAIL') {
      errors.value = { email: message }
    } else {
      errorMessage.value = message
    }
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthLayout :title="$t('signup.title')" :description="$t('signup.description')">
    <!-- novalidate: 브라우저 말풍선 대신 칸 아래에 우리 문구를 보여 준다 -->
    <form class="stack" novalidate @submit.prevent="submit">
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>

      <FormField v-slot="field" :label="$t('auth.email')" :error="errors.email">
        <input
          v-model="form.email"
          v-bind="field"
          class="input"
          type="email"
          :placeholder="$t('auth.emailPlaceholder')"
          autocomplete="username"
          maxlength="254"
        />
      </FormField>
      <FormField v-slot="field" :label="$t('auth.password')" inline-hint :hint="$t('auth.passwordRule')" :error="errors.password">
        <PasswordInput
          v-model="form.password"
          :placeholder="$t('auth.passwordPlaceholder')"
          v-bind="field"
          class="input"
          autocomplete="new-password"
        />
      </FormField>
      <FormField v-slot="field" :label="$t('auth.passwordConfirm')" :error="errors.passwordConfirm">
        <PasswordInput
          v-model="form.passwordConfirm"
          :placeholder="$t('auth.confirmPlaceholder')"
          v-bind="field"
          class="input"
          autocomplete="new-password"
        />
      </FormField>
      <FormField v-slot="field" :label="$t('auth.name')" :error="errors.name">
        <input
          v-model="form.name"
          v-bind="field"
          class="input"
          :placeholder="$t('auth.namePlaceholder')"
          autocomplete="name"
          maxlength="100"
        />
      </FormField>

      <div class="buttons">
        <BaseButton type="submit" variant="primary" block :loading="submitting">
          {{ $t('signup.submit') }}
        </BaseButton>
        <p class="switch">
          {{ $t('signup.hasAccount') }}
          <RouterLink class="text-link" :to="{ name: 'login' }">{{ $t('signup.toLogin') }}</RouterLink>
        </p>
      </div>
    </form>
  </AuthLayout>
</template>

<style scoped>
form {
  margin-top: 24px;
}

.buttons {
  display: grid;
  gap: 12px;
}

.switch {
  margin-top: 6px;
  color: var(--color-muted);
  text-align: center;
}

@media (max-width: 720px) and (max-height: 740px) {
  form { margin-top: 16px; gap: 14px; }
  .buttons { gap: 6px; }
}
</style>
