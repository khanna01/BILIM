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
  if (submitting.value) return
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
    :title="$t('rental.returnTitle')"
    :busy="submitting"
    @update:model-value="emit('close')"
  >
    <p>
      <b>{{ rental.itemName }}</b><br />
      <small class="muted">{{ rental.managementCode }}</small>
    </p>
    <p>{{ $t('rental.returnGuide') }}</p>
    <FormField v-slot="field" :label="$t('rental.message')">
      <textarea rows="3"
        v-model="memberMessage"
        v-bind="field"
        class="input"
        maxlength="1000"
        :placeholder="$t('rental.messagePlaceholder')"
      ></textarea>
    </FormField>
    <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
    <NoticeBox v-else>{{ $t('rental.returnNotice') }}</NoticeBox>
    <template #footer>
      <BaseButton :disabled="submitting" @click="emit('close')">{{ $t('common.cancel') }}</BaseButton>
      <BaseButton variant="primary" :loading="submitting" @click="submit">{{ $t('rental.requestReturn') }}</BaseButton>
    </template>
  </BaseModal>
</template>
