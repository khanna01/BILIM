<script setup>
import { computed, ref, useTemplateRef, watch } from 'vue'
import { changeOpenTime, clearOpenTime } from '@/api/adminItems'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { t } from '@/i18n'
import { formatDateTime, fromKoreanInput, toKoreanInput } from '@/utils/datetime'
import { focusFirstInvalid } from '@/utils/focus'

// 정해진 시각부터 선착순으로 빌려주는 물품의 오픈 시각(docs/api/RENTAL_QUEUE.md)
const props = defineProps({ item: { type: Object, required: true } })
const emit = defineEmits(['updated']) // (바뀐 물품, 안내 문구)

const form = useTemplateRef('form')
const input = ref('') // 한국 시각 '2026-12-24T10:30'
const inputError = ref('')
const failure = ref('')
const saving = ref(false)
const clearing = ref(false) // 해제 확인 창

// 사진이나 상태만 바뀌었을 때는 저장하지 않은 입력을 지우지 않는다.
watch(
  () => props.item.availableFrom,
  (value) => {
    input.value = toKoreanInput(value)
    inputError.value = ''
    failure.value = ''
  },
  { immediate: true },
)

watch(input, () => {
  inputError.value = ''
})

const openAt = computed(() => fromKoreanInput(input.value))
const isChanged = computed(() => input.value !== toKoreanInput(props.item.availableFrom))
const isPast = computed(() => isChanged.value && isValid(openAt.value) && openAt.value < Date.now())

// 비었거나 연도를 잘못 적은 값을 막는다(0026년처럼 끝까지 적지 않은 연도).
function isValid(date) {
  return date > Date.UTC(2020)
}

async function save() {
  inputError.value = isValid(openAt.value) ? '' : t('openTime.required')
  if (inputError.value) {
    focusFirstInvalid(form.value)
    return
  }
  await request(
    () => changeOpenTime(props.item.id, openAt.value),
    t('openTime.saved', { date: formatDateTime(openAt.value) }),
  )
}

async function clear() {
  await request(() => clearOpenTime(props.item.id), t('openTime.cleared'))
  clearing.value = false
}

async function request(send, doneText) {
  if (saving.value) return
  saving.value = true
  failure.value = ''
  try {
    emit('updated', await send(), doneText)
  } catch (error) {
    const { code, message } = toApiError(error)
    failure.value = code === 'OPEN_TIME_LOCKED' ? t('openTime.locked') : message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <section class="card stack" aria-labelledby="open-time-title">
    <div>
      <h2 id="open-time-title">{{ $t('openTime.title') }}</h2>
      <p class="muted">
        {{
          item.availableFrom
            ? $t('openTime.current', { date: formatDateTime(item.availableFrom) })
            : $t('openTime.none')
        }}
      </p>
    </div>
    <form ref="form" class="stack" novalidate @submit.prevent="save">
      <FormField
        v-slot="field"
        class="time"
        :label="$t('openTime.label')"
        :error="inputError"
        :hint="$t('openTime.hint')"
      >
        <input
          v-model="input"
          v-bind="field"
          class="input"
          type="datetime-local"
          max="9999-12-31T23:59"
          :readonly="saving"
        />
      </FormField>
      <NoticeBox v-if="isPast" tone="warning">{{ $t('openTime.past') }}</NoticeBox>
      <NoticeBox v-if="failure" tone="danger">{{ failure }}</NoticeBox>
      <div class="buttons">
        <BaseButton type="submit" :loading="saving" :disabled="!isChanged">
          {{ $t('openTime.save') }}
        </BaseButton>
        <BaseButton v-if="item.availableFrom" :disabled="saving" @click="clearing = true">
          {{ $t('openTime.clear') }}
        </BaseButton>
      </div>
    </form>

    <BaseModal v-model="clearing" :title="$t('openTime.clear')" :busy="saving">
      <p>{{ $t('openTime.clearConfirm') }}</p>
      <template #footer>
        <BaseButton :disabled="saving" @click="clearing = false">{{ $t('common.cancel') }}</BaseButton>
        <BaseButton variant="primary" :loading="saving" @click="clear">
          {{ $t('openTime.clear') }}
        </BaseButton>
      </template>
    </BaseModal>
  </section>
</template>

<style scoped>
h2 {
  font-size: 16px;
}

.time {
  max-width: 320px;
}

.buttons {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
