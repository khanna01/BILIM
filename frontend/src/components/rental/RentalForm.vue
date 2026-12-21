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
      <FormField v-slot="field" :label="$t('rental.days')" :hint="$t('rental.daysHint')">
        <select v-model="rentalDays" v-bind="field" class="input">
          <option v-for="days in MAX_RENTAL_DAYS" :key="days" :value="days">{{ $t('unit.days', days) }}</option>
        </select>
      </FormField>
      <BaseButton variant="primary" block @click="openConfirm">{{ $t('rental.borrow') }}</BaseButton>
    </template>
    <BaseButton v-else block disabled>{{ $t('rental.unavailable') }}</BaseButton>

    <BaseModal v-model="confirmOpen" :title="$t('rental.confirmTitle')" :busy="submitting">
      <p>
        <b>{{ item.name }}</b> · {{ item.managementCode }}
      </p>
      <InfoList
        :items="[
          { label: $t('rental.days'), value: $t('unit.days', rentalDays) },
          { label: $t('rental.expectedDueAt'), value: formatDateTime(expectedDueAt) },
        ]"
      />
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
      <NoticeBox v-else>{{ $t('rental.confirmNotice') }}</NoticeBox>
      <template #footer>
        <BaseButton :disabled="submitting" @click="confirmOpen = false">{{ $t('common.cancel') }}</BaseButton>
        <BaseButton variant="primary" :loading="submitting" @click="submit">{{ $t('rental.confirm') }}</BaseButton>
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
