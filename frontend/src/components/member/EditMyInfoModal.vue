<script setup>
import { ref, useTemplateRef } from 'vue'
import { toApiError } from '@/api/errors'
import { updateMyName } from '@/api/members'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { focusFirstInvalid } from '@/utils/focus'

// 내 정보 수정 창. 바꿀 수 있는 이름과 바꿀 수 없는 이메일을 함께 보여 준다(F1307).
const props = defineProps({
  user: { type: Object, required: true }, // { name, email }
})
// saved: 서버가 돌려준 새 내 정보를 넘긴다.
const emit = defineEmits(['close', 'saved'])

const form = useTemplateRef('form')
const name = ref(props.user.name)
const nameError = ref('')
const errorMessage = ref('')
const saving = ref(false)

async function submit() {
  if (saving.value) return
  errorMessage.value = ''
  nameError.value = name.value ? '' : '이름을 입력해주세요.'
  if (nameError.value) {
    focusFirstInvalid(form.value)
    return
  }

  saving.value = true
  try {
    emit('saved', await updateMyName(name.value))
  } catch (error) {
    errorMessage.value = toApiError(error).message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <BaseModal
    :model-value="true"
    title="내 정보 수정"
    :busy="saving"
    @update:model-value="emit('close')"
  >
    <form id="edit-my-info" ref="form" class="stack" novalidate @submit.prevent="submit">
      <FormField v-slot="field" label="이름" required :error="nameError">
        <input
          v-model.trim="name"
          v-bind="field"
          class="input"
          maxlength="100"
          autocomplete="name"
          autofocus
        />
      </FormField>
      <FormField
        v-slot="field"
        label="이메일 (수정 불가)"
        hint="로그인에 쓰는 이메일이라 바꿀 수 없습니다."
      >
        <input :value="user.email" v-bind="field" class="input" type="email" readonly />
      </FormField>
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
    </form>
    <template #footer>
      <BaseButton :disabled="saving" @click="emit('close')">취소</BaseButton>
      <BaseButton type="submit" form="edit-my-info" variant="primary" :loading="saving">
        저장
      </BaseButton>
    </template>
  </BaseModal>
</template>

<style scoped>
.input:read-only {
  background: var(--color-chip);
  color: var(--color-muted);
}
</style>
