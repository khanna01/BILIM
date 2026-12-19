<script setup>
import { computed } from 'vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import { formatDateTime } from '@/utils/datetime'
import { formatMinutes } from '@/utils/duration'
import ItemCell from './ItemCell.vue'
import RentalStatusBadges from './RentalStatusBadges.vue'

// 관리 현황, 대여 관리, 연체 관리, 물품·회원 상세가 함께 쓰는 대여 표
const props = defineProps({
  rentals: { type: Array, required: true },
  hideMember: Boolean, // 회원 상세처럼 회원이 정해진 화면
  showOverdue: Boolean, // 초과 시간 열 (연체 목록에만 값이 있다)
})

const columns = computed(() =>
  [
    { key: 'item', label: '물품' },
    !props.hideMember && { key: 'memberName', label: '회원' },
    { key: 'dueAt', label: '반납 기한' },
    props.showOverdue && { key: 'overdueMinutes', label: '초과 시간' },
    { key: 'status', label: '상태' },
    { key: 'action', label: '확인' },
  ].filter(Boolean),
)
</script>

<template>
  <BaseTable :columns="columns" :rows="rentals" row-key="rentalId">
    <template #cell-item="{ row }"><ItemCell :name="row.itemName" :code="row.managementCode" /></template>
    <template #cell-dueAt="{ row }">{{ formatDateTime(row.dueAt) }}</template>
    <template #cell-overdueMinutes="{ row }">{{ formatMinutes(row.overdueMinutes) }}</template>
    <template #cell-status="{ row }"><RentalStatusBadges :rental="row" /></template>
    <template #cell-action="{ row }">
      <BaseButton
        size="sm"
        :to="{ name: 'admin-rental-detail', params: { id: row.rentalId } }"
        :aria-label="`${row.itemName} 대여 상세`"
      >
        상세
      </BaseButton>
    </template>
  </BaseTable>
</template>
