<script setup>
import { computed, ref, useTemplateRef, watch } from 'vue'
import { completeReturn } from '@/api/adminRentals'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { formatDateTime } from '@/utils/datetime'
import { focusFirstInvalid } from '@/utils/focus'

// 확인할 신청을 넣으면 열리고, 닫으면 null이 된다.
const request = defineModel('request', { type: Object, default: null })
// changed: 목록을 다시 불러와야 한다. 완료했으면 안내 문구를, 실패 뒤 닫았으면 빈 문자열을 넘긴다.
const emit = defineEmits(['changed'])

const form = useTemplateRef('form')
const itemStatus = ref('AVAILABLE')
const memo = ref('')
const memoError = ref('')
const failure = ref(null)
const saving = ref(false)

const open = computed({
  get: () => request.value !== null,
  set: (value) => {
    if (!value) close()
  },
})

watch(request, () => {
  itemStatus.value = 'AVAILABLE'
  memo.value = ''
  memoError.value = ''
  failure.value = null
})

// 실패한 뒤에는 이미 다른 관리자가 처리했거나 응답만 못 받았을 수 있어 목록을 새로 본다.
function close() {
  const failed = failure.value !== null
  request.value = null
  if (failed) emit('changed', '')
}

async function submit() {
  if (saving.value) return
  memoError.value =
    itemStatus.value === 'REPAIR' && !memo.value ? '어떤 이상이 있는지 적어 주세요.' : ''
  if (memoError.value) {
    focusFirstInvalid(form.value)
    return
  }

  saving.value = true
  failure.value = null
  try {
    const { itemName, returnRequestId } = request.value
    await completeReturn(returnRequestId, { itemStatus: itemStatus.value, memo: memo.value })
    request.value = null
    emit('changed', `${itemName} 반납을 완료했습니다.`)
  } catch (error) {
    failure.value = toApiError(error)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <BaseModal v-model="open" title="반납 신청 확인" :busy="saving">
    <form v-if="request" id="return-confirm" ref="form" class="stack" @submit.prevent="submit">
      <div>
        <b>{{ request.itemName }} · {{ request.managementCode }}</b>
        <p>{{ request.memberName }} / 반납 기한 {{ formatDateTime(request.dueAt) }}</p>
        <p class="muted">신청 {{ formatDateTime(request.requestedAt) }}</p>
      </div>
      <NoticeBox>회원 전달 사항: {{ request.memberMessage || '없음' }}</NoticeBox>
      <FormField v-slot="field" label="관리자 실물 확인 결과">
        <select v-model="itemStatus" v-bind="field" class="input">
          <option value="AVAILABLE">정상 (대여 가능으로 변경)</option>
          <option value="REPAIR">이상 있음 (수리 중으로 변경)</option>
        </select>
      </FormField>
      <FormField
        v-slot="field"
        label="처리 메모"
        :required="itemStatus === 'REPAIR'"
        :error="memoError"
        hint="회원에게 보이지 않습니다."
      >
        <textarea
          v-model.trim="memo"
          v-bind="field"
          class="input"
          maxlength="1000"
          placeholder="이상 있음 처리 시 필수"
        ></textarea>
      </FormField>
      <NoticeBox v-if="failure" tone="danger">
        {{ failure.message }} 창을 닫으면 최신 목록을 다시 불러옵니다.
      </NoticeBox>
    </form>
    <template #footer>
      <BaseButton :disabled="saving" @click="close">닫기</BaseButton>
      <BaseButton type="submit" form="return-confirm" variant="primary" :loading="saving">
        반납 완료
      </BaseButton>
    </template>
  </BaseModal>
</template>
