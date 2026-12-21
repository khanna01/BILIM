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
        <p class="name">{{ $t('language.label') }}</p>
        <LanguageSelect />
      </section>
      <section>
        <p class="name">{{ $t('display.theme') }}</p>
        <FilterChips v-model="theme" :label="$t('display.theme')" :options="themes" />
        <p class="muted">{{ $t('display.autoHint') }}</p>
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
  border-radius: var(--radius);
  background: var(--color-surface);
  cursor: pointer;
}

.toggle:hover {
  background: var(--color-surface-soft);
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
  box-shadow: 0 8px 24px rgb(0 0 0 / 16%);
}

section {
  display: grid;
  gap: 8px;
}

.name {
  font-size: 14px;
  font-weight: 700;
}

.muted {
  font-size: 13px;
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
