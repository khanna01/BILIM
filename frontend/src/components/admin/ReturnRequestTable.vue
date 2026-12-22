<script setup>
import { computed, ref } from 'vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { t } from '@/i18n'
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
    { key: 'item', label: t('adminTable.item') },
    { key: 'memberName', label: t('adminTable.member') },
    { key: 'status', label: t('adminTable.requestStatus') },
    { key: 'requestedAt', label: t('adminTable.requestedAt') },
    { key: 'dueAt', label: t('adminTable.dueAt') },
    props.showResolved && { key: 'resolvedAt', label: t('adminTable.resolvedAt') },
    { key: 'action', label: t('adminTable.process') },
  ].filter(Boolean),
)
</script>

<template>
  <div>
    <BaseTable class="requests" :columns="columns" :rows="requests" row-key="returnRequestId">
      <template #cell-item="{ row }">
        <div class="item">
          <ItemCell :name="row.itemName" :code="row.managementCode" />
        </div>
      </template>
      <template #cell-status="{ row }">
        <StatusBadge kind="returnRequest" :value="row.status" />
      </template>
      <template #cell-requestedAt="{ row }">
        <span class="stamp">{{ formatDateTime(row.requestedAt) }}</span>
      </template>
      <template #cell-dueAt="{ row }">
        <span class="stamp">{{ formatDateTime(row.dueAt) }}</span>
      </template>
      <template #cell-resolvedAt="{ row }">
        <span class="stamp">{{ formatDateTime(row.resolvedAt) }}</span>
      </template>
      <template #cell-action="{ row }">
        <BaseButton
          v-if="row.status === 'PENDING'"
          size="sm"
          variant="primary"
          :aria-label="$t('adminTable.confirmReturnOf', { name: row.itemName })"
          @click="selected = row"
        >
          {{ $t('adminReturn.review') }}
        </BaseButton>
        <BaseButton
          v-else
          size="sm"
          :to="{ name: 'admin-rental-detail', params: { id: row.rentalId } }"
          :aria-label="$t('adminTable.rentalDetailOf', { name: row.itemName })"
        >
          {{ $t('adminTable.detail') }}
        </BaseButton>
      </template>
    </BaseTable>
    <ReturnConfirmModal v-model:request="selected" @changed="$emit('changed', $event)" />
  </div>
</template>

<style scoped>
/* 날짜 열이 여러 개인 표에서 관리번호가 한 글자씩 끊기지 않도록 한다. */
@media (min-width: 921px) and (max-width: 1199px) {
  .requests :deep(th),
  .requests :deep(td) {
    padding-inline: 8px;
  }

  .item {
    min-width: 8em;
  }

  .stamp {
    display: block;
    max-width: 7.5em;
    font-size: 13px;
    text-wrap: balance;
  }
}
</style>
