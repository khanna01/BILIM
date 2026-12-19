import { ref, watch } from 'vue'

// 화면 테마. 'auto'(기기 설정을 따름) | 'light' | 'dark'
// 색은 main.css가 바꾸므로 여기서는 고른 값을 <html data-theme>에 적고 저장하기만 한다.
// 저장한 값은 index.html의 스크립트가 화면을 그리기 전에 읽어 <html>에 적어 둔다.
const THEME_KEY = 'bilim.theme' // index.html과 같은 이름이어야 한다

const theme = ref(document.documentElement.dataset.theme ?? 'auto')

watch(theme, (value) => {
  if (value === 'auto') {
    delete document.documentElement.dataset.theme
    localStorage.removeItem(THEME_KEY)
  } else {
    document.documentElement.dataset.theme = value
    localStorage.setItem(THEME_KEY, value)
  }
})

export function useTheme() {
  return theme
}
