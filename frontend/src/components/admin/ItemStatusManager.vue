<script setup>
import { computed, ref, useTemplateRef, watch } from 'vue'
import { changeItemStatus, disposeItem } from '@/api/adminItems'
import { fetchAdminRentals } from '@/api/adminRentals'
import { toApiError } from '@/api/errors'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { useAsync } from '@/composables/useAsync'
import { STATUS } from '@/constants/status'
import { t } from '@/i18n'
import { focusFirstInvalid } from '@/utils/focus'

const props = defineProps({ item: { type: Object, required: true } })
const emit = defineEmits([
  'updated', // (바뀐 물품, 안내 문구)
  'stale', // 실패했으니 물품을 다시 조회해야 한다
])

// label과 notice에는 문구의 key를 적고 <template>에서 $t로 부른다.
const REPAIR = { label: 'itemStatus.repair', to: 'REPAIR', notice: 'itemStatus.repairNotice' }
const LOSE = { label: 'itemStatus.lose', to: 'LOST', notice: 'itemStatus.loseNotice' }
const LOSE_RENTED = { ...LOSE, notice: 'itemStatus.loseRentedNotice' }
const BACK_TO_RENTED = {
  label: 'itemStatus.backToRented',
  to: 'RENTED',
  notice: 'itemStatus.backToRentedNotice',
}
const DISPOSE = {
  label: 'itemStatus.dispose',
  to: 'DISPOSED',
  danger: true,
  notice: 'itemStatus.disposeNotice',
}
const restore = (label) => ({ label, to: 'AVAILABLE', notice: 'itemStatus.restoreNotice' })

// 현재 상태에서 할 수 있는 일(docs/api/ITEM.md의 상태 변경 표). 최종 판단은 서버가 한다.
const ACTIONS = {
  AVAILABLE: [REPAIR, LOSE, DISPOSE],
  REPAIR: [restore('itemStatus.repairDone'), DISPOSE],
  LOST: [restore('itemStatus.found'), DISPOSE],
  RENTED: [LOSE_RENTED],
}
const DESCRIPTIONS = { RENTED: 'itemStatus.rented', DISPOSED: 'itemStatus.disposed' }

// 분실 상태만으로는 대여 중에 잃어버린 물품인지 알 수 없어 미반납 대여를 함께 조회한다.
const { data: rentals, loading, error, run } = useAsync(fetchAdminRentals)
const needsRental = computed(() => ['RENTED', 'LOST'].includes(props.item.status))
const rentalLoading = computed(() => needsRental.value && loading.value)
const rentalError = computed(() => (needsRental.value ? error.value : null))
const rental = computed(() => (needsRental.value ? (rentals.value?.items[0] ?? null) : null))
const lostWhileRented = computed(() => props.item.status === 'LOST' && rental.value !== null)

// 물품을 조회한 직후에 반납이 끝났다. 이대로 분실 처리하면 돌려받은 물품이 분실이 되므로 다시 조회하게 한다.
const rentalGone = computed(() => props.item.status === 'RENTED' && rental.value === null)

const actions = computed(() => {
  if (rentalGone.value) return []
  return lostWhileRented.value ? [BACK_TO_RENTED] : (ACTIONS[props.item.status] ?? [])
})
const description = computed(() => {
  if (rentalGone.value) return 'itemStatus.rentalGone'
  if (lostWhileRented.value) return 'itemStatus.lostWhileRented'
  return DESCRIPTIONS[props.item.status] ?? 'itemStatus.description'
})

function loadRental() {
  if (needsRental.value) run({ itemId: props.item.id, progress: 'UNRETURNED', size: 1 })
}
watch(() => props.item, loadRental, { immediate: true })

const form = useTemplateRef('form')
const action = ref(null)
const reason = ref('')
const reasonError = ref('')
const failure = ref('')
const saving = ref(false)

const open = computed({
  get: () => action.value !== null,
  set: (value) => {
    if (!value) close()
  },
})

function start(selected) {
  action.value = selected
  reason.value = ''
  reasonError.value = ''
  failure.value = ''
}

function close() {
  action.value = null
  if (failure.value) emit('stale')
}

async function submit() {
  if (saving.value) return
  reasonError.value = reason.value ? '' : t('itemStatus.reasonRequired')
  if (reasonError.value) {
    focusFirstInvalid(form.value)
    return
  }

  saving.value = true
  failure.value = ''
  try {
    const { to } = action.value
    const updated =
      to === 'DISPOSED'
        ? await disposeItem(props.item.id, { reason: reason.value })
        : await changeItemStatus(props.item.id, {
            status: to,
            reason: reason.value,
            rentalId: rental.value?.rentalId,
          })
    action.value = null
    emit(
      'updated',
      updated,
      t('itemStatus.changed', { status: STATUS.item[updated.status].label }),
    )
  } catch (error) {
    failure.value = toApiError(error).message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <section class="card stack" aria-labelledby="status-title">
    <div>
      <h2 id="status-title" tabindex="-1">{{ $t('itemStatus.title') }}</h2>
      <p v-if="!rentalLoading && !rentalError" class="muted">{{ $t(description) }}</p>
    </div>
    <AsyncState :loading="rentalLoading" :error="rentalError" @retry="loadRental">
      <div v-if="rentalGone">
        <BaseButton @click="emit('stale')">{{ $t('common.retry') }}</BaseButton>
      </div>
      <div v-else-if="actions.length" class="buttons">
        <BaseButton
          v-for="option in actions"
          :key="option.to"
          :variant="option.danger ? 'danger' : 'secondary'"
          @click="start(option)"
        >
          {{ $t(option.label) }}
        </BaseButton>
      </div>
    </AsyncState>

    <BaseModal v-model="open" :title="action ? $t(action.label) : ''" :busy="saving">
      <form v-if="action" id="status-reason" ref="form" class="stack" @submit.prevent="submit">
        <div>
          <p>{{ item.name }} / {{ item.managementCode }}</p>
          <p v-if="rental">{{ $t('itemStatus.borrower', { name: rental.memberName }) }}</p>
        </div>
        <NoticeBox :tone="action.danger ? 'warning' : 'info'">{{ $t(action.notice) }}</NoticeBox>
        <FormField v-slot="field" :label="$t('itemStatus.reason')" required :error="reasonError">
          <input
            v-model.trim="reason"
            v-bind="field"
            class="input"
            maxlength="1000"
            :placeholder="$t('itemStatus.reasonPlaceholder')"
            autocomplete="off"
          />
        </FormField>
        <NoticeBox v-if="failure" tone="danger">{{ failure }}</NoticeBox>
      </form>
      <template #footer>
        <BaseButton :disabled="saving" @click="close">{{ $t('common.cancel') }}</BaseButton>
        <BaseButton
          type="submit"
          form="status-reason"
          :variant="action?.danger ? 'danger' : 'primary'"
          :loading="saving"
        >
          {{ $t('itemStatus.submit') }}
        </BaseButton>
      </template>
    </BaseModal>
  </section>
</template>

<style scoped>
h2 {
  font-size: 16px;
}

.buttons {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
