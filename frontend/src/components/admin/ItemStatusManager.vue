<script setup>
import { computed, ref, useTemplateRef } from 'vue'
import { changeItemStatus, disposeItem } from '@/api/adminItems'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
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
}
const BLOCKED = { RENTED: 'itemStatus.rented', DISPOSED: 'itemStatus.disposed' }
const actions = computed(() => ACTIONS[props.item.status] ?? [])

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
        : await changeItemStatus(props.item.id, { status: to, reason: reason.value })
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
      <h2 id="status-title">{{ $t('itemStatus.title') }}</h2>
      <p class="muted">{{ $t(BLOCKED[item.status] ?? 'itemStatus.description') }}</p>
    </div>
    <div v-if="actions.length" class="buttons">
      <BaseButton
        v-for="option in actions"
        :key="option.to"
        :variant="option.danger ? 'danger' : 'secondary'"
        @click="start(option)"
      >
        {{ $t(option.label) }}
      </BaseButton>
    </div>

    <BaseModal v-model="open" :title="action ? $t(action.label) : ''" :busy="saving">
      <form v-if="action" id="status-reason" ref="form" class="stack" @submit.prevent="submit">
        <p>{{ item.name }} / {{ item.managementCode }}</p>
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
