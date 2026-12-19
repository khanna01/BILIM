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
        ? 'AI가 빈 칸에 초안을 채웠습니다. 사실과 다를 수 있으니 확인하고 고쳐 주세요.'
        : '새로 채울 내용이 없어 입력한 값을 그대로 두었습니다.',
    }
  } catch (error) {
    draftNotice.value = {
      tone: 'warning',
      text: `${toApiError(error).message} 입력한 내용은 그대로 있으니 직접 작성해 등록할 수 있습니다.`,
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
      errorMessage.value = `${message} 이미 등록됐을 수 있으니 물품 목록을 먼저 확인해 주세요.`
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
    <PageHeader title="물품 등록" description="새로 등록하는 실물의 정보를 입력하세요.">
      <BaseButton :to="{ name: 'admin-items' }">목록</BaseButton>
    </PageHeader>

    <form ref="formElement" class="stack" novalidate @submit.prevent="submit">
      <section class="card stack" aria-labelledby="photo-title">
        <div>
          <h2 id="photo-title">사진</h2>
          <p class="muted">
            첫 번째 사진이 대표 사진입니다. 사진을 고르면 AI가 이름·분류·설명 초안을 만들 수 있습니다.
          </p>
        </div>
        <NewItemPhotos v-model="photos" :disabled="submitting || drafting">
          <BaseButton
            :loading="drafting"
            :disabled="photos.length === 0 || submitting"
            @click="fillDraft"
          >
            AI 초안 만들기
          </BaseButton>
        </NewItemPhotos>
        <div role="status">
          <p v-if="drafting" class="muted">첫 번째 사진을 살펴보고 있습니다. 30초 넘게 걸릴 수 있습니다.</p>
          <NoticeBox v-if="draftNotice" :tone="draftNotice.tone">{{ draftNotice.text }}</NoticeBox>
        </div>
      </section>

      <ItemFields v-model="form" :errors="errors" />

      <NoticeBox v-if="errorMessage" tone="danger">{{ errorMessage }}</NoticeBox>
      <div class="actions">
        <BaseButton :disabled="submitting" :to="{ name: 'admin-items' }">취소</BaseButton>
        <BaseButton type="submit" variant="primary" :loading="submitting">등록</BaseButton>
      </div>
    </form>
  </div>
</template>

<style scoped>
h2 {
  font-size: 16px;
}

p {
  font-size: 14px;
}
</style>
