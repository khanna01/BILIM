<script setup>
import { computed, ref, useTemplateRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import { http } from '@/api/http'
import { fetchAdminItem, fetchItemStatusHistory, updateItem } from '@/api/adminItems'
import { fetchAdminRentals } from '@/api/adminRentals'
import { toApiError } from '@/api/errors'
import ItemFields from '@/components/admin/ItemFields.vue'
import ItemOpenTimeManager from '@/components/admin/ItemOpenTimeManager.vue'
import ItemPhotoManager from '@/components/admin/ItemPhotoManager.vue'
import ItemStatusManager from '@/components/admin/ItemStatusManager.vue'
import RentalTable from '@/components/admin/RentalTable.vue'
import ResultNotice from '@/components/admin/ResultNotice.vue'
import AsyncState from '@/components/common/AsyncState.vue'
import BackToListButton from '@/components/common/BackToListButton.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePagination from '@/components/common/BasePagination.vue'
import BaseTable from '@/components/common/BaseTable.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { formatDateTime } from '@/utils/datetime'
import NoticeBox from '@/components/common/NoticeBox.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import { useAsync } from '@/composables/useAsync'
import { useLeaveGuard } from '@/composables/useLeaveGuard'
import TranslationEditor from '@/components/admin/TranslationEditor.vue'
import { t, LANGUAGES, locale } from '@/i18n'
import { useAdminCountsStore } from '@/stores/adminCounts'
import { focusFirstInvalid } from '@/utils/focus'
import { isItemFormChanged, toItemForm, validateItemForm } from '@/utils/itemForm'

const props = defineProps({
  id: { type: String, required: true },
  created: { type: String, default: '' }, // 등록 화면에서 왔을 때: done | photo-failed
})

const HISTORY_SIZE = 10
const router = useRouter()
const { data: item, loading, error, run } = useAsync(fetchAdminItem)
const rentals = useAsync(fetchAdminRentals)
const rentalPage = ref(1)
const history = useAsync(fetchItemStatusHistory)
const historyPage = ref(1)
const historyColumns = computed(() => [
  { key: 'createdAt', label: t('memberStatus.changedAt'), width: '22%' },
  { key: 'toStatus', label: t('itemStatus.transition'), width: '27%' },
  { key: 'actorName', label: t('memberStatus.actor'), width: '15%' },
  { key: 'reason', label: t('itemStatus.reason') },
])
const counts = useAdminCountsStore()

const formElement = useTemplateRef('formElement')
const form = ref(toItemForm())
const errors = ref({})
const errorMessage = ref('')
const message = ref('')
const saving = ref(false)
const photoFailed = ref(false) // 등록하면서 사진만 올리지 못했다

// 사진과 상태는 누르는 즉시 저장되므로 입력칸만 비교한다.
const target = ref(locale.value)
const review = ref([])
async function checkReview() {
  const current = item.value
  if (!current) return
  try {
    const { data } = await http.get(`/admin/items/${current.id}/translations`)
    if (current.id === item.value?.id && current.sourceVersion === item.value.sourceVersion) {
      review.value = Array.isArray(data) ? data : []
    }
  } catch {
    // 각 언어를 열면 최신 검토 상태를 다시 조회한다.
  }
}
watch(() => item.value?.sourceVersion, checkReview)

const editor = useTemplateRef('editor')
const original = computed(() => target.value === item.value?.sourceLocale)
const label = computed(() => LANGUAGES.find(lang => lang.value === target.value)?.label)
const changed = () => original.value
  ? item.value !== null && isItemFormChanged(form.value, toItemForm(item.value))
  : !!editor.value?.dirty
useLeaveGuard(changed)

function switchLanguage(next) {
  if (next === target.value || saving.value || editor.value?.busy) return
  if (changed() && !window.confirm(t('leaveConfirm'))) return
  resetForm()
  message.value = ''
  target.value = next
}

async function load() {
  await run(props.id)
  if (item.value?.id === Number(props.id)) resetForm()
}

function retry() {
  // 이력만 실패했다면 편집 중인 물품의 입력값은 보존한다.
  if (!item.value || !changed()) load()
  loadRentals()
  loadHistory()
}

function loadHistory() {
  history.run({ id: props.id, page: historyPage.value, size: HISTORY_SIZE })
}

function showLatestHistory() {
  if (historyPage.value === 1) loadHistory()
  else historyPage.value = 1
}

function loadRentals() {
  rentals.run({ itemId: props.id, page: rentalPage.value, size: HISTORY_SIZE })
}

function resetForm() {
  form.value = toItemForm(item.value)
  errors.value = {}
  errorMessage.value = ''
}

watch(
  () => props.id,
  () => {
    review.value = []
    target.value = locale.value
    item.value = null
    message.value = props.created === 'done' ? t('adminItem.created') : ''
    photoFailed.value = props.created === 'photo-failed'
    // 새로고침하거나 뒤로 왔을 때 등록 안내가 다시 나오지 않게 주소에서 뺀다.
    if (props.created) router.replace({ params: { id: props.id }, query: {} })
    rentalPage.value = 1
    showLatestHistory()
    load()
    loadRentals()
  },
  { immediate: true },
)
watch(rentalPage, loadRentals)
watch(historyPage, loadHistory)

// 사진·상태만 바뀌었을 때는 저장하지 않은 입력을 지우지 않고 물품 정보만 새것으로 바꾼다.
function applyItem(updated, text = '') {
  if (updated.id !== Number(props.id)) return // 응답을 기다리는 사이 다른 물품으로 옮겼다
  item.value = updated
  form.value.status = updated.status
  message.value = text
}

// 대여 중 분실로 바꾸면 반납 신청이 반려되므로 대여 이력과 메뉴의 대기 건수도 새로 읽는다.
function onStatusChanged(updated, text) {
  applyItem(updated, text)
  showLatestHistory()
  loadRentals()
  counts.refresh()
}

function onStatusStale() {
  refreshItem()
  showLatestHistory()
  loadRentals()
  counts.refresh()
}

async function refreshItem() {
  try {
    applyItem(await fetchAdminItem(props.id))
  } catch (cause) {
    errorMessage.value = toApiError(cause).message
  }
}

async function save() {
  if (saving.value) return
  message.value = ''
  errorMessage.value = ''
  errors.value = validateItemForm(form.value)
  if (Object.keys(errors.value).length > 0) {
    focusFirstInvalid(formElement.value)
    return
  }

  saving.value = true
  try {
    applyItem(await updateItem(props.id, form.value), t('adminItem.saved'))
  } catch (cause) {
    errorMessage.value = toApiError(cause).message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="stack">
    <PageHeader
      :title="!item ? $t('page.adminItemDetail') : original
        ? $t('page.adminItemDetail') + ' · ' + $t('translation.base')
        : $t('translation.title', { lang: label })"
      :description="item ? $t('adminItem.subtitle', { code: item.managementCode }) : ''"
    >
      <template #back>
        <BackToListButton :to="{ name: 'admin-items' }">{{ $t('page.adminItems') }}</BackToListButton>
      </template>
    </PageHeader>
    <ResultNotice :message="message" />
    <NoticeBox v-if="photoFailed && item && !item.images?.length" tone="warning">
      {{ $t('adminItem.createdWithoutPhoto') }}
    </NoticeBox>

    <AsyncState :loading="loading" :error="error" @retry="retry">
      <template v-if="item">
        <div class="languages" role="group" :aria-label="$t('translation.edit')">
          <BaseButton v-for="lang in LANGUAGES" :key="lang.value" size="sm"
            :variant="target === lang.value ? 'primary' : 'secondary'"
            :aria-pressed="target === lang.value" :disabled="saving || editor?.busy"
            @click="switchLanguage(lang.value)">
            {{ lang.label }}{{ lang.value === item.sourceLocale ? ' · ' + $t('translation.base') : '' }}
          </BaseButton>
        </div>
        <p v-if="original && review.length" class="review" role="status">
          {{ $t('translation.REVIEW') }} · {{ LANGUAGES.filter(lang => review.includes(lang.value)).map(lang => lang.label).join(', ') }}
        </p>
        <div class="item-editor">
          <TranslationEditor v-if="!original" ref="editor" :key="item.id + target"
            :target="target" :label="label" :item="item" @saved="checkReview" />
          <form v-else ref="formElement" class="stack" novalidate @submit.prevent="save">
            <ItemFields v-model="form" :errors="errors" editing />
            <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
            <div class="actions">
              <BaseButton :disabled="saving" @click="resetForm">{{ $t('adminItem.reset') }}</BaseButton>
              <BaseButton type="submit" variant="primary" :loading="saving">
                {{ $t('translation.saveBase') }}
              </BaseButton>
            </div>
          </form>
          <ItemPhotoManager :item="item" @changed="refreshItem" />
        </div>
        <ItemOpenTimeManager v-if="item.status !== 'DISPOSED'" :item="item" @updated="applyItem" />
        <ItemStatusManager :item="item" @updated="onStatusChanged" @stale="onStatusStale" />
      </template>
    </AsyncState>

    <section v-if="item" class="card stack" aria-labelledby="status-history-title">
      <h2 id="status-history-title">{{ $t('itemStatus.history') }}</h2>
      <AsyncState
        :loading="history.loading.value"
        :error="history.error.value"
        :empty="history.data.value?.items.length === 0"
        :empty-text="$t('itemStatus.emptyHistory')"
        @retry="retry"
      >
        <BaseTable :columns="historyColumns" :rows="history.data.value?.items ?? []">
          <template #cell-createdAt="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          <template #cell-toStatus="{ row }">
            <div class="transition">
              <template v-if="row.fromStatus">
                <StatusBadge kind="item" :value="row.fromStatus" />
                <span>→</span>
              </template>
              <StatusBadge kind="item" :value="row.toStatus" />
            </div>
          </template>
          <template #cell-reason="{ row }"><span class="reason">{{ row.reason }}</span></template>
        </BaseTable>
      </AsyncState>
      <BasePagination v-model:page="historyPage" :size="HISTORY_SIZE" :total="history.data.value?.total ?? 0" />
    </section>

    <section v-if="item" class="card stack" aria-labelledby="history-title">
      <h2 id="history-title">{{ $t('adminItem.history') }}</h2>
      <AsyncState
        :loading="rentals.loading.value"
        :error="rentals.error.value"
        :empty="rentals.data.value?.items.length === 0"
        :empty-text="$t('adminTable.emptyHistory')"
        @retry="retry"
      >
        <RentalTable :rentals="rentals.data.value?.items ?? []" />
      </AsyncState>
      <BasePagination
        v-model:page="rentalPage"
        :size="HISTORY_SIZE"
        :total="rentals.data.value?.total ?? 0"
      />
    </section>
  </div>
</template>

<style scoped>
.transition {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
}

.reason {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}


h2 {
  font-size: 16px;
}
</style>

<style scoped>
.review { color: var(--color-warning); font-size: 14px; }
.languages { display: flex; flex-wrap: wrap; gap: 8px; }
@media (max-width: 540px) {
  .languages { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .languages .button { min-height: 44px; }
}
</style>
