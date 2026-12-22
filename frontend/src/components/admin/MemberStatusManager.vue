<script setup>
import { computed, ref, useTemplateRef } from 'vue'
import { changeMemberStatus } from '@/api/adminMembers'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { t } from '@/i18n'
import { formatDateTime } from '@/utils/datetime'
import { focusFirstInvalid } from '@/utils/focus'

// 이용 정지·해제와 그 이력. 물품의 ItemStatusManager와 같은 방식이다.
const props = defineProps({ member: { type: Object, required: true } })
const emit = defineEmits([
  'updated', // (바뀐 회원, 안내 문구)
  'stale', // 실패했으니 회원을 다시 조회해야 한다
])

// label과 notice, done에는 문구의 key를 적는다.
const SUSPEND = {
  label: 'memberStatus.suspend',
  to: 'SUSPENDED',
  danger: true,
  notice: 'memberStatus.suspendNotice',
  done: 'memberStatus.suspended',
}
const RELEASE = {
  label: 'memberStatus.release',
  to: 'ACTIVE',
  notice: 'memberStatus.releaseNotice',
  done: 'memberStatus.released',
}

// 지금 할 수 있는 일. 관리자 계정과 탈퇴 회원은 바꿀 수 없다. 최종 판단은 서버가 한다.
const available = computed(() => {
  if (props.member.role === 'ADMIN') return null
  return { ACTIVE: SUSPEND, SUSPENDED: RELEASE }[props.member.status] ?? null
})
const description = computed(() => {
  if (props.member.role === 'ADMIN') return 'memberStatus.admin'
  return available.value ? 'memberStatus.description' : 'memberStatus.withdrawn'
})

// 긴 사유가 앞의 짧은 열을 좁히지 않게 너비를 나눈다.
const historyColumns = computed(() => [
  { key: 'createdAt', label: t('memberStatus.changedAt'), width: '22%' },
  { key: 'toStatus', label: t('memberStatus.changedTo'), width: '15%' },
  { key: 'actorName', label: t('memberStatus.actor'), width: '15%' },
  { key: 'reason', label: t('memberStatus.reason') },
])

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

// 실패한 뒤에는 다른 관리자가 먼저 바꿨거나 응답만 못 받았을 수 있어 새로 조회한다.
function close() {
  action.value = null
  if (failure.value) emit('stale')
}

async function submit() {
  if (saving.value) return
  reasonError.value = reason.value ? '' : t('memberStatus.reasonRequired')
  if (reasonError.value) {
    focusFirstInvalid(form.value)
    return
  }

  saving.value = true
  failure.value = ''
  try {
    const { to, done } = action.value
    const updated = await changeMemberStatus(props.member.id, { status: to, reason: reason.value })
    action.value = null
    emit('updated', updated, t(done, { name: updated.name }))
  } catch (error) {
    failure.value = toApiError(error).message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <section class="card stack member-status" aria-labelledby="member-status-title">
    <div>
      <h2 id="member-status-title" tabindex="-1">{{ $t('memberStatus.title') }}</h2>
      <p class="muted">{{ $t(description) }}</p>
    </div>
    <div v-if="available" class="actions">
      <BaseButton :variant="available.danger ? 'danger' : 'secondary'" @click="start(available)">
        {{ $t(available.label) }}
      </BaseButton>
    </div>

    <div v-if="member.statusHistory.length" class="stack">
      <h3>{{ $t('memberStatus.history') }}</h3>
      <BaseTable :columns="historyColumns" :rows="member.statusHistory">
        <template #cell-createdAt="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        <template #cell-toStatus="{ row }"><StatusBadge kind="member" :value="row.toStatus" /></template>
        <template #cell-reason="{ row }"><span class="reason">{{ row.reason }}</span></template>
      </BaseTable>
    </div>

    <BaseModal v-model="open" :title="action ? $t(action.label) : ''" :busy="saving">
      <form v-if="action" id="member-status-reason" ref="form" class="stack" @submit.prevent="submit">
        <p>{{ member.name }} / {{ member.email }}</p>
        <NoticeBox :tone="action.danger ? 'warning' : 'info'">{{ $t(action.notice) }}</NoticeBox>
        <FormField
          v-slot="field"
          :label="$t('memberStatus.reason')"
          required
          :error="reasonError"
          :hint="$t('memberStatus.reasonHint')"
        >
          <input
            v-model.trim="reason"
            v-bind="field"
            class="input"
            maxlength="1000"
            :placeholder="$t('memberStatus.reasonPlaceholder')"
            autocomplete="off"
          />
        </FormField>
        <NoticeBox v-if="failure" tone="danger">{{ failure }}</NoticeBox>
      </form>
      <template #footer>
        <BaseButton :disabled="saving" @click="close">{{ $t('common.cancel') }}</BaseButton>
        <BaseButton
          type="submit"
          form="member-status-reason"
          :variant="action?.danger ? 'danger' : 'primary'"
          :loading="saving"
        >
          {{ action ? $t(action.label) : '' }}
        </BaseButton>
      </template>
    </BaseModal>
  </section>
</template>

<style scoped>
h2 {
  font-size: 16px;
}

h3 {
  font-size: 14px;
}

p,
.reason {
  overflow-wrap: anywhere;
}
@media (max-width: 920px) {
  .member-status {
    padding-inline: 16px;
  }

  @media (max-width: 339px) {
    .actions :deep(.button) {
      width: 100%;
    }
  }
}
</style>
