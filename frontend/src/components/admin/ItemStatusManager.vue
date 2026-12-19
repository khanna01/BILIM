<script setup>
import { computed, ref, useTemplateRef } from 'vue'
import { changeItemStatus, disposeItem } from '@/api/adminItems'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { STATUS } from '@/constants/status'
import { focusFirstInvalid } from '@/utils/focus'

const props = defineProps({ item: { type: Object, required: true } })
const emit = defineEmits([
  'updated', // (바뀐 물품, 안내 문구)
  'stale', // 실패했으니 물품을 다시 조회해야 한다
])

const REPAIR = {
  label: '수리 시작',
  to: 'REPAIR',
  notice: '수리 중으로 바뀌어 회원이 대여할 수 없습니다.',
}
const LOSE = { label: '분실 처리', to: 'LOST', notice: '회원의 물품 목록에서 보이지 않게 됩니다.' }
const DISPOSE = {
  label: '폐기',
  to: 'DISPOSED',
  danger: true,
  notice: '폐기하면 되돌릴 수 없습니다. 대여 이력은 남습니다.',
}
const restore = (label) => ({
  label,
  to: 'AVAILABLE',
  notice: '대여 가능으로 바뀌어 회원이 바로 대여할 수 있습니다.',
})

// 현재 상태에서 할 수 있는 일(docs/api/ITEM.md의 상태 변경 표). 최종 판단은 서버가 한다.
const ACTIONS = {
  AVAILABLE: [REPAIR, LOSE, DISPOSE],
  REPAIR: [restore('수리 완료'), DISPOSE],
  LOST: [restore('분실 해제'), DISPOSE],
}
const BLOCKED = {
  RENTED: '대여 중인 물품입니다. 반납을 완료해야 상태를 바꿀 수 있습니다.',
  DISPOSED: '폐기한 물품은 상태를 바꿀 수 없습니다.',
}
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
  reasonError.value = reason.value ? '' : '처리 사유를 입력해 주세요.'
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
    emit('updated', updated, `물품을 ${STATUS.item[updated.status].label} 상태로 바꿨습니다.`)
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
      <h2 id="status-title">물품 상태 관리</h2>
      <p class="muted">{{ BLOCKED[item.status] ?? '처리 사유는 관리자 이력에 남습니다.' }}</p>
    </div>
    <div v-if="actions.length" class="buttons">
      <BaseButton
        v-for="option in actions"
        :key="option.to"
        :variant="option.danger ? 'danger' : 'secondary'"
        @click="start(option)"
      >
        {{ option.label }}
      </BaseButton>
    </div>

    <BaseModal v-model="open" :title="action?.label ?? ''" :busy="saving">
      <form v-if="action" id="status-reason" ref="form" class="stack" @submit.prevent="submit">
        <p>{{ item.name }} / {{ item.managementCode }}</p>
        <NoticeBox :tone="action.danger ? 'warning' : 'info'">{{ action.notice }}</NoticeBox>
        <FormField v-slot="field" label="처리 사유" required :error="reasonError">
          <input
            v-model.trim="reason"
            v-bind="field"
            class="input"
            maxlength="1000"
            placeholder="사유를 입력해 주세요"
            autocomplete="off"
          />
        </FormField>
        <NoticeBox v-if="failure" tone="danger">{{ failure }}</NoticeBox>
      </form>
      <template #footer>
        <BaseButton :disabled="saving" @click="close">취소</BaseButton>
        <BaseButton
          type="submit"
          form="status-reason"
          :variant="action?.danger ? 'danger' : 'primary'"
          :loading="saving"
        >
          확정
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
