<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { toApiError } from '@/api/errors'
import { createRental } from '@/api/rentals'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import OverdueHint from './OverdueHint.vue'
import { useAuthStore } from '@/stores/auth'
import RentalPeriod from './RentalPeriod.vue'
import InfoList from '@/components/common/InfoList.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { serverNow } from '@/utils/serverClock'
import { formatDateTime } from '@/utils/datetime'

// 물품 상세의 대여 기간 선택과 대여 확인 창(S04, S04-M1)
const props = defineProps({
  item: { type: Object, required: true },
})
const auth = useAuthStore()
const router = useRouter()

const DAY = 24 * 60 * 60 * 1000

const rentalDays = ref(1)
const confirmOpen = ref(false)
const expectedDueAt = ref(null)
const errorMessage = ref('')
const submitting = ref(false)

const available = computed(() => props.item.status === 'AVAILABLE')

function openConfirm() {
  errorMessage.value = ''
  expectedDueAt.value = new Date(serverNow() + rentalDays.value * DAY)
  confirmOpen.value = true
}

async function submit() {
  if (submitting.value) return
  errorMessage.value = ''
  submitting.value = true
  try {
    const { rentalId } = await createRental({ itemId: props.item.id, rentalDays: rentalDays.value })
    confirmOpen.value = false
    await router.push({ name: 'rental-detail', params: { id: rentalId } })
  } catch (error) {
    errorMessage.value = toApiError(error).message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="rental-form">
    <template v-if="available">
      <RentalPeriod v-model="rentalDays" />
      <OverdueHint v-if="auth.user?.overdue" />
      <BaseButton variant="primary" block :disabled="auth.user?.overdue || auth.user?.status === 'SUSPENDED'" @click="openConfirm">{{ $t('rental.borrow') }}</BaseButton>
    </template>
    <BaseButton v-else block disabled>{{ $t('rental.unavailable') }}</BaseButton>

    <BaseModal v-model="confirmOpen" :title="$t('rental.confirmTitle')" :busy="submitting">
      <p>
        <b>{{ item.name }}</b> · {{ item.managementCode }}
      </p>
      <InfoList
        :items="[
          { label: $t('rental.days'), value: $t('unit.days', rentalDays) },
          {
            label: $t('rental.expectedDueAt'),
            value: formatDateTime(expectedDueAt),
            emphasis: true,
          },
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
