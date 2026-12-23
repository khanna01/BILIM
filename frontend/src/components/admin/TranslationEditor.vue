<script setup>
import { computed, onUnmounted, ref, watch } from 'vue'
import { http } from '@/api/http'
import { toApiError } from '@/api/errors'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import FormField from '@/components/common/FormField.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { t } from '@/i18n'

const props = defineProps({
  item: { type: Object, required: true },
  target: { type: String, required: true },
  label: { type: String, required: true },
})
const emit = defineEmits(['saved'])
const path = `/admin/items/${props.item.id}/translations/${props.target}`
const entry = ref(null)
const name = ref('')
const description = ref('')
const draft = ref(null)
const autoUpdate = computed(() => !!draft.value &&
  name.value.trim() === draft.value.name.trim() &&
  description.value.trim() === (draft.value.description ?? '').trim())
const confirm = ref(false)
const busy = ref(false)
const generating = ref(false)
const error = ref('')
const saved = ref(false)
const dirty = computed(() => !!draft.value || !!entry.value && (
  name.value !== entry.value.text.name || description.value !== (entry.value.text.description ?? '')
))
defineExpose({ dirty, busy })

let timer
let active = true
const editingPending = ref(false)
const statusKey = computed(() => {
  if (generating.value) return 'PENDING'
  if (draft.value) return 'draft'
  if (editingPending.value) return 'enter'
  if (entry.value.manual && entry.value.state === 'READY') return 'manual'
  return entry.value.state
})
onUnmounted(() => {
  active = false
  clearTimeout(timer)
})

function apply(data) {
  entry.value = data
  name.value = data.text.name
  description.value = data.text.description ?? ''
  draft.value = null
}

async function request(action) {
  if (busy.value) return
  busy.value = true
  saved.value = false
  error.value = ''
  try {
    const { data } = await action()
    if (!active) return
    if (data.sourceVersion !== props.item.sourceVersion) {
      error.value = t('translation.conflict')
      return
    }
    return data
  } catch (cause) {
    const api = toApiError(cause)
    error.value = api.code === 'TRANSLATION_CONFLICT' ? t('translation.conflict') : api.message
  } finally {
    busy.value = false
  }
}

async function load() {
  const data = await request(() => http.get(path))
  if (!data || editingPending.value) return
  apply(data)
  if (data.state === 'PENDING') timer = setTimeout(load, 3500)
}
load()

function enterManually() {
  editingPending.value = true
  clearTimeout(timer)
}

function generate() {
  if (entry.value.manual || dirty.value) confirm.value = true
  else regenerate()
}

async function regenerate() {
  confirm.value = false
  generating.value = true
  const data = await request(() => http.post(path + '/regenerate', null, { timeout: 90000 }))
  generating.value = false
  if (!data) return
  name.value = data.text.name
  description.value = data.text.description ?? ''
  draft.value = data.text
}

async function save() {
  const { sourceVersion, revision } = entry.value
  const data = await request(() => http.put(path, {
    sourceVersion, revision, autoUpdate: autoUpdate.value, name: name.value.trim(), description: description.value.trim(),
  }))
  if (!data) return
  apply(data)
  editingPending.value = false
  saved.value = true
  emit('saved')
}

watch(dirty, value => { if (value) saved.value = false })
</script>

<template>
  <form class="stack translation" @submit.prevent="save">
    <NoticeBox v-if="error" tone="danger">{{ error }}</NoticeBox>
    <BaseButton v-if="error && (!entry || (entry.state === 'PENDING' && !editingPending))" @click="load">{{ $t('common.retry') }}</BaseButton>
    <template v-if="entry">
      <div class="toolbar">
        <span role="status" :class="{ 'ai-wait': statusKey === 'PENDING', review: statusKey === 'REVIEW' }">
          {{ $t('translation.' + statusKey) }}
        </span>
        <BaseButton v-if="entry.state === 'PENDING' && !editingPending" size="sm" :disabled="busy"
          @click="enterManually">{{ $t('translation.enter') }}</BaseButton>
      </div>
      <details>
        <summary>{{ $t('translation.original') }}</summary>
        <strong>{{ item.name }}</strong>
        <p>{{ item.description }}</p>
      </details>
      <template v-if="entry.state !== 'PENDING' || editingPending">
        <FormField v-slot="field" :label="$t('item.name')" required>
          <input v-model="name" v-bind="field" class="input" maxlength="200" required :disabled="busy">
        </FormField>
        <FormField v-slot="field" :label="$t('item.description')" :required="!!item.description?.trim()">
          <textarea v-model="description" v-bind="field" class="input" rows="7" maxlength="2000"
            :required="!!item.description?.trim()" :disabled="busy" />
        </FormField>
        <p v-if="dirty" class="muted" role="status">
          {{ $t(autoUpdate ? 'translation.resume' : 'translation.protect') }}
        </p>
        <div class="actions">
          <BaseButton class="ai" variant="primary" :loading="generating" :disabled="busy" @click="generate">
            <span aria-hidden="true">✦</span>
            {{ $t(entry.text.name || draft ? 'translation.redo' : 'translation.generate') }}
          </BaseButton>
          <BaseButton type="submit" variant="primary" :loading="busy && !generating"
            :disabled="busy || !name.trim() || (!dirty && entry.state !== 'REVIEW')">
            {{ $t('translation.save', { lang: label }) }}
          </BaseButton>
        </div>
        <p v-if="saved" class="muted" role="status">{{ $t('adminItem.saved') }}</p>
      </template>
    </template>
    <span v-else-if="busy" role="status">{{ $t('common.loading') }}</span>
    <BaseModal v-model="confirm" :title="$t('translation.redo')">
      <p>{{ $t('translation.overwrite') }}</p>
      <template #footer>
        <BaseButton @click="confirm = false">{{ $t('common.cancel') }}</BaseButton>
        <BaseButton class="ai" variant="primary" @click="regenerate">
          <span aria-hidden="true">✦</span> {{ $t('translation.redo') }}
        </BaseButton>
      </template>
    </BaseModal>
  </form>
</template>

<style scoped>
.translation { container-type: inline-size; min-width: 0; overflow-wrap: anywhere; }
.toolbar { display: flex; gap: 8px; align-items: center; justify-content: space-between; flex-wrap: wrap; }
.ai.button:not(:disabled) { background: var(--ai-gradient); }
.ai.button:hover:not(:disabled) { filter: brightness(1.08); }
.toolbar > span { font-size: 14px; }
.toolbar > span:not(.ai-wait, .review) { color: var(--color-muted); }
.toolbar .review { color: var(--color-warning); }
summary { cursor: pointer; color: var(--color-primary); padding-block: 8px; }
details p { white-space: pre-line; }
@container (max-width: 480px) {
  .actions { flex-direction: column; }
  .actions .button { width: 100%; white-space: normal; }
}
</style>
