<script setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import { t } from '@/i18n'
import { formatDateTime } from '@/utils/datetime'
import { formatMinutes } from '@/utils/duration'
import ItemCell from './ItemCell.vue'
import RentalStatusBadges from './RentalStatusBadges.vue'

// 관리 현황, 대여 관리, 연체 관리, 물품·회원 상세가 함께 쓰는 대여 표
const props = defineProps({
  rentals: { type: Array, required: true },
  returned: Boolean,
  hideMember: Boolean, // 회원 상세처럼 회원이 정해진 화면
  showOverdue: Boolean, // 초과 시간 열 (연체 목록에만 값이 있다)
})

const columns = computed(() =>
  [
    { key: 'item', label: t('adminTable.item') },
    !props.hideMember && { key: 'memberName', label: t('adminTable.member') },
    { key: 'dueAt', label: props.returned ? t('rental.returnedAt') : t('adminTable.dueAt') },
    props.showOverdue && { key: 'overdueMinutes', label: t('adminTable.overdueTime') },
    { key: 'status', label: t('adminTable.status') },
    { key: 'action', label: t('adminTable.check') },
  ].filter(Boolean),
)
</script>

<template>
  <BaseTable :columns="columns" :rows="rentals" row-key="rentalId">
    <template #cell-item="{ row }">
      <RouterLink
        :to="{ name: 'admin-rental-detail', params: { id: row.rentalId } }"
        class="row-link"
      >
        <small class="muted">{{ $t('rental.number', { id: row.rentalId }) }}</small>
        <ItemCell :name="row.itemName" :code="row.managementCode" />
      </RouterLink>
    </template>
    <template #cell-dueAt="{ row }">{{ formatDateTime(returned ? row.returnedAt : row.dueAt) }}</template>
    <template #cell-overdueMinutes="{ row }">{{ formatMinutes(row.overdueMinutes) }}</template>
    <template #cell-status="{ row }"><RentalStatusBadges :rental="row" /></template>
    <template #cell-action="{ row }">
      <BaseButton
        size="sm"
        :to="{ name: 'admin-rental-detail', params: { id: row.rentalId } }"
        :aria-label="$t('adminTable.rentalDetailOf', { name: row.itemName })"
      >
        {{ $t('adminTable.detail') }}
      </BaseButton>
    </template>
  </BaseTable>
</template>

<style scoped>
.row-link small { display: block; }

.row-link {
  display: inline-block;
  border-radius: var(--radius-sm);
  transition: color var(--ease);
}

.row-link:hover :deep(b),
.row-link:focus-visible :deep(b) {
  color: var(--color-primary);
  text-decoration: underline;
  text-underline-offset: 3px;
}
@media (max-width: 920px) {
  .row-link {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 2px;
  }

  .row-link small {
    order: 1;
    font-size: 13px;
  }
}
</style>
