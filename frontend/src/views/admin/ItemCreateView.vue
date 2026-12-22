<script setup>
import { onUnmounted, ref, useTemplateRef } from 'vue'
import { useRouter } from 'vue-router'
import { addItemImages, createItem, draftItem } from '@/api/adminItems'
import { toApiError } from '@/api/errors'
import ItemFields from '@/components/admin/ItemFields.vue'
import NewItemPhotos from '@/components/admin/NewItemPhotos.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import { useLeaveGuard } from '@/composables/useLeaveGuard'
import { t } from '@/i18n'
import { focusFirstInvalid } from '@/utils/focus'
import { isItemFormChanged, toItemForm, validateItemForm } from '@/utils/itemForm'

const router = useRouter()
const formElement = useTemplateRef('formElement')
const form = ref(toItemForm())
const photos = ref([])
const errors = ref({})
const errorMessage = ref('')
const submitting = ref(false)

let registered = false // 등록에 성공해 상세로 옮길 때는 나갈지 묻지 않는다
useLeaveGuard(
  () => !registered && (photos.value.length > 0 || isItemFormChanged(form.value, toItemForm())),
)

// 등록이나 AI 응답을 기다리다 다른 화면으로 갔으면 결과로 화면을 바꾸지 않는다.
let left = false
onUnmounted(() => {
  left = true
})

const drafting = ref(false)
const draftNotice = ref(null) // { tone, text }

// 첫 번째 사진으로 초안을 받아 비어 있는 칸만 채운다. 직접 입력한 값은 덮지 않는다.
async function fillDraft() {
  drafting.value = true
  draftNotice.value = null
  try {
    const draft = await draftItem(photos.value[0].file)
    if (submitting.value) return
    const empty = ['name', 'categoryName', 'description'].filter(
      (key) => !form.value[key] && draft[key],
    )
    empty.forEach((key) => {
      form.value[key] = draft[key]
    })
    draftNotice.value = {
      tone: 'info',
      text: empty.length
        ? t('itemCreate.draftFilled')
        : t('itemCreate.draftNothing'),
    }
  } catch (error) {
    draftNotice.value = {
      tone: 'warning',
      text: t('itemCreate.draftFailed', { error: toApiError(error).message }),
    }
  } finally {
    drafting.value = false
  }
}

async function submit() {
  if (submitting.value) return
  errorMessage.value = ''
  errors.value = validateItemForm(form.value)
  if (Object.keys(errors.value).length > 0) {
    focusFirstInvalid(formElement.value)
    return
  }

  submitting.value = true
  try {
    const item = await createItem(form.value)
    // 물품은 이미 등록됐다. 사진만 실패하면 다시 등록하지 않고 상세 화면에서 올리게 한다.
    const created = await uploadPhotos(item.id)
    registered = true
    if (!left) router.push({ name: 'admin-item-detail', params: { id: item.id }, query: { created } })
  } catch (error) {
    const { code, message } = toApiError(error)
    if (code === 'DUPLICATE_MANAGEMENT_CODE') {
      errors.value = { managementCode: message }
      focusFirstInvalid(formElement.value)
    } else if (code === 'NETWORK_ERROR') {
      // 응답만 못 받았을 수 있어, 그대로 다시 누르기 전에 확인하게 한다.
      errorMessage.value = t('itemCreate.noResponse', { error: message })
    } else {
      errorMessage.value = message
    }
  } finally {
    submitting.value = false
  }
}

async function uploadPhotos(itemId) {
  if (photos.value.length === 0) return 'done'
  try {
    await addItemImages(
      itemId,
      photos.value.map(({ file }) => file),
    )
    return 'done'
  } catch {
    return 'photo-failed'
  }
}
</script>

<template>
  <div class="stack">
    <PageHeader :title="$t('page.adminItemNew')" :description="$t('itemCreate.description')">
      <BaseButton :to="{ name: 'admin-items' }">{{ $t('common.backToList') }}</BaseButton>
    </PageHeader>

    <form ref="formElement" class="stack" novalidate @submit.prevent="submit">
      <div class="item-editor">
        <section class="card stack" aria-labelledby="photo-title">
          <div>
            <h2 id="photo-title">{{ $t('photo.title') }}</h2>
            <p class="muted">{{ $t('itemCreate.photoHint') }}</p>
          </div>
          <NewItemPhotos v-model="photos" :disabled="submitting || drafting">
            <BaseButton
              v-if="photos.length"
              variant="primary"
              :loading="drafting"
              :disabled="submitting"
              @click="fillDraft"
            >
              <span aria-hidden="true">✦</span> {{ $t('itemCreate.draft') }}
            </BaseButton>
          </NewItemPhotos>
          <div role="status">
            <p v-if="drafting" class="analysis">
              <span aria-hidden="true">✦</span> {{ $t('itemCreate.drafting') }}
            </p>
            <NoticeBox v-if="draftNotice" :tone="draftNotice.tone">{{ draftNotice.text }}</NoticeBox>
          </div>
        </section>

        <ItemFields v-model="form" :errors="errors" />
      </div>
      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
      <div class="actions">
        <BaseButton :disabled="submitting" :to="{ name: 'admin-items' }">{{ $t('common.cancel') }}</BaseButton>
        <BaseButton type="submit" variant="primary" :loading="submitting">
          {{ $t('itemCreate.submit') }}
        </BaseButton>
      </div>
    </form>
  </div>
</template>

<style scoped>
.analysis {
  padding: 12px;
  border-radius: var(--radius);
  background: var(--color-primary-soft);
  color: var(--color-on-primary-soft);
}
@media (prefers-reduced-motion: no-preference) {
  .analysis {
    animation: glow 2s ease-in-out infinite;
  }

  .analysis span {
    display: inline-block;
    animation: sparkle 2s ease-in-out infinite;
  }
}

@keyframes glow {
  50% { text-shadow: 0 0 8px color-mix(in srgb, var(--color-primary) 50%, transparent); }
}

@keyframes sparkle {
  0%, 100% { transform: scale(0.85); opacity: 0.6; }
  50% { transform: scale(1.25) rotate(15deg); }
}

h2 {
  font-size: 16px;
}

p {
  font-size: 14px;
}
</style>
