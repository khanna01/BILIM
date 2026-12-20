import { ref, watch } from 'vue'
import { createI18n } from 'vue-i18n'
import en from '@/locales/en'
import ja from '@/locales/ja'
import ko from '@/locales/ko'
import zhCN from '@/locales/zh-CN'

// 화면 언어(#53). 문구는 src/locales/ 에 언어별로 있고, 쓰는 법은 docs/frontend/README.md에 있다.
export const AUTO = 'auto'
// 언어 이름은 어느 언어 화면에서든 그 언어로 적는다.
export const LANGUAGES = [
  { value: 'ko', label: '한국어' },
  { value: 'zh-CN', label: '简体中文' },
  { value: 'ja', label: '日本語' },
  { value: 'en', label: 'English' },
]

const STORAGE_KEY = 'bilim.language'

const i18n = createI18n({
  legacy: false,
  fallbackLocale: ['en', 'ko'], // 번역이 빠진 문구는 영어, 그다음 한국어로 보인다
  messages: { ko, en, ja, 'zh-CN': zhCN },
})
export default i18n

// 화면 파일의 <template>에서는 $t, <script>와 js 파일에서는 이 t를 쓴다. tm은 문구 묶음을 통째로 꺼낸다.
export const { t, te, tm, locale } = i18n.global

// 사용자가 고른 값. 저장된 값이 없거나 알 수 없는 값이면 자동이다.
const saved = localStorage.getItem(STORAGE_KEY)
export const language = ref(LANGUAGES.some(({ value }) => value === saved) ? saved : AUTO)

// 기기 언어 'ko-KR' → 'ko'. 중국어는 간체 하나뿐이고, 네 언어가 아니면 영어다.
function toSupported(tag) {
  const code = tag.split('-')[0]
  if (code === 'zh') return 'zh-CN'
  return ['ko', 'ja'].includes(code) ? code : 'en'
}

function show(value) {
  locale.value = value === AUTO ? toSupported(navigator.language) : value
  document.documentElement.lang = locale.value
}
show(language.value)

watch(language, (value) => {
  localStorage.setItem(STORAGE_KEY, value)
  show(value)
})
