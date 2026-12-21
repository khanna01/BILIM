<script setup>
import { useId, useTemplateRef, watch } from 'vue'

// <BaseModal v-model="isOpen" title="대여 확인">내용 <template #footer>버튼</template></BaseModal>
// 브라우저의 <dialog>를 써서 Esc로 닫기와 초점 가두기를 직접 만들지 않는다.
const open = defineModel({ type: Boolean, required: true })
const props = defineProps({
  title: { type: String, required: true },
  busy: Boolean, // 요청을 처리하는 동안 닫히지 않게 한다
})

const dialog = useTemplateRef('dialog')
const titleId = useId()

// 처음부터 열린 채로 그려질 수도 있어 dialog 요소가 생기는 순간도 함께 본다.
watch(
  [open, dialog],
  () => {
    if (!dialog.value) return
    if (open.value && !dialog.value.open) dialog.value.showModal()
    if (!open.value && dialog.value.open) dialog.value.close()
  },
  { flush: 'post' },
)

function close() {
  if (!props.busy) open.value = false
}

// Chrome은 Esc를 연달아 누르면 cancel 이벤트를 막아도 닫는다. 처리 중이었다면 다시 연다.
function onClosed() {
  if (props.busy && open.value) {
    dialog.value.showModal()
  } else {
    open.value = false
  }
}
</script>

<template>
  <dialog
    ref="dialog"
    :aria-labelledby="titleId"
    @cancel.prevent="close"
    @close="onClosed"
    @mousedown.self="close"
  >
    <div class="body">
      <header>
        <h2 :id="titleId">{{ title }}</h2>
        <button
          type="button"
          class="close"
          :aria-label="$t('common.close')"
          :disabled="busy"
          @click="close"
        >
          ✕
        </button>
      </header>
      <slot />
      <footer v-if="$slots.footer" class="actions">
        <slot name="footer" />
      </footer>
    </div>
  </dialog>
</template>

<style scoped>
dialog {
  --color-info-soft: var(--color-raised-soft);

  width: min(480px, calc(100vw - 32px));
  max-height: calc(100dvh - 32px);
  padding: 0;
  border: 1px solid var(--color-raised-border);
  border-radius: 16px;
  background: var(--color-surface-raised);
  box-shadow: var(--shadow-md);
  color: inherit;
}

dialog::backdrop {
  /* 오래된 브라우저의 ::backdrop은 변수를 물려받지 못해 기본값을 함께 적는다 */
  background: var(--color-backdrop, rgb(15 16 18 / 48%));
}

.body {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 26px 28px;
}

header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

h2 {
  font-size: 20px;
}

.close {
  display: grid;
  place-items: center;
  flex: none;
  width: 36px;
  height: 36px;
  margin-right: -8px;
  border: 0;
  border-radius: var(--radius);
  background: transparent;
  color: var(--color-muted);
  font-size: 16px;
  line-height: 1;
  cursor: pointer;
  transition:
    background-color var(--ease),
    color var(--ease);
}

.close:hover:not(:disabled) {
  background: var(--color-raised-soft);
  color: var(--color-text);
}

.close:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
</style>
