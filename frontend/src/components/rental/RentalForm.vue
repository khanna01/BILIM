<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { toApiError } from '@/api/errors'
import { CAN_REQUEST_RENTAL, createRental } from '@/api/rentals'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import InfoList from '@/components/common/InfoList.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { formatDateTime } from '@/utils/datetime'

// 물품 상세의 대여 기간 선택과 대여 확인 창(S04, S04-M1)
const props = defineProps({
  item: { type: Object, required: true },
})
const router = useRouter()

const MAX_RENTAL_DAYS = 7 // 모든 물품 공통(CreateRentalRequest)
const DAY = 24 * 60 * 60 * 1000

const rentalDays = ref(1)
const confirmOpen = ref(false)
const expectedDueAt = ref(null)
const errorMessage = ref('')
const submitting = ref(false)

const available = computed(() => props.item.status === 'AVAILABLE')

function openConfirm() {
  errorMessage.value = ''
  expectedDueAt.value = new Date(Date.now() + rentalDays.value * DAY)
  confirmOpen.value = true
}

async function submit() {
  errorMessage.value = ''
  submitting.value = true
  try {
    await createRental({ itemId: props.item.id, rentalDays: rentalDays.value })
    router.push({ name: 'rentals' })
  } catch (error) {
    errorMessage.value = toApiError(error).message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="rental-form">
    <BaseButton v-if="available && !CAN_REQUEST_RENTAL" block disabled>대여 준비 중입니다</BaseButton>
    <template v-else-if="available">
      <FormField v-slot="field" label="대여 기간" hint="대여 확정 시각부터 1일당 24시간으로 계산합니다.">
        <select v-model="rentalDays" v-bind="field" class="input">
          <option v-for="days in MAX_RENTAL_DAYS" :key="days" :value="days">{{ days }}일</option>
        </select>
      </FormField>
      <BaseButton variant="primary" block @click="openConfirm">대여하기</BaseButton>
    </template>
    <BaseButton v-else block disabled>지금은 대여할 수 없습니다</BaseButton>

    <BaseModal v-model="confirmOpen" title="대여 확인" :busy="submitting">
      <p>
        <b>{{ item.name }}</b> · {{ item.managementCode }}
      </p>
      <InfoList
        :items="[
          { label: '대여 기간', value: `${rentalDays}일` },
          { label: '예상 반납 기한', value: formatDateTime(expectedDueAt) },
        ]"
      />
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
      <NoticeBox v-else>승인 없이 즉시 대여됩니다. 물품을 수령하는 시점에 확정해 주세요.</NoticeBox>
      <template #footer>
        <BaseButton :disabled="submitting" @click="confirmOpen = false">취소</BaseButton>
        <BaseButton variant="primary" :loading="submitting" @click="submit">대여 확정</BaseButton>
      </template>
    </BaseModal>
  </div>
</template>

<style scoped>
.rental-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
</style>
