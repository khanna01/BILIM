<script setup>
import { onUnmounted, ref } from 'vue'
import { cancelReturn } from '@/api/rentals'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { formatDateTime, parseUtc } from '@/utils/datetime'

const props = defineProps({ rental: { type: Object, required: true } })
const emit = defineEmits(['close', 'finished'])
const submitting = ref(false)
const errorMessage = ref('')

// 기한 내 신청은 연체 표시가 멈추므로 취소 시점의 기한 경과 여부는 별도로 확인한다.
const due = parseUtc(props.rental.dueAt)
const pastDue = ref(Date.now() > due)
const timer = setInterval(() => { pastDue.value = Date.now() > due }, 1000)
onUnmounted(() => clearInterval(timer))

async function submit() {
  if (submitting.value) return
  submitting.value = true
  errorMessage.value = ''
  try {
    await cancelReturn(props.rental.rentalId, props.rental.pendingReturnRequestId)
    emit('finished', 'success')
  } catch (error) {
    const failure = toApiError(error)
    if (failure.code === 'RETURN_CONFLICT') emit('finished', 'conflict')
    else errorMessage.value = failure.message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <BaseModal
    :model-value="true"
    :title="$t('rental.cancelReturn')"
    :busy="submitting"
    @update:model-value="emit('close')"
  >
    <p>
      <b>{{ rental.itemName }}</b><br />
      <small class="muted">{{ rental.managementCode }}</small>
    </p>
    <p>{{ $t('rental.cancelQuestion') }}</p>
    <NoticeBox :tone="pastDue ? 'warning' : 'info'" aria-live="polite">
      <b>{{ $t('rental.dueAt') }} {{ formatDateTime(rental.dueAt) }}</b><br />
      {{ $t('rental.cancelGuide') }}
      {{ $t(pastDue ? 'rental.cancelOverdue' : 'rental.cancelActive') }}
    </NoticeBox>
    <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
    <template #footer>
      <BaseButton :disabled="submitting" @click="emit('close')">{{ $t('rental.goBack') }}</BaseButton>
      <BaseButton variant="primary" :loading="submitting" @click="submit">
        {{ $t('rental.cancelReturn') }}
      </BaseButton>
    </template>
  </BaseModal>
</template>
