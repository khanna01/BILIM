<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, useTemplateRef, watch } from 'vue'
import { fetchGoogleClientId } from '@/api/auth'
import { useTheme } from '@/composables/useTheme'
import { locale } from '@/i18n'
import { loadGoogleIdentity } from '@/utils/googleIdentity'

// 구글이 그리는 로그인 버튼. 계정을 고르면 구글이 준 ID 토큰을 credential 이벤트로 넘긴다.
// 서버에 앱 ID가 없거나 구글 스크립트를 받지 못하면 버튼 대신 slot을 보여 준다. slot이 없으면 아무것도 보이지 않는다.
const emit = defineEmits(['credential'])

const MAX_WIDTH = 400 // 구글이 정한 버튼의 최대 폭(px)

const theme = useTheme()
const box = useTemplateRef('box')
const ready = ref(false)
const failed = ref(false)
let google = null
let mounted = true

onMounted(async () => {
  try {
    const clientId = await fetchGoogleClientId()
    if (!clientId) throw new Error('구글 앱 ID가 설정되지 않음')
    google = await loadGoogleIdentity()
    if (!mounted) return
    google.initialize({
      client_id: clientId,
      callback: ({ credential }) => mounted && emit('credential', credential),
    })
    ready.value = true
    await nextTick() // 보이기 전에는 폭이 0이다
    draw()
  } catch {
    failed.value = true
  }
})
onBeforeUnmount(() => {
  mounted = false
})

function draw() {
  if (!ready.value || !box.value) return
  const dark =
    theme.value === 'dark' ||
    (theme.value === 'auto' && window.matchMedia('(prefers-color-scheme: dark)').matches)
  box.value.replaceChildren()
  google.renderButton(box.value, {
    size: 'large',
    text: 'continue_with',
    theme: dark ? 'filled_black' : 'outline',
    locale: locale.value,
    width: String(Math.min(box.value.clientWidth, MAX_WIDTH)),
  })
}
watch([theme, locale], draw)
</script>

<template>
  <div v-show="ready" ref="box" class="google"></div>
  <slot v-if="failed" />
</template>

<style scoped>
/* color-scheme: 구글 버튼은 밝은 화면으로 그려진 iframe이라, 다크 테마를 물려받으면 둘레가 하얗게 보인다 */
.google {
  display: flex;
  justify-content: center;
  min-height: 44px;
  color-scheme: light;
}
</style>
