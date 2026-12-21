<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { toApiError } from '@/api/errors'
import GoogleButton from '@/components/auth/GoogleButton.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import AuthLayout from '@/layouts/AuthLayout.vue'
import { homeOf } from '@/router'
import { useAuthStore } from '@/stores/auth'
import { safeRedirect } from '@/utils/redirect'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const form = reactive({ email: '', password: '' })
const errorMessage = ref('')
const submitting = ref(false)

function submit() {
  return signIn(() => auth.login({ email: form.email.trim().toLowerCase(), password: form.password }))
}

async function signIn(login) {
  if (submitting.value) return
  errorMessage.value = ''
  submitting.value = true
  try {
    await login()
    router.replace(safeRedirect(route.query.redirect) ?? homeOf(auth))
  } catch (error) {
    errorMessage.value = toApiError(error).message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthLayout :title="$t('login.title')" :description="$t('login.description')">
    <form class="stack" @submit.prevent="submit">
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
      <NoticeBox v-else-if="route.query.expired" tone="warning">
        {{ $t('login.expired') }}
      </NoticeBox>
      <NoticeBox v-else-if="route.query.joined">{{ $t('login.joined') }}</NoticeBox>
      <NoticeBox v-else-if="route.query.passwordChanged">
        {{ $t('login.passwordChanged') }}
      </NoticeBox>
      <NoticeBox v-else-if="route.query.withdrawn">
        {{ $t('login.withdrawn') }}
      </NoticeBox>

      <FormField v-slot="field" :label="$t('auth.email')">
        <input
          v-model="form.email"
          v-bind="field"
          class="input"
          type="email"
          :placeholder="$t('auth.emailPlaceholder')"
          autocomplete="username"
          required
        />
      </FormField>
      <FormField v-slot="field" :label="$t('auth.password')">
        <input
          v-model="form.password"
          v-bind="field"
          class="input"
          type="password"
          :placeholder="$t('auth.passwordPlaceholder')"
          autocomplete="current-password"
          required
        />
      </FormField>
      <RouterLink class="forgot" :to="{ name: 'forgot-password' }">{{ $t('login.forgotPassword') }}</RouterLink>

      <div class="buttons">
        <BaseButton type="submit" variant="primary" block :loading="submitting">
          {{ $t('login.submit') }}
        </BaseButton>
        <BaseButton :to="{ name: 'signup' }" block>{{ $t('login.toSignup') }}</BaseButton>
        <GoogleButton @credential="(credential) => signIn(() => auth.loginWithGoogle(credential))" />
      </div>
    </form>
  </AuthLayout>
</template>

<style scoped>
form {
  margin-top: 24px;
}

.forgot {
  color: var(--color-primary);
  font-size: 14px;
}

.buttons {
  display: grid;
  gap: 14px;
}
</style>
