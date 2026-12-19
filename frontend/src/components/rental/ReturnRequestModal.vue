<script setup>
import { ref } from 'vue'
import { toApiError } from '@/api/errors'
import { requestReturn } from '@/api/rentals'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'

// 반납 신청 창(S05-M1). 부모가 v-if로 그리면 열리고, 닫히면 close를 알린다.
const props = defineProps({
  rental: { type: Object, required: true }, // { rentalId, itemName, managementCode }
})
const emit = defineEmits(['close', 'requested'])

const memberMessage = ref('')
const errorMessage = ref('')
const submitting = ref(false)

async function submit() {
  errorMessage.value = ''
  submitting.value = true
  try {
    await requestReturn(props.rental.rentalId, { memberMessage: memberMessage.value.trim() || undefined })
    emit('requested')
  } catch (error) {
    errorMessage.value = toApiError(error).message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <BaseModal
    :model-value="true"
    title="반납 신청"
    :busy="submitting"
    @update:model-value="emit('close')"
  >
    <p>
      <b>{{ rental.itemName }}</b> · {{ rental.managementCode }}
    </p>
    <p>물품과 구성품을 모두 챙겨 가져온 뒤 신청해 주세요.</p>
    <FormField v-slot="field" label="전달 사항">
      <textarea
        v-model="memberMessage"
        v-bind="field"
        class="input"
        maxlength="1000"
        placeholder="이상이 있다면 내용을 입력해 주세요."
      ></textarea>
    </FormField>
    <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
    <NoticeBox v-else>
      관리자가 확인하기 전까지는 대여가 유지됩니다. 기한 안에 신청하면 확인이 늦어져도 연체되지
      않습니다.
    </NoticeBox>
    <template #footer>
      <BaseButton :disabled="submitting" @click="emit('close')">취소</BaseButton>
      <BaseButton variant="primary" :loading="submitting" @click="submit">신청하기</BaseButton>
    </template>
  </BaseModal>
</template>
