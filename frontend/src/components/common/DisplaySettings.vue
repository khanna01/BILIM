<script setup>
import { computed, onBeforeUnmount, onMounted, ref, useId, useTemplateRef } from 'vue'
import FilterChips from '@/components/common/FilterChips.vue'
import LanguageSelect from '@/components/common/LanguageSelect.vue'
import { useTheme } from '@/composables/useTheme'
import { t } from '@/i18n'

// 화면 언어와 테마를 고르는 화면 설정 메뉴. 회원·관리자·로그인 화면이 함께 쓴다.
// 항목을 더할 때는 아래 <section>을 하나 더 만든다.
const theme = useTheme()
const themes = computed(() => [
  { value: 'auto', label: t('display.auto') },
  { value: 'light', label: t('display.light') },
  { value: 'dark', label: t('display.dark') },
])

const open = ref(false)
const root = useTemplateRef('root')
const button = useTemplateRef('button')
const panelId = useId()

function closeByKey() {
  open.value = false
  button.value.focus()
}

// 메뉴 밖을 누르거나 Tab으로 벗어나면 닫는다.
function closeIfOutside(target) {
  if (target && !root.value.contains(target)) open.value = false
}
const onPointerDown = (event) => closeIfOutside(event.target)

onMounted(() => document.addEventListener('pointerdown', onPointerDown))
onBeforeUnmount(() => document.removeEventListener('pointerdown', onPointerDown))
</script>

<template>
  <div
    ref="root"
    class="settings"
    @keydown.esc="closeByKey"
    @focusout="closeIfOutside($event.relatedTarget)"
  >
    <button
      ref="button"
      type="button"
      class="toggle"
      :aria-label="$t('display.title')"
      :title="$t('display.title')"
      :aria-expanded="open"
      :aria-controls="panelId"
      @click="open = !open"
    >
      <svg viewBox="0 0 20 20" width="20" height="20" aria-hidden="true">
        <path d="M2 6h6m6 0h4M2 14h2m6 0h8" />
        <circle cx="11" cy="6" r="2.6" />
        <circle cx="7" cy="14" r="2.6" />
      </svg>
    </button>
    <div v-show="open" :id="panelId" class="panel">
      <section>
        <p class="name">{{ $t('display.theme') }}</p>
        <FilterChips v-model="theme" variant="segmented" :label="$t('display.theme')" :options="themes">
          <template #default="{ option }">
            <svg viewBox="0 0 24 24" width="17" height="17" aria-hidden="true">
              <path v-if="option.value === 'auto'" d="M3 4h18v13H3zM12 17v4m-5 0h10" />
              <g v-else-if="option.value === 'light'">
                <circle cx="12" cy="12" r="4" />
                <path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5" />
              </g>
              <path v-else d="M20.5 14A9 9 0 0 1 10 3.5 9 9 0 1 0 20.5 14Z" />
            </svg>
            {{ option.label }}
          </template>
        </FilterChips>
      </section>
      <section>
        <p class="name">{{ $t('language.label') }}</p>
        <LanguageSelect />
      </section>
    </div>
  </div>
</template>

<style scoped>
.settings {
  position: relative;
}

.toggle {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border: 1px solid var(--color-border);
  border-radius: 50%;
  background: var(--color-surface);
  color: var(--color-muted);
  cursor: pointer;
  transition:
    background-color var(--ease),
    border-color var(--ease),
    color var(--ease);
}

.toggle:hover,
.toggle[aria-expanded='true'] {
  background: var(--color-surface-soft);
  border-color: var(--color-field);
  color: var(--color-text);
}

svg {
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
}

.panel {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: 10;
  display: grid;
  gap: 18px;
  width: max-content;
  max-width: min(320px, calc(100vw - 48px));
  padding: 16px;
  border: 1px solid var(--color-raised-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface-raised);
  box-shadow: var(--shadow-md);
}

section {
  display: grid;
  gap: 8px;
}

.name {
  font-size: 14px;
  font-weight: 700;
}

.panel :deep(.segmented button) {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 6px;
  min-height: 42px;
}
@media (max-width: 480px) {
  .panel :deep(.segmented button) { flex-direction: column; }
}

/* 좁은 화면에서는 메뉴가 왼쪽으로 넘치지 않게 버튼이 아니라 화면 오른쪽에 맞춘다 */
@media (max-width: 720px) {
  .settings {
    position: static;
  }

  .panel {
    top: auto;
    right: 16px;
    margin-top: 8px;
  }
}
</style>
