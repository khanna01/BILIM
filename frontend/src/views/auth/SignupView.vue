<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { toApiError } from '@/api/errors'
import { signup } from '@/api/members'
import BaseButton from '@/components/common/BaseButton.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import AuthLayout from '@/layouts/AuthLayout.vue'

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
    result.email = '올바른 이메일 형식이 아닙니다.'
  }
  if (form.password.length < 8 || form.password.length > 20) {
    result.password = '비밀번호는 8자 이상 20자 이하로 입력해주세요.'
  } else if (!/^[!-~]*$/.test(form.password)) {
    result.password = '비밀번호에는 영문, 숫자, 특수문자만 사용할 수 있습니다.'
  }
  if (form.password !== form.passwordConfirm) {
    result.passwordConfirm = '비밀번호가 서로 다릅니다.'
  }
  if (!form.name.trim()) {
    result.name = '이름을 입력해주세요.'
  }
  return result
}

async function submit() {
  errorMessage.value = ''
  errors.value = validate()
  if (Object.keys(errors.value).length > 0) return

  submitting.value = true
  try {
    await signup({ name: form.name.trim(), email: form.email.trim(), password: form.password })
    router.push({ name: 'login', query: { joined: '1' } })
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
  <AuthLayout title="빌림 시작하기" description="회원 계정을 만들어 물품을 이용하세요.">
    <!-- novalidate: 브라우저 말풍선 대신 칸 아래에 우리 문구를 보여 준다 -->
    <form class="stack" novalidate @submit.prevent="submit">
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>

      <FormField v-slot="field" label="이메일" :error="errors.email">
        <input
          v-model="form.email"
          v-bind="field"
          class="input"
          type="email"
          placeholder="이메일을 입력하세요"
          autocomplete="username"
          maxlength="254"
        />
      </FormField>
      <FormField v-slot="field" label="비밀번호" :error="errors.password">
        <input
          v-model="form.password"
          v-bind="field"
          class="input"
          type="password"
          placeholder="8자 이상 20자 이하"
          autocomplete="new-password"
        />
      </FormField>
      <FormField v-slot="field" label="비밀번호 확인" :error="errors.passwordConfirm">
        <input
          v-model="form.passwordConfirm"
          v-bind="field"
          class="input"
          type="password"
          autocomplete="new-password"
        />
      </FormField>
      <FormField v-slot="field" label="이름" :error="errors.name">
        <input
          v-model="form.name"
          v-bind="field"
          class="input"
          placeholder="이름을 입력하세요"
          autocomplete="name"
          maxlength="100"
        />
      </FormField>

      <div class="buttons">
        <BaseButton type="submit" variant="primary" block :loading="submitting">회원가입</BaseButton>
        <BaseButton :to="{ name: 'login' }" block>이미 가입했나요? 로그인</BaseButton>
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
