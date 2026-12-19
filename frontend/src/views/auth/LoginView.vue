<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { toApiError } from '@/api/errors'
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
  <AuthLayout title="다시 만나 반가워요" description="회원 또는 관리자 계정으로 로그인하세요.">
    <form class="stack" @submit.prevent="submit">
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
      <NoticeBox v-else-if="route.query.expired" tone="warning">
        로그인이 만료되었습니다. 다시 로그인해 주세요.
      </NoticeBox>
      <NoticeBox v-else-if="route.query.joined">가입이 완료되었습니다. 로그인해 주세요.</NoticeBox>
      <NoticeBox v-else-if="route.query.passwordChanged">
        비밀번호를 변경했습니다. 새 비밀번호로 로그인해 주세요.
      </NoticeBox>
      <NoticeBox v-else-if="route.query.withdrawn">
        탈퇴가 완료되었습니다. 그동안 이용해 주셔서 감사합니다.
      </NoticeBox>

      <FormField v-slot="field" label="이메일">
        <input
          v-model="form.email"
          v-bind="field"
          class="input"
          type="email"
          placeholder="이메일을 입력하세요"
          autocomplete="username"
          required
        />
      </FormField>
      <FormField v-slot="field" label="비밀번호">
        <input
          v-model="form.password"
          v-bind="field"
          class="input"
          type="password"
          placeholder="비밀번호를 입력하세요"
          autocomplete="current-password"
          required
        />
      </FormField>

      <div class="buttons">
        <BaseButton type="submit" variant="primary" block :loading="submitting">로그인</BaseButton>
        <BaseButton :to="{ name: 'signup' }" block>계정이 없나요? 회원가입</BaseButton>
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
  gap: 14px;
}
</style>
