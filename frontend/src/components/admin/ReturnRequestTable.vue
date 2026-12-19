<script setup>
import { computed, ref } from 'vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { formatDateTime } from '@/utils/datetime'
import ItemCell from './ItemCell.vue'
import ReturnConfirmModal from './ReturnConfirmModal.vue'

// 관리 현황과 반납 신청 관리가 함께 쓰는 표. 대기 중인 신청은 확인 창을 연다.
const props = defineProps({
  requests: { type: Array, required: true },
  showResolved: Boolean, // 처리 일시 열 (처리가 끝난 신청)
})
defineEmits(['changed'])

const selected = ref(null)

const columns = computed(() =>
  [
    { key: 'item', label: '물품' },
    { key: 'memberName', label: '회원' },
    { key: 'status', label: '신청 상태' },
    { key: 'requestedAt', label: '신청 일시' },
    { key: 'dueAt', label: '반납 기한' },
    props.showResolved && { key: 'resolvedAt', label: '처리 일시' },
    { key: 'action', label: '처리' },
  ].filter(Boolean),
)
</script>

<template>
  <div>
    <BaseTable :columns="columns" :rows="requests" row-key="returnRequestId">
      <template #cell-item="{ row }">
        <ItemCell :name="row.itemName" :code="row.managementCode" />
      </template>
      <template #cell-status="{ row }">
        <StatusBadge kind="returnRequest" :value="row.status" />
      </template>
      <template #cell-requestedAt="{ row }">{{ formatDateTime(row.requestedAt) }}</template>
      <template #cell-dueAt="{ row }">{{ formatDateTime(row.dueAt) }}</template>
      <template #cell-resolvedAt="{ row }">{{ formatDateTime(row.resolvedAt) }}</template>
      <template #cell-action="{ row }">
        <BaseButton
          v-if="row.status === 'PENDING'"
          size="sm"
          variant="primary"
          :aria-label="`${row.itemName} 반납 확인`"
          @click="selected = row"
        >
          확인
        </BaseButton>
        <BaseButton
          v-else
          size="sm"
          :to="{ name: 'admin-rental-detail', params: { id: row.rentalId } }"
          :aria-label="`${row.itemName} 대여 상세`"
        >
          상세
        </BaseButton>
      </template>
    </BaseTable>
    <ReturnConfirmModal v-model:request="selected" @changed="$emit('changed', $event)" />
  </div>
</template>
