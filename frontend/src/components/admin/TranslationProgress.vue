<script setup>
import { computed, onUnmounted, ref } from 'vue'
import { http } from '@/api/http'
import { LANGUAGES, t } from '@/i18n'

// 부모가 물품·원문 버전별로 새로 마운트한다. 번역 탭에서는 해당 언어의 편집기가 조회한다.
const props = defineProps({
  item: { type: Object, required: true },
  justSaved: Boolean,
})
const targets = LANGUAGES.map(lang => lang.value).filter(lang => lang !== props.item.sourceLocale)
const states = ref({})
const showResults = ref(props.justSaved)
const pending = computed(() => targets.filter(lang => states.value[lang] === 'PENDING'))
const visible = computed(() => targets.filter(lang => {
  const state = states.value[lang]
  return state && (state !== 'READY' || showResults.value)
}))
const controller = new AbortController()
let timer
const loading = ref(false)

async function refresh(languages) {
  if (loading.value) return
  loading.value = true
  clearTimeout(timer)
  await Promise.all(languages.map(async lang => {
    try {
      const { data } = await http.get(`/admin/items/${props.item.id}/translations/${lang}`, {
        signal: controller.signal,
      })
      if (controller.signal.aborted) return
      if (data.sourceVersion !== props.item.sourceVersion) {
        states.value[lang] = 'STALE'
        return
      }
      if (data.state === 'PENDING') showResults.value = true
      // 기존 교정본과 번역이 없는 언어를 이번 자동 생성 결과에 포함하지 않는다.
      states.value[lang] = data.state === 'EMPTY' || (data.manual && data.state === 'READY') ? null : data.state
    } catch {
      if (!controller.signal.aborted) states.value[lang] = 'UNAVAILABLE'
    }
  }))
  loading.value = false
  if (controller.signal.aborted || !pending.value.length) return
  timer = setTimeout(() => refresh(pending.value), 2000)
}

refresh(targets)
onUnmounted(() => {
  controller.abort()
  clearTimeout(timer)
})
</script>

<template>
  <div v-if="visible.length" class="translation-progress">
    <p v-if="pending.length">{{ $t('translation.PENDING') }}</p>
    <ul aria-live="polite" aria-atomic="false">
      <li v-for="lang in visible" :key="lang" :class="states[lang]">
        <span v-if="states[lang] === 'READY'" aria-hidden="true">✓</span>
        <span :class="{ 'ai-wait': states[lang] === 'PENDING' }">
          {{ t('translation.progress.' + states[lang], { lang: t('translation.languages.' + lang) }) }}
        </span>
      </li>
    </ul>
    <button v-if="visible.some(lang => states[lang] === 'UNAVAILABLE')" type="button"
      :disabled="loading" @click="refresh(targets)">{{ $t('common.retry') }}</button>
  </div>
</template>

<style scoped>
.translation-progress { font-size: 14px; line-height: 1.6; }
p { font-weight: 600; margin-bottom: 5px; }
ul { display: grid; gap: 2px; margin: 0; padding: 0; list-style: none; }
li { display: flex; gap: 5px; color: var(--color-warning); }
.READY { color: var(--color-green); }
button { color: var(--color-primary); background: none; border: 0; padding: 6px 0; cursor: pointer; text-decoration: underline; }
</style>
