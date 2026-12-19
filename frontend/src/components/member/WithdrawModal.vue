<script setup>
import { ref, useTemplateRef } from 'vue'
import { toApiError } from '@/api/errors'
import { withdraw } from '@/api/members'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { focusFirstInvalid } from '@/utils/focus'

// 회원 탈퇴 확인 창. 되돌릴 수 없으므로 결과를 먼저 알리고 비밀번호를 받는다.
const emit = defineEmits(['close', 'withdrawn'])

const form = useTemplateRef('form')
const password = ref('')
const passwordError = ref('')
const errorMessage = ref('')
const submitting = ref(false)

async function submit() {
  if (submitting.value) return
  errorMessage.value = ''
  passwordError.value = password.value.trim() ? '' : '현재 비밀번호를 입력해주세요.'
  if (passwordError.value) {
    focusFirstInvalid(form.value)
    return
  }

  submitting.value = true
  try {
    await withdraw(password.value)
    emit('withdrawn')
  } catch (error) {
    const { code, message } = toApiError(error)
    if (code === 'PASSWORD_MISMATCH') {
      passwordError.value = message
      focusFirstInvalid(form.value)
    } else if (code === 'FORBIDDEN') {
      // 서버 문구는 「접근 권한이 없습니다.」라 이유를 알 수 없다.
      errorMessage.value = '관리자 계정은 탈퇴할 수 없습니다.'
    } else if (code === 'NETWORK_ERROR') {
      // 서버는 탈퇴를 마쳤는데 응답만 받지 못했을 수 있다.
      errorMessage.value =
        '서버의 응답을 받지 못했습니다. 이미 탈퇴됐을 수 있으니 잠시 후 다시 로그인되는지 확인해 주세요.'
    } else {
      errorMessage.value = message
    }
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <BaseModal
    :model-value="true"
    title="회원 탈퇴"
    :busy="submitting"
    @update:model-value="emit('close')"
  >
    <form id="withdraw" ref="form" class="stack" novalidate @submit.prevent="submit">
      <NoticeBox tone="warning">
        <ul>
          <li>탈퇴하면 되돌릴 수 없고, 같은 이메일로 다시 가입할 수 없습니다.</li>
          <li>대여·반납 기록은 지워지지 않고 남습니다.</li>
          <li>관리자가 반납을 확인하지 않은 대여가 있으면 탈퇴할 수 없습니다.</li>
        </ul>
      </NoticeBox>
      <FormField v-slot="field" label="현재 비밀번호" :error="passwordError">
        <input
          v-model="password"
          v-bind="field"
          class="input"
          type="password"
          autocomplete="current-password"
          autofocus
        />
      </FormField>
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
    </form>
    <template #footer>
      <BaseButton :disabled="submitting" @click="emit('close')">취소</BaseButton>
      <BaseButton type="submit" form="withdraw" variant="danger" :loading="submitting">
        탈퇴하기
      </BaseButton>
    </template>
  </BaseModal>
</template>

<style scoped>
ul {
  padding-left: 18px;
  list-style: disc;
}
</style>
