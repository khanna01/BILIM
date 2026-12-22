<script setup>
import { ref } from 'vue'
import { requestPasswordReset } from '@/api/auth'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import AuthLayout from '@/layouts/AuthLayout.vue'

// 비밀번호 찾기 1단계: 재설정 링크를 받을 이메일을 입력한다.
const email = ref('')
const requested = ref(false)
const errorMessage = ref('')
const submitting = ref(false)

async function submit() {
  if (submitting.value) return
  requested.value = false
  errorMessage.value = ''
  submitting.value = true
  try {
    await requestPasswordReset(email.value.trim())
    requested.value = true
  } catch (error) {
    errorMessage.value = toApiError(error).message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthLayout :title="$t('forgotPassword.title')" description="">
    <form class="stack" @submit.prevent="submit">
      <!-- 서버는 가입 여부를 알려 주지 않으므로 안내도 「가입된 이메일이라면」으로 한다 -->
      <div role="status" :class="{ waiting: !requested }">
        <NoticeBox v-if="requested">{{ $t('forgotPassword.requested') }}</NoticeBox>
      </div>
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>

      <FormField v-if="!requested" v-slot="field" :label="$t('ui.registeredEmail')">
        <input
          v-model="email"
          v-bind="field"
          class="input"
          type="email"
          :placeholder="$t('auth.emailPlaceholder')"
          autocomplete="username"
          maxlength="254"
          required
        />
      </FormField>

      <div class="buttons">
        <BaseButton v-if="!requested" type="submit" variant="primary" block :loading="submitting">
          {{ $t('forgotPassword.submit') }}
        </BaseButton>
        <BaseButton v-else block @click="requested = false">{{ $t('resetPassword.again') }}</BaseButton>
        <RouterLink class="text-link" :to="{ name: 'login' }">{{ $t('forgotPassword.toLogin') }}</RouterLink>
      </div>
    </form>
  </AuthLayout>
</template>

<style scoped>
form {
  margin-top: 24px;
}

/* 안내가 없을 때도 스크린 리더가 변경을 감지할 수 있도록 영역은 유지한다. */
.waiting {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip-path: inset(50%);
}

.buttons {
  display: grid;
  gap: 14px;
}

.buttons a {
  justify-self: center;
  padding: 8px;
}
</style>
