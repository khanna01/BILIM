<script setup>
import PasswordInput from '@/components/common/PasswordInput.vue'
import { ref, useTemplateRef } from 'vue'
import { toApiError } from '@/api/errors'
import { withdraw } from '@/api/members'
import GoogleButton from '@/components/auth/GoogleButton.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { t } from '@/i18n'
import { focusFirstInvalid } from '@/utils/focus'

// 회원 탈퇴 확인 창. 되돌릴 수 없으므로 결과를 먼저 알리고 비밀번호를 받는다.
// 비밀번호가 없는 회원은 가입할 때 쓴 구글 계정으로 다시 확인한다.
defineProps({
  hasPassword: { type: Boolean, required: true },
})
const emit = defineEmits(['close', 'withdrawn'])

const form = useTemplateRef('form')
const password = ref('')
const passwordError = ref('')
const errorMessage = ref('')
const submitting = ref(false)

async function submit() {
  if (submitting.value) return
  errorMessage.value = ''
  passwordError.value = password.value.trim() ? '' : t('changePassword.currentRequired')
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
      errorMessage.value = t('withdraw.adminForbidden')
    } else if (code === 'NETWORK_ERROR') {
      // 서버는 탈퇴를 마쳤는데 응답만 받지 못했을 수 있다.
      errorMessage.value = t('withdraw.noResponse')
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
    :title="$t('withdraw.title')"
    :busy="submitting"
    @update:model-value="emit('close')"
  >
    <form id="withdraw" ref="form" class="stack" novalidate @submit.prevent="submit">
      <NoticeBox class="withdraw-notice">
        <ul>
          <li>{{ $t('withdraw.irreversible') }}</li>
          <li>{{ $t('withdraw.historyKept') }}</li>
          <li>{{ $t('withdraw.rentalBlocks') }}</li>
        </ul>
      </NoticeBox>
      <template v-if="!hasPassword">
        <p>{{ $t('withdraw.confirmWithGoogle') }}</p>
        <GoogleButton action="withdraw" :label="$t('withdraw.googleButton')">
          <NoticeBox tone="danger">{{ $t('error.GOOGLE_UNAVAILABLE') }}</NoticeBox>
        </GoogleButton>
      </template>
      <FormField v-else v-slot="field" :label="$t('changePassword.current')" :error="passwordError">
        <PasswordInput
          v-model="password"
          v-bind="field"
          class="input"
          autocomplete="current-password"
          autofocus
        />
      </FormField>
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
    </form>
    <template #footer>
      <BaseButton :disabled="submitting" @click="emit('close')">{{ $t('common.cancel') }}</BaseButton>
      <BaseButton v-if="hasPassword" type="submit" form="withdraw" class="confirm-withdraw" variant="danger" :loading="submitting">
        {{ $t('withdraw.submit') }}
      </BaseButton>
    </template>
  </BaseModal>
</template>

<style scoped>
.withdraw-notice {
  --color-info-soft: var(--color-primary-soft);
  --color-info: var(--color-on-primary-soft);
}

ul {
  padding-left: 18px;
  list-style: disc;
}
.confirm-withdraw { border-color: var(--color-danger); }
</style>
