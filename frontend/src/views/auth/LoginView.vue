<script setup>
import PasswordInput from '@/components/common/PasswordInput.vue'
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

async function submit() {
  errorMessage.value = ''
  submitting.value = true
  try {
    await auth.login({ email: form.email.trim().toLowerCase(), password: form.password })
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
        <PasswordInput
          v-model="form.password"
          v-bind="field"
          class="input"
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
        <GoogleButton :label="$t('auth.continueWithGoogle')" :redirect="route.query.redirect" />
        <p class="switch">
          {{ $t('login.noAccount') }}
          <RouterLink class="text-link" :to="{ name: 'signup' }">{{ $t('login.toSignup') }}</RouterLink>
        </p>
      </div>
    </form>
  </AuthLayout>
</template>

<style scoped>
form {
  margin-top: 24px;
}

.forgot {
  align-self: flex-end;
  margin-top: -10px;
  color: var(--color-muted);
  font-size: 14px;
  text-decoration: underline;
  text-underline-offset: 3px;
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
</style>
